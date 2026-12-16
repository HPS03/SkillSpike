package SkillSpike.service;

import SkillSpike.config.AppProperties;
import SkillSpike.dto.PageResponse;
import SkillSpike.dto.SubmissionDtos.CodeRequest;
import SkillSpike.dto.SubmissionDtos.RunCaseResult;
import SkillSpike.dto.SubmissionDtos.RunResponse;
import SkillSpike.dto.SubmissionDtos.SubmissionDetail;
import SkillSpike.dto.SubmissionDtos.SubmissionSummary;
import SkillSpike.entity.Problem;
import SkillSpike.entity.SolvedProblem;
import SkillSpike.entity.Submission;
import SkillSpike.entity.User;
import SkillSpike.exception.ApiException;
import SkillSpike.judge.CodeJudge;
import SkillSpike.judge.Language;
import SkillSpike.judge.JudgeModels.CaseResult;
import SkillSpike.judge.JudgeModels.JudgeResult;
import SkillSpike.judge.JudgeModels.JudgeTest;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.SolvedProblemRepository;
import SkillSpike.repository.SubmissionRepository;
import SkillSpike.repository.UserRepository;
import SkillSpike.security.AuthUser;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class SubmissionService {

    private static final int MAX_SHOWN = 2000;

    private final ProblemCatalog catalog;
    private final CodeJudge judge;
    private final SubmissionRepository submissions;
    private final SolvedProblemRepository solved;
    private final ProblemRepository problems;
    private final UserRepository users;
    private final TransactionTemplate tx;
    private final long cooldownMs;
    private final Cache<Long, Long> lastAction;

    public SubmissionService(ProblemCatalog catalog, CodeJudge judge, SubmissionRepository submissions,
                             SolvedProblemRepository solved, ProblemRepository problems, UserRepository users,
                             TransactionTemplate tx, AppProperties props) {
        this.catalog = catalog;
        this.judge = judge;
        this.submissions = submissions;
        this.solved = solved;
        this.problems = problems;
        this.users = users;
        this.tx = tx;
        this.cooldownMs = props.judge().submitCooldownMs();
        this.lastAction = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(1)).maximumSize(100_000).build();
    }

    /** "Run" button: samples (or custom input) only, nothing is stored. */
    public RunResponse run(Long problemId, CodeRequest req, AuthUser user) {
        Language language = Language.parse(req.language());
        throttle(user);
        var p = catalog.forJudge(problemId);
        boolean custom = req.customInput() != null && !req.customInput().isBlank();
        List<JudgeTest> tests = custom ? List.of(new JudgeTest(req.customInput(), null, true)) : p.samples();
        if (tests.isEmpty()) throw ApiException.badRequest("This problem has no sample tests yet");

        JudgeResult r = judge.judge(language, req.code(), tests, p.timeLimitMs(), p.memoryLimitMb(), false);
        List<RunCaseResult> cases = new ArrayList<>();
        for (CaseResult c : r.cases()) {
            JudgeTest t = tests.get(c.index());
            cases.add(new RunCaseResult(cut(t.input()), cut(t.expectedOutput()), cut(c.output()),
                    c.status() == Submission.Status.ACCEPTED, c.status(), c.timeMs(), c.error()));
        }
        return new RunResponse(r.status(), r.compileError(), r.maxTimeMs(), r.peakMemoryKb(), cases);
    }

    /** "Submit" button: all tests, stored, updates progress. */
    public SubmissionDetail submit(Long problemId, CodeRequest req, AuthUser user) {
        Language language = Language.parse(req.language());
        throttle(user);
        var p = catalog.forJudge(problemId);
        if (p.tests().isEmpty()) throw ApiException.badRequest("This problem has no test cases yet");

        // Judge outside any DB transaction: it can take a few seconds.
        JudgeResult r = judge.judge(language, req.code(), p.tests(), p.timeLimitMs(), p.memoryLimitMb(), true);

        return tx.execute(status -> {
            User u = users.findById(user.id()).orElseThrow(() -> ApiException.notFound("User"));
            Problem problem = problems.getReferenceById(problemId);
            Submission s = Submission.builder()
                    .user(u)
                    .problem(problem)
                    .code(req.code())
                    .language(language.id())
                    .status(r.status())
                    .runtime(r.maxTimeMs())
                    .memory(r.peakMemoryKb())
                    .passedTests(r.passed())
                    .totalTests(r.totalTests())
                    .errorMessage(r.compileError())
                    .submittedAt(Instant.now())
                    .build();
            CaseResult fail = r.firstFailure();
            if (fail != null) {
                if (s.getErrorMessage() == null) s.setErrorMessage(fail.error());
                JudgeTest t = p.tests().get(fail.index());
                if (t.sample()) { // hidden tests stay private
                    s.setFailedInput(cut(t.input()));
                    s.setFailedExpected(cut(t.expectedOutput()));
                    s.setFailedActual(cut(fail.output()));
                } else if (fail.status() == Submission.Status.WRONG_ANSWER) {
                    s.setErrorMessage("Wrong answer on hidden test " + (fail.index() + 1));
                }
            }
            submissions.save(s);
            boolean accepted = r.status() == Submission.Status.ACCEPTED;
            problems.incrementCounters(problemId, accepted ? 1 : 0);
            if (accepted && !solved.existsByUserIdAndProblemId(u.getId(), problemId)) {
                try {
                    solved.saveAndFlush(SolvedProblem.builder().user(u).problem(problem).solvedAt(Instant.now()).build());
                } catch (DataIntegrityViolationException ignored) {
                    // another request recorded it at the same moment
                }
            }
            return SubmissionDetail.from(s);
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<SubmissionSummary> mine(AuthUser user, Long problemId, int page, int size) {
        var pageable = PageRequest.of(page, size);
        var result = problemId == null
                ? submissions.findSummariesByUser(user.id(), pageable)
                : submissions.findSummariesByUserAndProblem(user.id(), problemId, pageable);
        return PageResponse.of(result);
    }

    @Transactional(readOnly = true)
    public SubmissionDetail get(Long id, AuthUser user) {
        Submission s = submissions.findById(id).orElseThrow(() -> ApiException.notFound("Submission"));
        if (!user.isAdmin() && !s.getUser().getId().equals(user.id())) throw ApiException.notFound("Submission");
        return SubmissionDetail.from(s);
    }

    private void throttle(AuthUser user) {
        if (cooldownMs <= 0) return;
        long now = System.currentTimeMillis();
        Long last = lastAction.asMap().put(user.id(), now);
        if (last != null && now - last < cooldownMs) {
            throw ApiException.tooManyRequests("Please wait a moment before running again");
        }
    }

    private static String cut(String s) {
        if (s == null) return null;
        return s.length() <= MAX_SHOWN ? s : s.substring(0, MAX_SHOWN) + "\n... (truncated)";
    }

}

package SkillSpike.service;

import SkillSpike.dto.PageResponse;
import SkillSpike.dto.ProblemDtos.AdminProblem;
import SkillSpike.dto.ProblemDtos.ProblemDetail;
import SkillSpike.dto.ProblemDtos.ProblemListItem;
import SkillSpike.dto.ProblemDtos.ProblemRequest;
import SkillSpike.dto.ProblemDtos.TestCaseRequest;
import SkillSpike.dto.ProblemDtos.TestCaseResponse;
import SkillSpike.entity.Problem;
import SkillSpike.entity.TestCase;
import SkillSpike.exception.ApiException;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.SolvedProblemRepository;
import SkillSpike.repository.SubmissionRepository;
import SkillSpike.repository.TestCaseRepository;
import SkillSpike.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProblemService {

    private static final String DEFAULT_STARTER = """
            import java.util.*;
            import java.io.*;

            public class Main {
                public static void main(String[] args) throws IOException {
                    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
                    // Read input from stdin and print the answer to stdout
                }
            }
            """;

    private final ProblemCatalog catalog;
    private final ProblemRepository problems;
    private final TestCaseRepository testCases;
    private final SubmissionRepository submissions;
    private final SolvedProblemRepository solved;
    private final CacheManager cacheManager;
    private final SkillSpike.repository.RoomRepository rooms;

    // ------------------------------------------------------------ public reads

    public PageResponse<ProblemListItem> list(Problem.Difficulty difficulty, String category, String search,
                                              int page, int size, AuthUser user) {
        var cached = catalog.page(difficulty, category, search, page, size);
        Set<Long> solvedIds = user == null ? Set.of() : solved.findProblemIdsByUser(user.id());
        var items = cached.content().stream()
                .map(s -> ProblemListItem.of(s, solvedIds.contains(s.id()))).toList();
        return new PageResponse<>(items, cached.page(), cached.size(), cached.totalElements(), cached.totalPages());
    }

    public ProblemDetail detail(String slugOrId, AuthUser user) {
        ProblemDetail d = catalog.detail(slugOrId);
        boolean isSolved = user != null && solved.existsByUserIdAndProblemId(user.id(), d.id());
        return d.withSolved(isSolved);
    }

    public List<String> categories() {
        return catalog.categories();
    }

    // ------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public AdminProblem adminGet(Long id) {
        Problem p = find(id);
        var all = testCases.findByProblemIdOrderByOrderIndexAscIdAsc(id);
        return new AdminProblem(ProblemDetail.of(p, all.stream().filter(TestCase::isSample).toList()),
                all.stream().map(TestCaseResponse::from).toList());
    }

    @Transactional
    public AdminProblem create(ProblemRequest req) {
        if (problems.findByTitle(req.title().trim()).isPresent()) {
            throw ApiException.conflict("A problem with this title already exists");
        }
        String slug = (req.slug() == null || req.slug().isBlank()) ? Slugs.of(req.title()) : req.slug();
        if (problems.existsBySlug(slug)) throw ApiException.conflict("Slug '" + slug + "' is already used");
        Problem p = new Problem();
        p.setSlug(slug);
        apply(p, req);
        problems.save(p);
        if (req.testCases() != null) replaceTests(p, req.testCases());
        clearCaches();
        return adminGet(p.getId());
    }

    @Transactional
    public AdminProblem update(Long id, ProblemRequest req) {
        Problem p = find(id);
        problems.findByTitle(req.title().trim()).filter(o -> !o.getId().equals(id)).ifPresent(o -> {
            throw ApiException.conflict("A problem with this title already exists");
        });
        if (req.slug() != null && !req.slug().isBlank() && !req.slug().equals(p.getSlug())) {
            if (problems.existsBySlug(req.slug())) throw ApiException.conflict("Slug is already used");
            p.setSlug(req.slug());
        }
        apply(p, req);
        if (req.testCases() != null) {
            testCases.deleteByProblemId(id);
            replaceTests(p, req.testCases());
        }
        clearCaches();
        return adminGet(id);
    }

    @Transactional
    public void delete(Long id) {
        Problem p = find(id);
        solved.deleteByProblemId(id);
        submissions.deleteByProblemId(id);
        rooms.detachProblem(id);
        testCases.deleteByProblemId(id);
        problems.delete(p);
        clearCaches();
    }

    @Transactional
    public TestCaseResponse addTest(Long problemId, TestCaseRequest req) {
        Problem p = find(problemId);
        TestCase t = toEntity(p, req, (int) testCases.countByProblemId(problemId));
        testCases.save(t);
        clearCaches();
        return TestCaseResponse.from(t);
    }

    @Transactional
    public TestCaseResponse updateTest(Long problemId, Long testId, TestCaseRequest req) {
        TestCase t = findTest(problemId, testId);
        t.setInput(req.input());
        t.setExpectedOutput(req.expectedOutput());
        t.setSample(req.sample());
        t.setExplanation(blankToNull(req.explanation()));
        if (req.orderIndex() != null) t.setOrderIndex(req.orderIndex());
        clearCaches();
        return TestCaseResponse.from(t);
    }

    @Transactional
    public void deleteTest(Long problemId, Long testId) {
        testCases.delete(findTest(problemId, testId));
        clearCaches();
    }

    // ------------------------------------------------------------ helpers

    private void apply(Problem p, ProblemRequest req) {
        p.setTitle(req.title().trim());
        p.setDescription(req.description());
        p.setDifficulty(req.difficulty());
        p.setCategory(req.category().trim());
        p.setConstraints(blankToNull(req.constraints()));
        p.setInputFormat(blankToNull(req.inputFormat()));
        p.setOutputFormat(blankToNull(req.outputFormat()));
        p.setStarterCode(req.starterCode() == null || req.starterCode().isBlank() ? DEFAULT_STARTER : req.starterCode());
        if (req.starterCodes() != null) p.setStarterCodesJson(SkillSpike.dto.ProblemDtos.StarterJson.write(req.starterCodes()));
        if (req.timeLimitMs() != null) p.setTimeLimitMs(req.timeLimitMs());
        if (req.memoryLimitMb() != null) p.setMemoryLimitMb(req.memoryLimitMb());
    }

    private void replaceTests(Problem p, List<TestCaseRequest> reqs) {
        int i = 0;
        for (TestCaseRequest r : reqs) testCases.save(toEntity(p, r, i++));
    }

    private static TestCase toEntity(Problem p, TestCaseRequest r, int defaultOrder) {
        return TestCase.builder()
                .problem(p)
                .input(r.input())
                .expectedOutput(r.expectedOutput())
                .sample(r.sample())
                .explanation(blankToNull(r.explanation()))
                .orderIndex(r.orderIndex() == null ? defaultOrder : r.orderIndex())
                .build();
    }

    private Problem find(Long id) {
        return problems.findById(id).orElseThrow(() -> ApiException.notFound("Problem"));
    }

    private TestCase findTest(Long problemId, Long testId) {
        TestCase t = testCases.findById(testId).orElseThrow(() -> ApiException.notFound("Test case"));
        if (!t.getProblem().getId().equals(problemId)) throw ApiException.notFound("Test case");
        return t;
    }

    public void clearCaches() {
        for (String name : ProblemCatalog.CACHES) {
            var c = cacheManager.getCache(name);
            if (c != null) c.clear();
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}

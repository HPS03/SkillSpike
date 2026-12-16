package SkillSpike.service;

import SkillSpike.config.AppProperties;
import SkillSpike.dto.RoomDtos.CreateRoomRequest;
import SkillSpike.dto.RoomDtos.RoomResponse;
import SkillSpike.dto.SubmissionDtos.CodeRequest;
import SkillSpike.dto.SubmissionDtos.RunCaseResult;
import SkillSpike.dto.SubmissionDtos.RunResponse;
import SkillSpike.dto.SubmissionDtos.SubmissionDetail;
import SkillSpike.entity.Problem;
import SkillSpike.entity.Room;
import SkillSpike.entity.Submission;
import SkillSpike.exception.ApiException;
import SkillSpike.judge.CodeJudge;
import SkillSpike.judge.JudgeModels.JudgeTest;
import SkillSpike.judge.Language;
import SkillSpike.judge.StarterTemplates;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.RoomRepository;
import SkillSpike.repository.UserRepository;
import SkillSpike.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RoomService {

    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789";

    private final RoomRepository rooms;
    private final ProblemRepository problems;
    private final UserRepository users;
    private final SubmissionService submissions;
    private final CodeJudge judge;
    private final byte[] internalKey;
    private final SecureRandom random = new SecureRandom();
    /** Rooms with a run in progress: only one execution per room at a time. */
    private final Set<String> running = ConcurrentHashMap.newKeySet();

    public RoomService(RoomRepository rooms, ProblemRepository problems, UserRepository users,
                       SubmissionService submissions, CodeJudge judge, AppProperties props) {
        this.rooms = rooms;
        this.problems = problems;
        this.users = users;
        this.submissions = submissions;
        this.judge = judge;
        String key = props.collab() == null ? null : props.collab().internalKey();
        this.internalKey = key == null ? new byte[0] : key.getBytes();
    }

    @Transactional
    public RoomResponse create(CreateRoomRequest req, AuthUser user) {
        Problem problem = null;
        if (req.problemSlug() != null && !req.problemSlug().isBlank()) {
            problem = problems.findBySlug(req.problemSlug()).orElseThrow(() -> ApiException.notFound("Problem"));
        }
        String title = req.title() != null && !req.title().isBlank() ? req.title().trim()
                : problem != null ? problem.getTitle() : user.username() + "'s room";
        Language language = Language.parse(req.language());
        String content = problem != null
                ? StarterTemplates.all(problem.getStarterCode(),
                        SkillSpike.dto.ProblemDtos.StarterJson.read(problem.getStarterCodesJson())).get(language.id())
                : StarterTemplates.forLanguage(language);
        Room room = Room.builder()
                .code(newCode())
                .title(title)
                .problem(problem)
                .owner(users.getReferenceById(user.id()))
                .content(content)
                .language(language.id())
                .build();
        rooms.save(room);
        return RoomResponse.from(rooms.findByCode(room.getCode()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public RoomResponse get(String code) {
        return RoomResponse.from(find(code));
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> mine(AuthUser user) {
        return rooms.findTop20ByOwnerIdOrderByUpdatedAtDesc(user.id()).stream().map(RoomResponse::from).toList();
    }

    @Transactional
    public void saveContent(String code, String content, String language, String key) {
        if (internalKey.length == 0 || key == null || !MessageDigest.isEqual(internalKey, key.getBytes())) {
            throw ApiException.forbidden("Invalid internal key");
        }
        String lang = language == null || language.isBlank() ? null : Language.parse(language).id();
        int updated = lang == null
                ? rooms.updateContent(code, content, find(code).getLanguage(), Instant.now())
                : rooms.updateContent(code, content, lang, Instant.now());
        if (updated == 0) throw ApiException.notFound("Room");
    }

    /** Runs the shared code. Blank rooms need custom input; problem rooms default to the examples. */
    public RunResponse run(String code, CodeRequest req, AuthUser user) {
        RoomRef room = findDetached(code);
        return exclusive(code, () -> {
            if (room.problemId() != null) return submissions.run(room.problemId(), req, user);
            if (req.customInput() == null) throw ApiException.badRequest("Enter some input to run with");
            var r = judge.judge(Language.parse(req.language()), req.code(),
                    List.of(new JudgeTest(req.customInput(), null, true)), 2000, 256, false);
            var cases = r.cases().stream().map(c -> new RunCaseResult(req.customInput(), null, c.output(),
                    c.status() == Submission.Status.ACCEPTED, c.status(), c.timeMs(), c.error())).toList();
            return new RunResponse(r.status(), r.compileError(), r.maxTimeMs(), r.peakMemoryKb(), cases);
        });
    }

    /** Submits the shared code as the calling user (the submission counts for whoever clicks Submit). */
    public SubmissionDetail submit(String code, CodeRequest req, AuthUser user) {
        RoomRef room = findDetached(code);
        if (room.problemId() == null) throw ApiException.badRequest("This room has no problem to submit to");
        return exclusive(code, () -> submissions.submit(room.problemId(), req, user));
    }

    private <T> T exclusive(String code, java.util.function.Supplier<T> action) {
        if (!running.add(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Someone in this room is already running code. Please wait.");
        }
        try {
            return action.get();
        } finally {
            running.remove(code);
        }
    }

    private record RoomRef(Long problemId) {}

    /** Problem and owner are fetched eagerly by findByCode, so no transaction is needed here. */
    private RoomRef findDetached(String code) {
        Room r = find(code);
        return new RoomRef(r.getProblem() == null ? null : r.getProblem().getId());
    }

    private Room find(String code) {
        return rooms.findByCode(code).orElseThrow(() -> ApiException.notFound("Room"));
    }

    private String newCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(10);
            for (int i = 0; i < 10; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            if (!rooms.existsByCode(sb.toString())) return sb.toString();
        }
        throw new IllegalStateException("Could not generate a room code");
    }
}

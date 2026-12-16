package SkillSpike.service;

import SkillSpike.dto.PageResponse;
import SkillSpike.dto.ProblemDtos.ProblemDetail;
import SkillSpike.dto.ProblemDtos.ProblemSummary;
import SkillSpike.entity.Problem;
import SkillSpike.exception.ApiException;
import SkillSpike.judge.JudgeModels.JudgeTest;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.TestCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Cached, read-only access to problems. Problem data changes rarely (only through the admin
 * screens, which clear these caches), so most reads never touch the database.
 */
@Service
@RequiredArgsConstructor
public class ProblemCatalog {

    public static final String[] CACHES = {"problemPages", "problemDetail", "problemCategories", "judgeProblem"};

    private final ProblemRepository problems;
    private final TestCaseRepository testCases;

    /** Everything the judge needs for one problem. */
    public record JudgeProblem(Long id, String slug, String title, int timeLimitMs, int memoryLimitMb,
                               List<JudgeTest> tests) {
        public List<JudgeTest> samples() {
            return tests.stream().filter(JudgeTest::sample).toList();
        }
    }

    @Cacheable(cacheNames = "problemPages")
    @Transactional(readOnly = true)
    public PageResponse<ProblemSummary> page(Problem.Difficulty difficulty, String category, String search,
                                             int page, int size) {
        String like = (search == null || search.isBlank()) ? null
                : "%" + search.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
        String cat = (category == null || category.isBlank()) ? null : category;
        return PageResponse.of(problems.search(difficulty, cat, like,
                PageRequest.of(page, size, Sort.by("id"))));
    }

    @Cacheable(cacheNames = "problemDetail")
    @Transactional(readOnly = true)
    public ProblemDetail detail(String slugOrId) {
        Problem p = problems.findBySlug(slugOrId)
                .or(() -> slugOrId.chars().allMatch(Character::isDigit) && !slugOrId.isEmpty()
                        ? problems.findById(Long.valueOf(slugOrId)) : java.util.Optional.empty())
                .orElseThrow(() -> ApiException.notFound("Problem"));
        return ProblemDetail.of(p, testCases.findByProblemIdAndSampleTrueOrderByOrderIndexAscIdAsc(p.getId()));
    }

    @Cacheable(cacheNames = "problemCategories")
    @Transactional(readOnly = true)
    public List<String> categories() {
        return problems.findCategories();
    }

    @Cacheable(cacheNames = "judgeProblem")
    @Transactional(readOnly = true)
    public JudgeProblem forJudge(Long problemId) {
        Problem p = problems.findById(problemId).orElseThrow(() -> ApiException.notFound("Problem"));
        List<JudgeTest> tests = testCases.findByProblemIdOrderByOrderIndexAscIdAsc(problemId).stream()
                .map(t -> new JudgeTest(t.getInput(), t.getExpectedOutput(), t.isSample()))
                .toList();
        return new JudgeProblem(p.getId(), p.getSlug(), p.getTitle(), p.getTimeLimitMs(), p.getMemoryLimitMb(), tests);
    }
}

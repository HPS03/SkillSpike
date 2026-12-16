package SkillSpike.dto;

import SkillSpike.entity.Submission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class SubmissionDtos {
    private SubmissionDtos() {}

    public record CodeRequest(
            @NotBlank @Size(max = 65536, message = "code must be at most 64 KB") String code,
            String language,
            /** Run only: when present, runs the code on this input instead of the samples. */
            @Size(max = 65536) String customInput) {}

    public record SubmissionSummary(Long id, Long problemId, String problemSlug, String problemTitle,
                                    String language, Submission.Status status, Long runtime, Long memory,
                                    Integer passedTests, Integer totalTests, Instant submittedAt) {}

    public record SubmissionDetail(Long id, Long problemId, String problemSlug, String problemTitle,
                                   String language, Submission.Status status, Long runtime, Long memory,
                                   Integer passedTests, Integer totalTests, String errorMessage,
                                   String failedInput, String failedExpected, String failedActual,
                                   String code, Instant submittedAt) {
        public static SubmissionDetail from(Submission s) {
            return new SubmissionDetail(s.getId(), s.getProblem().getId(), s.getProblem().getSlug(),
                    s.getProblem().getTitle(), s.getLanguage(), s.getStatus(), s.getRuntime(), s.getMemory(),
                    s.getPassedTests(), s.getTotalTests(), s.getErrorMessage(), s.getFailedInput(),
                    s.getFailedExpected(), s.getFailedActual(), s.getCode(), s.getSubmittedAt());
        }
    }

    public record RunCaseResult(String input, String expected, String actual, boolean passed,
                                Submission.Status status, long timeMs, String error) {}

    public record RunResponse(Submission.Status status, String compileError, long runtime, long memory,
                              List<RunCaseResult> cases) {}
}

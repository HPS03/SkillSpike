package SkillSpike.judge;

import SkillSpike.entity.Submission.Status;

import java.util.List;

public final class JudgeModels {
    private JudgeModels() {}

    /** A test as the judge sees it. {@code expectedOutput == null} means "just run, don't compare". */
    public record JudgeTest(String input, String expectedOutput, boolean sample) {}

    public record CaseResult(int index, Status status, long timeMs, long memoryKb, String output, String error) {}

    public record JudgeResult(Status status, String compileError, List<CaseResult> cases, int totalTests,
                              long maxTimeMs, long peakMemoryKb) {

        public int passed() {
            return (int) cases.stream().filter(c -> c.status() == Status.ACCEPTED).count();
        }

        /** First non-accepted case, if any. */
        public CaseResult firstFailure() {
            return cases.stream().filter(c -> c.status() != Status.ACCEPTED).findFirst().orElse(null);
        }
    }
}

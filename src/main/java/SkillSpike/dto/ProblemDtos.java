package SkillSpike.dto;

import SkillSpike.entity.Problem;
import SkillSpike.entity.TestCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ProblemDtos {
    private ProblemDtos() {}

    /** Tiny JSON helper for the starter-code map (kept here to avoid a dependency on the Spring mapper). */
    public static final class StarterJson {
        private static final tools.jackson.databind.ObjectMapper MAPPER = tools.jackson.databind.json.JsonMapper.builder().build();

        private StarterJson() {}

        public static java.util.Map<String, String> read(String json) {
            if (json == null || json.isBlank()) return java.util.Map.of();
            try {
                return MAPPER.readValue(json, new tools.jackson.core.type.TypeReference<java.util.Map<String, String>>() {});
            } catch (RuntimeException e) {
                return java.util.Map.of();
            }
        }

        public static String write(java.util.Map<String, String> map) {
            if (map == null || map.isEmpty()) return null;
            java.util.Map<String, String> clean = new java.util.TreeMap<>();
            map.forEach((k, v) -> {
                if (v != null && !v.isBlank()) clean.put(SkillSpike.judge.Language.parse(k).id(), v);
            });
            clean.remove("java"); // Java lives in starterCode
            return clean.isEmpty() ? null : MAPPER.writeValueAsString(clean);
        }
    }

    static double rate(long accepted, long total) {
        return total == 0 ? 0.0 : Math.round(accepted * 1000.0 / total) / 10.0;
    }

    /** Row returned by the list query (JPQL constructor expression). */
    public record ProblemSummary(Long id, String slug, String title, Problem.Difficulty difficulty,
                                 String category, long submissionCount, long acceptedCount) {}

    public record ProblemListItem(Long id, String slug, String title, Problem.Difficulty difficulty,
                                  String category, double acceptanceRate, boolean solved) {
        public static ProblemListItem of(ProblemSummary s, boolean solved) {
            return new ProblemListItem(s.id(), s.slug(), s.title(), s.difficulty(), s.category(),
                    rate(s.acceptedCount(), s.submissionCount()), solved);
        }
    }

    public record Example(String input, String output, String explanation) {}

    public record ProblemDetail(Long id, String slug, String title, String description,
                                Problem.Difficulty difficulty, String category, String constraints,
                                String inputFormat, String outputFormat, String starterCode,
                                /** language id -> starter code, for every supported language */
                                java.util.Map<String, String> starterCodes,
                                int timeLimitMs, int memoryLimitMb, long submissionCount,
                                long acceptedCount, double acceptanceRate, List<Example> examples,
                                boolean solved) {

        public static ProblemDetail of(Problem p, List<TestCase> samples) {
            return new ProblemDetail(p.getId(), p.getSlug(), p.getTitle(), p.getDescription(),
                    p.getDifficulty(), p.getCategory(), p.getConstraints(), p.getInputFormat(),
                    p.getOutputFormat(), p.getStarterCode(),
                    SkillSpike.judge.StarterTemplates.all(p.getStarterCode(), StarterJson.read(p.getStarterCodesJson())),
                    p.getTimeLimitMs(), p.getMemoryLimitMb(),
                    p.getSubmissionCount(), p.getAcceptedCount(),
                    rate(p.getAcceptedCount(), p.getSubmissionCount()),
                    samples.stream().map(t -> new Example(t.getInput(), t.getExpectedOutput(), t.getExplanation())).toList(),
                    false);
        }

        public ProblemDetail withSolved(boolean solved) {
            return new ProblemDetail(id, slug, title, description, difficulty, category, constraints,
                    inputFormat, outputFormat, starterCode, starterCodes, timeLimitMs, memoryLimitMb, submissionCount,
                    acceptedCount, acceptanceRate, examples, solved);
        }
    }

    public record ProblemRequest(
            @NotBlank @Size(max = 150) String title,
            @Size(max = 160) @Pattern(regexp = "^[a-z0-9-]*$", message = "lowercase letters, digits and '-' only") String slug,
            @NotBlank String description,
            @NotNull Problem.Difficulty difficulty,
            @NotBlank @Size(max = 60) String category,
            String constraints,
            String inputFormat,
            String outputFormat,
            String starterCode,
            /** Optional starters for other languages, keyed by language id (python, cpp, c, javascript). */
            java.util.Map<String, String> starterCodes,
            @Min(100) @Max(10000) Integer timeLimitMs,
            @Min(32) @Max(1024) Integer memoryLimitMb,
            /** Optional on update: when present, replaces all test cases. */
            List<@Valid TestCaseRequest> testCases) {}

    public record TestCaseRequest(
            @NotNull String input,
            @NotNull String expectedOutput,
            boolean sample,
            String explanation,
            Integer orderIndex) {}

    public record TestCaseResponse(Long id, String input, String expectedOutput, boolean sample,
                                   String explanation, int orderIndex) {
        public static TestCaseResponse from(TestCase t) {
            return new TestCaseResponse(t.getId(), t.getInput(), t.getExpectedOutput(), t.isSample(),
                    t.getExplanation(), t.getOrderIndex());
        }
    }

    /** Full problem for the admin editor, including hidden tests. */
    public record AdminProblem(ProblemDetail problem, List<TestCaseResponse> testCases) {}
}

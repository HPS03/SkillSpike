package SkillSpike.judge;

import SkillSpike.config.AppProperties;
import SkillSpike.entity.Submission.Status;
import SkillSpike.judge.JudgeModels.JudgeTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Every built-in problem must accept its reference solution (checks both the tests and the judge). */
class SeedProblemsJudgeTest {

    static CodeJudge judge;
    static JsonNode problems;

    @BeforeAll
    static void setUp() throws Exception {
        judge = new CodeJudge(new AppProperties(null, null, new AppProperties.Judge(4, "", "", 4096, 0, CodeJudgeTest.mode(), CodeJudgeTest.dockerImage(), "", true), null, false, null));
        judge.init();
    }

    static Stream<JsonNode> problems() throws Exception {
        try (InputStream in = SeedProblemsJudgeTest.class.getResourceAsStream("/seed/problems.json")) {
            List<JsonNode> list = new ArrayList<>();
            JsonMapper.builder().build().readTree(in).forEach(list::add);
            return list.stream();
        }
    }

    @ParameterizedTest(name = "{index}")
    @MethodSource("problems")
    void referenceSolutionIsAccepted(JsonNode p) throws Exception {
        String slug = p.get("slug").asString();
        String code;
        try (InputStream in = getClass().getResourceAsStream("/reference/" + slug + ".java")) {
            assertThat(in).as("reference solution for " + slug).isNotNull();
            code = new String(in.readAllBytes());
        }
        List<JudgeTest> tests = new ArrayList<>();
        p.get("testCases").forEach(t -> tests.add(new JudgeTest(t.get("input").asString(),
                t.get("expectedOutput").asString(), t.get("sample").asBoolean())));
        assertThat(tests.stream().filter(JudgeTest::sample).count()).as(slug + " samples").isGreaterThan(0);

        var r = judge.judge(code, tests, p.get("timeLimitMs").asInt(), p.get("memoryLimitMb").asInt(), true);
        assertThat(r.status()).as(slug + " " + r.firstFailure() + " " + r.compileError()).isEqualTo(Status.ACCEPTED);
        assertThat(r.passed()).isEqualTo(tests.size());

        // Python must pass too, with its larger time allowance.
        try (InputStream in = getClass().getResourceAsStream("/reference-python/" + slug + ".py")) {
            assertThat(in).as("python reference for " + slug).isNotNull();
            var py = judge.judge(Language.PYTHON, new String(in.readAllBytes()), tests,
                    p.get("timeLimitMs").asInt(), p.get("memoryLimitMb").asInt(), true);
            assertThat(py.status()).as(slug + " python " + py.firstFailure() + " " + py.compileError())
                    .isEqualTo(Status.ACCEPTED);
        }

        // The starter code must compile and must not already be accepted.
        var starter = judge.judge(p.get("starterCode").asString(), tests, 2000, 256, true);
        assertThat(starter.status()).as(slug + " starter " + starter.compileError())
                .isNotIn(Status.COMPILATION_ERROR, Status.ACCEPTED);
    }
}

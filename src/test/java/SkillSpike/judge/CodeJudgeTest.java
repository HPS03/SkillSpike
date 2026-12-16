package SkillSpike.judge;

import SkillSpike.config.AppProperties;
import SkillSpike.entity.Submission.Status;
import SkillSpike.judge.JudgeModels.JudgeResult;
import SkillSpike.judge.JudgeModels.JudgeTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CodeJudgeTest {

    static CodeJudge judge;

    /** Run the judge tests in Docker mode with: JUDGE_TEST_MODE=docker ./mvnw test */
    static String mode() {
        String m = System.getenv("JUDGE_TEST_MODE");
        return m == null || m.isBlank() ? "process" : m;
    }

    static String dockerImage() {
        String i = System.getenv("JUDGE_TEST_IMAGE");
        return i == null || i.isBlank() ? "skillspike-sandbox:latest" : i;
    }

    @BeforeAll
    static void setUp() throws Exception {
        var props = new AppProperties(null, null, new AppProperties.Judge(2, "", "", 1024, 0, mode(), dockerImage(), "", true), null, false, null);
        judge = new CodeJudge(props);
        judge.init();
    }

    static final String SUM = """
            import java.util.*;
            public class Main {
                public static void main(String[] args) {
                    Scanner sc = new Scanner(System.in);
                    long a = sc.nextLong(), b = sc.nextLong();
                    System.out.println(a + b);
                }
            }
            """;

    static List<JudgeTest> sumTests() {
        return List.of(new JudgeTest("1 2", "3", true), new JudgeTest("10 -4\n", "6\n", false),
                new JudgeTest("1000000000 1000000000", "2000000000", false));
    }

    JudgeResult run(String code, List<JudgeTest> tests) {
        return judge.judge(code, tests, 1000, 128, true);
    }

    @Test
    void accepted() {
        JudgeResult r = run(SUM, sumTests());
        assertThat(r.status()).isEqualTo(Status.ACCEPTED);
        assertThat(r.passed()).isEqualTo(3);
    }

    @Test
    void wrongAnswerStopsAtFirstFailure() {
        String code = SUM.replace("a + b", "a - b");
        JudgeResult r = run(code, sumTests());
        assertThat(r.status()).isEqualTo(Status.WRONG_ANSWER);
        assertThat(r.cases()).hasSize(1);
        assertThat(r.cases().get(0).output().trim()).isEqualTo("-1");
    }

    @Test
    void compilationError() {
        JudgeResult r = run("public class Main { void x() { int a = ; } }", sumTests());
        assertThat(r.status()).isEqualTo(Status.COMPILATION_ERROR);
        assertThat(r.compileError()).contains("Line 1");
    }

    @Test
    void missingMainClass() {
        JudgeResult r = run("class Solution { }", sumTests());
        assertThat(r.status()).isEqualTo(Status.COMPILATION_ERROR);
    }

    @Test
    void runtimeError() {
        JudgeResult r = run("public class Main { public static void main(String[] a) { int[] x = new int[1]; x[3] = 1; } }", sumTests());
        assertThat(r.status()).isEqualTo(Status.RUNTIME_ERROR);
        assertThat(r.cases().get(0).error()).contains("ArrayIndexOutOfBounds");
    }

    @Test
    void timeLimit() {
        JudgeResult r = run("public class Main { public static void main(String[] a) { while (true) {} } }", sumTests());
        assertThat(r.status()).isEqualTo(Status.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void memoryLimit() {
        String code = "import java.util.*; public class Main { public static void main(String[] a) { "
                + "List<long[]> l = new ArrayList<>(); while (true) l.add(new long[1_000_000]); } }";
        JudgeResult r = run(code, sumTests());
        assertThat(r.status()).isEqualTo(Status.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void systemExitIsTreatedAsNormalEnd() {
        String code = SUM.replace("System.out.println(a + b);", "System.out.println(a + b); System.exit(0);");
        assertThat(run(code, sumTests()).status()).isEqualTo(Status.ACCEPTED);
    }

    @Test
    void fileWriteIsBlocked() {
        String code = "public class Main { public static void main(String[] a) throws Exception { "
                + "java.nio.file.Files.writeString(java.nio.file.Path.of(\"/tmp/hack.txt\"), \"x\"); } }";
        JudgeResult r = run(code, sumTests());
        assertThat(r.status()).isEqualTo(Status.RUNTIME_ERROR);
        assertThat(r.cases().get(0).error()).contains("access denied");
        assertThat(java.nio.file.Files.exists(java.nio.file.Path.of("/tmp/hack.txt"))).isFalse();
    }

    @Test
    void processSpawnIsBlocked() {
        String code = "public class Main { public static void main(String[] a) throws Exception { "
                + "new ProcessBuilder(\"ls\").start(); } }";
        assertThat(run(code, sumTests()).status()).isEqualTo(Status.RUNTIME_ERROR);
    }

    @Test
    void staticStateIsResetBetweenTests() {
        String code = """
                import java.util.*;
                public class Main {
                    static int calls = 0;
                    public static void main(String[] args) {
                        calls++;
                        Scanner sc = new Scanner(System.in);
                        long a = sc.nextLong(), b = sc.nextLong();
                        System.out.println(calls == 1 ? a + b : -999);
                    }
                }
                """;
        assertThat(run(code, sumTests()).status()).isEqualTo(Status.ACCEPTED);
    }

    @Test
    void commonLibrariesWork() {
        String code = """
                import java.io.*;
                import java.util.*;
                import java.util.stream.*;
                public class Main {
                    record P(int x, String s) {}
                    public static void main(String[] args) throws IOException {
                        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
                        StringTokenizer st = new StringTokenizer(br.readLine());
                        long a = Long.parseLong(st.nextToken()), b = Long.parseLong(st.nextToken());
                        List<Integer> xs = IntStream.range(0, 5).boxed().collect(Collectors.toList());
                        Collections.sort(xs, Comparator.reverseOrder());
                        PriorityQueue<P> pq = new PriorityQueue<>(Comparator.comparingInt(P::x));
                        pq.add(new P(1, "a"));
                        String junk = String.format("%d %s %.2f", xs.get(0), pq.peek(), 1.5) + UUID.randomUUID()
                                + new HashMap<>(Map.of(1, 2)) + new ArrayDeque<>(xs) + new TreeMap<>(Map.of(3, 4));
                        PrintWriter pw = new PrintWriter(new BufferedWriter(new OutputStreamWriter(System.out)));
                        pw.println(junk.isEmpty() ? 0 : a + b);
                        pw.flush();
                    }
                }
                """;
        JudgeResult r = run(code, sumTests());
        assertThat(r.status()).as(String.valueOf(r.cases())).isEqualTo(Status.ACCEPTED);
    }

    @Test
    void deepRecursionWorks() {
        String code = """
                public class Main {
                    static long depth(int n) { return n == 0 ? 0 : 1 + depth(n - 1); }
                    public static void main(String[] args) { System.out.println(depth(200000)); }
                }
                """;
        JudgeResult r = judge.judge(code, List.of(new JudgeTest("", "200000", true)), 2000, 128, true);
        assertThat(r.status()).as(String.valueOf(r.cases())).isEqualTo(Status.ACCEPTED);
    }

    @Test
    void readingTestFilesAndEnvIsBlocked() {
        String code = "public class Main { public static void main(String[] a) throws Exception { "
                + "System.out.println(System.getenv(\"PATH\")); } }";
        assertThat(run(code, sumTests()).status()).isEqualTo(Status.RUNTIME_ERROR);
        String reflect = "public class Main { public static void main(String[] a) throws Exception { "
                + "var f = Class.forName(\"sun.misc.Unsafe\").getDeclaredField(\"theUnsafe\"); f.setAccessible(true); } }";
        assertThat(run(reflect, sumTests()).status()).isEqualTo(Status.RUNTIME_ERROR);
    }

    @Test
    void runModeWithoutExpectedOutput() {
        JudgeResult r = judge.judge(SUM, List.of(new JudgeTest("5 6", null, false)), 1000, 128, false);
        assertThat(r.status()).isEqualTo(Status.ACCEPTED);
        assertThat(r.cases().get(0).output().trim()).isEqualTo("11");
    }
}

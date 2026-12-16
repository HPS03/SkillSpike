package SkillSpike.judge;

import SkillSpike.config.AppProperties;
import SkillSpike.entity.Submission.Status;
import SkillSpike.exception.ApiException;
import SkillSpike.judge.JudgeModels.CaseResult;
import SkillSpike.judge.JudgeModels.JudgeResult;
import SkillSpike.judge.JudgeModels.JudgeTest;
import SkillSpike.judge.runner.ExitTrappedException;
import SkillSpike.judge.runner.RunnerSecurityManager;
import SkillSpike.judge.runner.SandboxRunner;
import SkillSpike.judge.runner.UserClassLoader;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Judges submissions in every supported {@link Language}.
 *
 * <p>Java is compiled inside the server (no extra JVM start-up for javac) and run in a separate,
 * locked-down JVM. C, C++, Python and JavaScript are compiled/checked and run by {@code harness.py},
 * one process per test with time, memory and output limits. Either way, all tests of one submission
 * run in one sandbox: a child process, or with {@code JUDGE_MODE=docker} a fresh container.
 */
@Slf4j
@Service
public class CodeJudge {

    /** Classes copied to a plain folder so the child JVM can load them (the server may run from a fat jar). */
    private static final List<String> RUNNER_CLASSES = List.of(
            SandboxRunner.class.getName(), SandboxRunner.class.getName() + "$Outcome",
            SandboxRunner.class.getName() + "$SwitchableInput", SandboxRunner.class.getName() + "$BoundedOutput",
            UserClassLoader.class.getName(), RunnerSecurityManager.class.getName(),
            RunnerSecurityManager.class.getName() + "$TrustedPolicy",
            ExitTrappedException.class.getName());
    private static final int MAX_ERROR_CHARS = 4000;
    private static final int MAX_SHOWN_OUTPUT = 64 * 1024;

    private final AppProperties.Judge cfg;
    private final Semaphore slots;
    private final JavaCompiler compiler;
    private Path workRoot;
    private Path runnerDir;
    private String javaCmd;
    private final String dockerCmd = "docker";

    public CodeJudge(AppProperties props) {
        this.cfg = props.judge();
        int max = cfg.maxConcurrent() > 0 ? cfg.maxConcurrent() : Runtime.getRuntime().availableProcessors();
        this.slots = new Semaphore(max, true);
        this.compiler = ToolProvider.getSystemJavaCompiler();
    }

    @PostConstruct
    void init() throws IOException {
        workRoot = (cfg.workDir() == null || cfg.workDir().isBlank())
                ? Files.createTempDirectory("skillspike-judge")
                : Files.createDirectories(Path.of(cfg.workDir()));
        runnerDir = Files.createDirectories(workRoot.resolve("runner-bin"));
        ClassLoader cl = SandboxRunner.class.getClassLoader();
        for (String name : RUNNER_CLASSES) {
            String res = name.replace('.', '/') + ".class";
            try (InputStream in = cl.getResourceAsStream(res)) {
                if (in == null) throw new IllegalStateException("Missing runner class " + res);
                Path out = runnerDir.resolve(res);
                Files.createDirectories(out.getParent());
                Files.write(out, in.readAllBytes());
            }
        }
        try (InputStream in = CodeJudge.class.getResourceAsStream("/judge/harness.py")) {
            if (in == null) throw new IllegalStateException("Missing judge/harness.py");
            Files.write(runnerDir.resolve("harness.py"), in.readAllBytes());
        }
        javaCmd = (cfg.javaCommand() == null || cfg.javaCommand().isBlank())
                ? Path.of(System.getProperty("java.home"), "bin", "java").toString()
                : cfg.javaCommand();
        if (compiler == null) {
            log.warn("No Java compiler available: run the server on a JDK (not a JRE) to enable judging");
        }
        if (cfg.docker()) {
            // Folders must be readable by the container's unprivileged user.
            workRoot.toFile().setReadable(true, false);
            workRoot.toFile().setExecutable(true, false);
            prepareDocker();
        }
        log.info("Judge ready: mode {}, work dir {}, {} slots", cfg.docker() ? "docker (" + cfg.dockerImage() + ")" : "process",
                workRoot, slots.availablePermits());
    }

    /** Java submission (kept for callers that only deal with Java). */
    public JudgeResult judge(String code, List<JudgeTest> tests, int timeLimitMs, int memoryLimitMb,
                             boolean stopOnFirstFailure) {
        return judge(Language.JAVA, code, tests, timeLimitMs, memoryLimitMb, stopOnFirstFailure);
    }

    /**
     * @param timeLimitMs        the problem's base limit; slower languages get proportionally more
     * @param stopOnFirstFailure true for submissions (like LeetCode), false for "Run" on samples
     */
    public JudgeResult judge(Language language, String code, List<JudgeTest> tests, int timeLimitMs,
                             int memoryLimitMb, boolean stopOnFirstFailure) {
        int limit = language.scaleTime(timeLimitMs);
        if (language != Language.JAVA) return judgeWithHarness(language, code, tests, limit, memoryLimitMb, stopOnFirstFailure);
        if (compiler == null) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Judge is not available");
        boolean acquired = false;
        Path dir = null;
        try {
            acquired = slots.tryAcquire(30, TimeUnit.SECONDS);
            if (!acquired) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Judge is busy, please retry");
            dir = Files.createTempDirectory(workRoot, "run-");
            Path classes = Files.createDirectories(dir.resolve("classes"));
            Path testsDir = Files.createDirectories(dir.resolve("tests"));

            String compileError = compile(code, classes);
            if (compileError != null) {
                return new JudgeResult(Status.COMPILATION_ERROR, compileError, List.of(), tests.size(), 0, 0);
            }
            if (!Files.exists(classes.resolve("Main.class"))) {
                return new JudgeResult(Status.COMPILATION_ERROR,
                        "Your code must contain a class named Main (no package) with public static void main(String[] args)",
                        List.of(), tests.size(), 0, 0);
            }
            return execute(classes, testsDir, tests, limit, memoryLimitMb, stopOnFirstFailure);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Judge interrupted");
        } catch (IOException e) {
            log.error("Judge I/O failure", e);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Judge failed to run your code");
        } finally {
            if (acquired) slots.release();
            if (dir != null) deleteQuietly(dir);
        }
    }

    private JudgeResult judgeWithHarness(Language lang, String code, List<JudgeTest> tests, int timeLimitMs,
                                         int memoryLimitMb, boolean stopOnFail) {
        if (!cfg.docker() && !cfg.allowUnsandboxedLanguages()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, lang.label()
                    + " needs the Docker sandbox (JUDGE_MODE=docker). Only Java can run without it.");
        }
        boolean acquired = false;
        Path dir = null;
        try {
            acquired = slots.tryAcquire(30, TimeUnit.SECONDS);
            if (!acquired) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Judge is busy, please retry");
            dir = Files.createTempDirectory(workRoot, "run-");
            Path src = Files.createDirectories(dir.resolve("src"));
            Path work = Files.createDirectories(dir.resolve("work"));
            Path testsDir = Files.createDirectories(dir.resolve("tests"));
            Files.writeString(src.resolve("main." + lang.extension()), code);
            writeTests(testsDir, tests);

            String container = cfg.docker() ? "skillspike-run-" + UUID.randomUUID() : null;
            List<String> args = List.of(lang.id(), "{src}", "{work}", "{tests}", String.valueOf(tests.size()),
                    String.valueOf(timeLimitMs), String.valueOf(memoryLimitMb), String.valueOf(maxOutputBytes()),
                    String.valueOf(stopOnFail));
            List<String> cmd = new ArrayList<>();
            if (container != null) {
                makeReadableForSandbox(dir, testsDir);
                // Compilers need more memory than the program limit; the program itself is capped by the harness.
                int containerMb = Math.max(memoryLimitMb + 256, 1024);
                cmd.addAll(dockerPrefix(container, containerMb, "/tmp:rw,exec,size=256m"));
                cmd.addAll(List.of("-v", src + ":/sandbox/src:ro", "-v", testsDir + ":/sandbox/tests:rw"));
                cmd.addAll(dockerImageArgs());
                cmd.addAll(List.of("python3", "/sandbox/runner/harness.py"));
                args.forEach(a -> cmd.add(a.replace("{src}", "/sandbox/src").replace("{work}", "/tmp")
                        .replace("{tests}", "/sandbox/tests")));
            } else {
                cmd.addAll(List.of("python3", "-I", runnerDir.resolve("harness.py").toString()));
                args.forEach(a -> cmd.add(a.replace("{src}", src.toString()).replace("{work}", work.toString())
                        .replace("{tests}", testsDir.toString())));
            }
            long budget = 30_000L + (long) tests.size() * (timeLimitMs + 500L); // includes compile time
            return runAndCollect(cmd, container, work, testsDir, tests.size(), timeLimitMs, budget);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Judge interrupted");
        } catch (IOException e) {
            log.error("Judge I/O failure", e);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Judge failed to run your code");
        } finally {
            if (acquired) slots.release();
            if (dir != null) deleteQuietly(dir);
        }
    }

    // ---------------------------------------------------------------- compile

    private String compile(String code, Path outDir) throws IOException {
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            fm.setLocation(StandardLocation.CLASS_OUTPUT, List.of(outDir.toFile()));
            fm.setLocation(StandardLocation.CLASS_PATH, List.of());
            JavaFileObject source = new SimpleJavaFileObject(URI.create("string:///Main.java"), JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return code;
                }
            };
            StringWriter out = new StringWriter();
            List<String> options = List.of("-proc:none", "-encoding", "UTF-8", "-g", "-nowarn", "-Xlint:none",
                    "-implicit:class");
            boolean ok = compiler.getTask(out, fm, diagnostics, options, null, List.of(source)).call();
            if (ok) return null;
            StringBuilder sb = new StringBuilder();
            for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
                if (d.getKind() != Diagnostic.Kind.ERROR) continue;
                sb.append("Line ").append(d.getLineNumber()).append(": ")
                        .append(d.getMessage(Locale.ROOT)).append('\n');
                if (sb.length() > MAX_ERROR_CHARS) break;
            }
            if (sb.isEmpty()) sb.append(out);
            return trim(sb.toString());
        }
    }

    // ---------------------------------------------------------------- run

    private JudgeResult execute(Path classes, Path testsDir, List<JudgeTest> tests, int timeLimitMs,
                                int memoryLimitMb, boolean stopOnFail) throws IOException, InterruptedException {
        writeTests(testsDir, tests);
        String container = cfg.docker() ? "skillspike-run-" + UUID.randomUUID() : null;
        List<String> cmd = container != null
                ? dockerCommand(container, classes, testsDir, tests.size(), timeLimitMs, memoryLimitMb, stopOnFail)
                : processCommand(classes, testsDir, tests.size(), timeLimitMs, memoryLimitMb, stopOnFail);
        // Containers need a little longer to start than a plain process.
        long budgetMs = (container != null ? 8000L : 3000L) + (long) tests.size() * (timeLimitMs + 200L);
        return runAndCollect(cmd, container, classes, testsDir, tests.size(), timeLimitMs, budgetMs);
    }

    /** Writes each input and the SHA-256 of each normalised expected output ("-" = don't compare). */
    private static void writeTests(Path testsDir, List<JudgeTest> tests) throws IOException {
        List<String> hashes = new ArrayList<>(tests.size());
        for (int i = 0; i < tests.size(); i++) {
            JudgeTest t = tests.get(i);
            Files.writeString(testsDir.resolve(i + ".in"), t.input() == null ? "" : t.input());
            hashes.add(t.expectedOutput() == null ? "-" : sha256(OutputComparator.normalize(t.expectedOutput())));
        }
        Files.write(testsDir.resolve("expected.sha"), hashes);
    }

    /** Starts the sandbox, waits (killing it after {@code budgetMs}) and reads the RESULT lines. */
    private JudgeResult runAndCollect(List<String> cmd, String container, Path workingDir, Path testsDir, int testCount,
                                      int timeLimitMs, long budgetMs) throws IOException, InterruptedException {
        Path stdout = testsDir.getParent().resolve("runner.out");
        Path stderr = testsDir.getParent().resolve("runner.err");
        ProcessBuilder pb = new ProcessBuilder(cmd)
                .directory(workingDir.toFile())
                .redirectOutput(stdout.toFile())
                .redirectError(stderr.toFile())
                .redirectInput(ProcessBuilder.Redirect.from(nullDevice()));
        if (container == null) {
            pb.environment().clear(); // never leak server secrets (DB password, JWT secret) to user code
            pb.environment().put("PATH", "/usr/local/bin:/usr/bin:/bin");
            pb.environment().put("LANG", "C.UTF-8");
        }

        Process p = pb.start();
        boolean finished = p.waitFor(budgetMs, TimeUnit.MILLISECONDS);
        if (!finished) {
            p.destroyForcibly().waitFor(2, TimeUnit.SECONDS);
            if (container != null) removeContainer(container);
        }

        List<String> lines = Files.readAllLines(stdout);
        if (lines.contains("COMPILE_ERROR")) {
            String msg = readIfExists(testsDir.resolve("compile.err"));
            return new JudgeResult(Status.COMPILATION_ERROR, trim(msg == null ? "Compilation failed" : msg.strip()),
                    List.of(), testCount, 0, 0);
        }
        if (finished && p.exitValue() != 0 && lines.stream().noneMatch(l -> l.startsWith("RESULT "))) {
            // The sandbox itself failed (Docker down, image missing, python3 missing...), not the user's program.
            log.error("Sandbox failed to start (exit {}): {}", p.exitValue(), readIfExists(stderr));
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Code runner is unavailable, please try again shortly");
        }
        List<CaseResult> cases = new ArrayList<>();
        for (String line : lines) {
            if (!line.startsWith("RESULT ")) continue;
            String[] parts = line.split(" ");
            int i = Integer.parseInt(parts[1]);
            Status status = switch (parts[2]) {
                case "AC" -> Status.ACCEPTED;
                case "WA" -> Status.WRONG_ANSWER;
                case "TLE" -> Status.TIME_LIMIT_EXCEEDED;
                case "MLE" -> Status.MEMORY_LIMIT_EXCEEDED;
                default -> Status.RUNTIME_ERROR;
            };
            String output = readIfExists(testsDir.resolve(i + ".out"));
            String error = readIfExists(testsDir.resolve(i + ".err"));
            if (error != null && error.isBlank()) error = null;
            if (parts[2].equals("OLE")) error = "Output limit exceeded";
            if (status == Status.MEMORY_LIMIT_EXCEEDED && error == null) error = "Memory limit exceeded";
            if (status == Status.TIME_LIMIT_EXCEEDED) error = null;
            if (output != null && output.length() > MAX_SHOWN_OUTPUT) output = output.substring(0, MAX_SHOWN_OUTPUT);
            cases.add(new CaseResult(i, status, Long.parseLong(parts[3]), Long.parseLong(parts[4]),
                    output == null ? "" : output, error == null ? null : trim(error.strip())));
        }

        boolean stoppedEarly = cases.stream().anyMatch(c -> c.status() != Status.ACCEPTED);
        if (cases.size() < testCount && !stoppedEarly) {
            // The sandbox died or was killed before finishing (e.g. heap exhausted while starting a test).
            String err = readIfExists(stderr);
            Status s = !finished ? Status.TIME_LIMIT_EXCEEDED
                    : (err != null && err.contains("OutOfMemoryError") ? Status.MEMORY_LIMIT_EXCEEDED : Status.RUNTIME_ERROR);
            if (err != null) log.debug("Runner stderr: {}", err);
            cases.add(new CaseResult(cases.size(), s, s == Status.TIME_LIMIT_EXCEEDED ? timeLimitMs : 0, 0, "",
                    s == Status.RUNTIME_ERROR ? "Program terminated unexpectedly" : null));
        }

        Status overall = cases.stream().map(CaseResult::status).filter(st -> st != Status.ACCEPTED)
                .findFirst().orElse(Status.ACCEPTED);
        long maxTime = cases.stream().mapToLong(CaseResult::timeMs).max().orElse(0);
        long peakMem = cases.stream().mapToLong(CaseResult::memoryKb).max().orElse(0);
        return new JudgeResult(overall, null, cases, testCount, maxTime, peakMem);
    }

    /** JVM flags shared by both modes. */
    private List<String> jvmFlags(int memoryLimitMb) {
        return List.of("-Xmx" + memoryLimitMb + "m", "-Xms32m", "-XX:MaxMetaspaceSize=128m",
                "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=4", "-XX:-UsePerfData", "-Xshare:auto",
                "-XX:ActiveProcessorCount=1", "-Djava.security.manager=allow", "-Dfile.encoding=UTF-8");
    }

    private List<String> runnerArgs(String classes, String tests, int count, int timeLimitMs, boolean stopOnFail) {
        return List.of(SandboxRunner.class.getName(), classes, tests, String.valueOf(count),
                String.valueOf(timeLimitMs), String.valueOf(maxOutputBytes()), String.valueOf(stopOnFail));
    }

    private List<String> processCommand(Path classes, Path testsDir, int count, int timeLimitMs, int memoryLimitMb,
                                        boolean stopOnFail) {
        List<String> cmd = new ArrayList<>();
        cmd.add(javaCmd);
        cmd.addAll(jvmFlags(memoryLimitMb));
        cmd.add("-cp");
        cmd.add(runnerDir.toString());
        cmd.addAll(runnerArgs(classes.toString(), testsDir.toString(), count, timeLimitMs, stopOnFail));
        return cmd;
    }

    /**
     * One throw-away container per execution: no network, read-only file system, no Linux capabilities,
     * an unprivileged user and hard CPU / memory / process limits. Only this run's folders are mounted.
     */
    private List<String> dockerCommand(String name, Path classes, Path testsDir, int count, int timeLimitMs,
                                       int memoryLimitMb, boolean stopOnFail) throws IOException {
        makeReadableForSandbox(testsDir.getParent(), testsDir);
        int containerMb = memoryLimitMb + 192; // heap + JVM overhead (metaspace, code cache, thread stacks)
        List<String> cmd = new ArrayList<>(dockerPrefix(name, containerMb, "/tmp:rw,size=32m"));
        cmd.addAll(List.of("-v", classes + ":/sandbox/classes:ro", "-v", testsDir + ":/sandbox/tests:rw"));
        cmd.addAll(dockerImageArgs());
        cmd.add("java");
        cmd.addAll(jvmFlags(memoryLimitMb));
        cmd.add("-cp");
        cmd.add("/sandbox/runner");
        cmd.addAll(runnerArgs("/sandbox/classes", "/sandbox/tests", count, timeLimitMs, stopOnFail));
        return cmd;
    }

    /**
     * One throw-away container per execution: no network, read-only file system, no Linux capabilities,
     * an unprivileged user and hard CPU / memory / process limits. Only this run's folders are mounted.
     */
    private List<String> dockerPrefix(String name, int containerMb, String tmpfs) {
        return List.of(dockerCmd, "run", "--rm", "--name", name,
                "--network", "none",
                "--read-only", "--tmpfs", tmpfs,
                "--user", "65534:65534",
                "--cap-drop", "ALL", "--security-opt", "no-new-privileges",
                "--memory", containerMb + "m", "--memory-swap", containerMb + "m",
                "--cpus", "1", "--pids-limit", "128", "--ulimit", "nofile=256:256",
                "--log-driver", "none",
                "-v", runnerDir + ":/sandbox/runner:ro");
    }

    private List<String> dockerImageArgs() {
        List<String> args = new ArrayList<>();
        if (cfg.dockerRuntime() != null && !cfg.dockerRuntime().isBlank()) {
            args.add("--runtime");
            args.add(cfg.dockerRuntime());
        }
        args.add(cfg.dockerImage());
        return args;
    }

    /** The container runs as "nobody": it must read this run's files and write the output files. */
    private static void makeReadableForSandbox(Path runDir, Path testsDir) throws IOException {
        try (Stream<Path> walk = Files.walk(runDir)) {
            walk.forEach(f -> {
                f.toFile().setReadable(true, false);
                if (Files.isDirectory(f)) f.toFile().setExecutable(true, false);
            });
        }
        testsDir.toFile().setWritable(true, false);
    }

    private void removeContainer(String name) {
        try {
            new ProcessBuilder(dockerCmd, "rm", "-f", name).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor(10, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            log.warn("Could not remove container {}", name, e);
        }
    }

    /** Checks Docker is reachable and pulls the sandbox image in the background if it is missing. */
    private void prepareDocker() {
        try {
            Process inspect = new ProcessBuilder(dockerCmd, "image", "inspect", cfg.dockerImage())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (inspect.waitFor(20, TimeUnit.SECONDS) && inspect.exitValue() == 0) return;
            if (cfg.dockerImage().startsWith("skillspike-sandbox")) {
                log.error("Sandbox image {} not found. Build it with: docker build -t {} sandbox/",
                        cfg.dockerImage(), cfg.dockerImage());
                return;
            }
            log.info("Pulling sandbox image {} ...", cfg.dockerImage());
            Thread.ofVirtual().start(() -> {
                try {
                    Process pull = new ProcessBuilder(dockerCmd, "pull", "-q", cfg.dockerImage())
                            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                    pull.waitFor(10, TimeUnit.MINUTES);
                    log.info("Sandbox image pull finished with exit code {}", pull.exitValue());
                } catch (Exception e) {
                    log.error("Could not pull sandbox image {}", cfg.dockerImage(), e);
                }
            });
        } catch (Exception e) {
            log.error("Docker judge mode is on, but Docker is not reachable: {}", e.getMessage());
        }
    }

    private int maxOutputBytes() {
        return (cfg.maxOutputKb() > 0 ? cfg.maxOutputKb() : 1024) * 1024;
    }

    private static java.io.File nullDevice() {
        return new java.io.File(System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null");
    }

    private static String readIfExists(Path p) throws IOException {
        return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : null;
    }

    static String trim(String s) {
        return s.length() <= MAX_ERROR_CHARS ? s : s.substring(0, MAX_ERROR_CHARS) + "\n...";
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void deleteQuietly(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // best effort
                }
            });
        } catch (IOException ignored) {
            // best effort
        }
    }
}

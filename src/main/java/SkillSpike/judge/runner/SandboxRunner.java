package SkillSpike.judge.runner;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/**
 * Runs inside the child JVM that executes user code. It has no Spring dependencies and is copied
 * to a plain folder at server start-up so it can be put on the child's class path.
 *
 * <p>Usage: {@code SandboxRunner <classesDir> <testsDir> <testCount> <timeLimitMs> <maxOutputBytes> <stopOnFail>}
 *
 * <p>For each test it reads {@code i.in}, runs {@code Main.main} with a fresh class loader (so
 * static fields start clean), writes the program's output to {@code i.out} and prints one line on
 * the real stdout: {@code RESULT <i> <STATUS> <timeMs> <memoryKb>}. The expected output is never
 * given to this process; only a SHA-256 hash of it (in {@code expected.sha}), so user code cannot
 * read the answers.
 */
public final class SandboxRunner {

    private SandboxRunner() {}

    static final SwitchableInput IN = new SwitchableInput();
    static final BoundedOutput OUT = new BoundedOutput();
    static final BoundedOutput ERR = new BoundedOutput();

    @SuppressWarnings("removal")
    public static void main(String[] args) throws Exception {
        Path classesDir = Path.of(args[0]);
        Path testsDir = Path.of(args[1]);
        int count = Integer.parseInt(args[2]);
        long timeLimitMs = Long.parseLong(args[3]);
        int maxOutput = Integer.parseInt(args[4]);
        boolean stopOnFail = Boolean.parseBoolean(args[5]);

        List<String> hashes = Files.readAllLines(testsDir.resolve("expected.sha"));
        PrintStream report = new PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                StandardCharsets.UTF_8);
        OUT.limit = maxOutput;
        ERR.limit = 64 * 1024;
        System.setIn(IN);
        System.setOut(new PrintStream(OUT, false, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(ERR, true, StandardCharsets.UTF_8));

        List<MemoryPoolMXBean> heapPools = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(p -> p.getType() == MemoryType.HEAP).toList();

        try {
            RunnerSecurityManager.install();
        } catch (UnsupportedOperationException e) {
            // JDK 24+ removed the SecurityManager. The process-level limits (and the container) still apply.
            report.println("WARN no-security-manager");
        }

        for (int i = 0; i < count; i++) {
            byte[] input = Files.readAllBytes(testsDir.resolve(i + ".in"));
            IN.reset(input);
            OUT.reset();
            ERR.reset();
            heapPools.forEach(MemoryPoolMXBean::resetPeakUsage);

            UserClassLoader loader = new UserClassLoader(classesDir);
            Outcome outcome = new Outcome();
            Thread t = new Thread(null, () -> runMain(loader, outcome), "main", 256L * 1024 * 1024);
            long start = System.nanoTime();
            t.start();
            t.join(timeLimitMs + 50);
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            System.out.flush();

            long memKb = heapPools.stream().mapToLong(p -> p.getPeakUsage().getUsed()).sum() / 1024;
            String status;
            if (t.isAlive() || outcome.timeMs > timeLimitMs) {
                status = "TLE";
                elapsed = Math.max(elapsed, timeLimitMs);
            } else if (outcome.error instanceof OutOfMemoryError) {
                status = "MLE";
            } else if (outcome.error != null) {
                status = "RE";
                ERR.writeText(describe(outcome.error));
            } else if (OUT.overflow) {
                status = "OLE";
            } else {
                String expected = i < hashes.size() ? hashes.get(i).trim() : "-";
                status = expected.equals("-") || expected.equals(sha256(normalize(OUT.text()))) ? "AC" : "WA";
            }
            if (!t.isAlive()) elapsed = outcome.timeMs;

            Files.write(testsDir.resolve(i + ".out"), OUT.bytes());
            if (ERR.size() > 0) Files.write(testsDir.resolve(i + ".err"), ERR.bytes());
            report.println("RESULT " + i + " " + status + " " + elapsed + " " + memKb);

            if (status.equals("TLE")) break; // the stuck thread cannot be stopped; end the process
            if (stopOnFail && !status.equals("AC")) break;
        }
        report.println("DONE");
        report.flush();
        Runtime.getRuntime().halt(0); // also kills any threads the user code left running
    }

    static final class Outcome {
        volatile Throwable error;
        volatile long timeMs;
    }

    private static void runMain(ClassLoader loader, Outcome outcome) {
        long start = System.nanoTime();
        try {
            Class<?> main = Class.forName("Main", true, loader);
            Method m = main.getMethod("main", String[].class);
            if (!Modifier.isStatic(m.getModifiers())) throw new IllegalStateException("main must be static");
            m.invoke(null, (Object) new String[0]);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (!(cause instanceof ExitTrappedException)) outcome.error = cause;
        } catch (ExitTrappedException e) {
            // System.exit() inside user code: treat as normal termination
        } catch (Throwable e) {
            outcome.error = e;
        } finally {
            System.out.flush();
            outcome.timeMs = (System.nanoTime() - start) / 1_000_000;
        }
    }

    private static String describe(Throwable e) {
        StringBuilder sb = new StringBuilder(e.toString());
        int shown = 0;
        for (StackTraceElement el : e.getStackTrace()) {
            if (el.getClassName().startsWith("java.lang.reflect") || el.getClassName().startsWith("jdk.internal")
                    || el.getClassName().startsWith("SkillSpike.judge")) continue;
            sb.append("\n    at ").append(el);
            if (++shown == 8) break;
        }
        return sb.toString();
    }

    /** Same rules as the server's OutputComparator: ignore \r, trailing spaces and trailing blank lines. */
    static String normalize(String s) {
        String[] lines = s.replace("\r", "").split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int end = lines.length;
        while (end > 0 && lines[end - 1].strip().isEmpty()) end--;
        for (int i = 0; i < end; i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines[i].stripTrailing());
        }
        return sb.toString();
    }

    static String sha256(String s) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    /** System.in replacement whose data is swapped for every test. */
    static final class SwitchableInput extends InputStream {
        private volatile ByteArrayInputStream current = new ByteArrayInputStream(new byte[0]);

        void reset(byte[] data) { current = new ByteArrayInputStream(data); }

        @Override public int read() { return current.read(); }
        @Override public int read(byte[] b, int off, int len) { return current.read(b, off, len); }
        @Override public int available() { return current.available(); }
    }

    /** Captures output up to a limit, then drops the rest and sets {@code overflow}. */
    static final class BoundedOutput extends OutputStream {
        private byte[] buf = new byte[8192];
        private int size;
        volatile int limit = Integer.MAX_VALUE;
        volatile boolean overflow;

        synchronized void reset() { size = 0; overflow = false; if (buf.length > (1 << 20)) buf = new byte[8192]; }

        @Override public synchronized void write(int b) {
            if (size >= limit) { overflow = true; return; }
            ensure(size + 1);
            buf[size++] = (byte) b;
        }

        @Override public synchronized void write(byte[] b, int off, int len) {
            int room = limit - size;
            if (len > room) { overflow = true; len = Math.max(room, 0); }
            ensure(size + len);
            System.arraycopy(b, off, buf, size, len);
            size += len;
        }

        private void ensure(int cap) {
            if (cap > buf.length) buf = java.util.Arrays.copyOf(buf, Math.max(cap, buf.length * 2));
        }

        synchronized int size() { return size; }
        synchronized byte[] bytes() { return java.util.Arrays.copyOf(buf, size); }
        synchronized String text() { return new String(buf, 0, size, StandardCharsets.UTF_8); }

        void writeText(String s) {
            byte[] b = ("\n" + s).getBytes(StandardCharsets.UTF_8);
            write(b, 0, b.length);
        }
    }

}

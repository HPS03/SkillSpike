#!/usr/bin/env python3
"""
SkillSpike judge harness for compiled / scripted languages (C, C++, Python, JavaScript).

Runs inside the sandbox (a Docker container, or a child process in local dev mode).

Usage:
  harness.py <lang> <srcDir> <workDir> <testsDir> <count> <timeLimitMs> <memoryMb> <maxOutputBytes> <stopOnFail>

It compiles (or syntax-checks) <srcDir>/main.<ext> into <workDir>, then runs each test i:
stdin = <testsDir>/i.in, stdout -> <testsDir>/i.out, stderr -> <testsDir>/i.err, and prints
  RESULT <i> <AC|WA|TLE|MLE|RE|OLE> <timeMs> <memoryKb>
Compile errors print "COMPILE_ERROR" and the message goes to <testsDir>/compile.err.
Only SHA-256 hashes of the expected outputs are given (expected.sha), never the outputs themselves.
Output comparison rules match OutputComparator.java exactly.
"""
import hashlib
import os
import resource
import signal
import subprocess
import sys
import threading
import time

MB = 1024 * 1024
COMPILE_TIMEOUT_S = 20


# Exactly the characters Java's Character.isWhitespace accepts (used by String.strip in OutputComparator).
JAVA_WS = " \t\n\x0b\x0c\r\x1c\x1d\x1e\x1f\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006" \
          "\u2008\u2009\u200a\u2028\u2029\u205f\u3000"


def normalize(s: str) -> str:
    lines = s.replace("\r", "").split("\n")
    while lines and lines[-1].strip(JAVA_WS) == "":
        lines.pop()
    return "\n".join(line.rstrip(JAVA_WS) for line in lines)


def sha256(s: str) -> str:
    return hashlib.sha256(s.encode("utf-8")).hexdigest()


LANGS = {
    # compile command, run command; {src} {bin} {mem} are filled in
    "c": (["gcc", "-O2", "-std=c17", "-pipe", "-o", "{bin}", "{src}", "-lm"], ["{bin}"], "c"),
    "cpp": (["g++", "-O2", "-std=c++17", "-pipe", "-o", "{bin}", "{src}"], ["{bin}"], "cpp"),
    "python": ([sys.executable, "-I", "-c", "import ast,sys; ast.parse(open(sys.argv[1]).read(), 'main.py')", "{src}"],
               [sys.executable, "-I", "-u", "{src}"], "py"),
    "javascript": (["node", "--check", "{src}"],
                   ["node", "--max-old-space-size={mem}", "--stack-size=65500", "{src}"], "js"),
}


def fill(cmd, **kw):
    return [part.format(**kw) for part in cmd]


def limits(lang, mem_mb, time_limit_ms, max_output):
    """Resource limits applied in the child just before exec."""
    def apply():
        os.setsid()  # own process group, so a timeout kills everything it started
        cpu = max(1, -(-time_limit_ms // 1000) + 1)
        resource.setrlimit(resource.RLIMIT_CPU, (cpu, cpu + 1))
        resource.setrlimit(resource.RLIMIT_FSIZE, (max_output, max_output))
        resource.setrlimit(resource.RLIMIT_NOFILE, (64, 64))
        resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
        stack = resource.RLIM_INFINITY if lang == "javascript" else mem_mb * MB
        try:
            resource.setrlimit(resource.RLIMIT_STACK, (stack, stack))
        except (ValueError, OSError):
            pass
        if lang != "javascript":  # V8 reserves lots of virtual memory; node uses --max-old-space-size
            slack = 64 if lang == "python" else 32
            address = (mem_mb + slack) * MB
            resource.setrlimit(resource.RLIMIT_AS, (address, address))
    return apply


def compile_source(lang, src, binary, tests_dir):
    cmd = fill(LANGS[lang][0], src=src, bin=binary, mem="0")
    try:
        r = subprocess.run(cmd, stdin=subprocess.DEVNULL, capture_output=True, timeout=COMPILE_TIMEOUT_S,
                           env=clean_env(), cwd=os.path.dirname(binary))
    except subprocess.TimeoutExpired:
        return "Compilation took too long"
    if r.returncode == 0:
        return None
    msg = (r.stderr or r.stdout).decode("utf-8", "replace")
    msg = msg.replace(src, "main." + LANGS[lang][2])
    return msg[:4000] or "Compilation failed"


def clean_env():
    return {"PATH": "/usr/local/bin:/usr/bin:/bin", "LANG": "C.UTF-8", "HOME": "/tmp"}


MEMORY_MARKERS = ("MemoryError", "std::bad_alloc", "heap out of memory", "Cannot allocate memory",
                  "Allocation failed")


def run_test(lang, run_cmd, i, tests_dir, work_dir, time_limit_ms, mem_mb, max_output):
    with open(os.path.join(tests_dir, f"{i}.in"), "rb") as fin, \
         open(os.path.join(tests_dir, f"{i}.out"), "wb") as fout, \
         open(os.path.join(tests_dir, f"{i}.err"), "wb") as ferr:
        start = time.perf_counter()
        p = subprocess.Popen(run_cmd, stdin=fin, stdout=fout, stderr=ferr, cwd=work_dir, env=clean_env(),
                             preexec_fn=limits(lang, mem_mb, time_limit_ms, max_output), close_fds=True)
        timed_out = threading.Event()

        def kill():
            timed_out.set()
            try:
                os.killpg(p.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass

        timer = threading.Timer(time_limit_ms / 1000 + 0.15, kill)
        timer.start()
        _, status, usage = os.wait4(p.pid, 0)
        elapsed_ms = int((time.perf_counter() - start) * 1000)
        timer.cancel()
        p.returncode = 0  # already reaped by wait4
        try:
            os.killpg(p.pid, signal.SIGKILL)  # anything it left running
        except (ProcessLookupError, PermissionError):
            pass

    mem_kb = usage.ru_maxrss  # kilobytes on Linux
    cpu_ms = int((usage.ru_utime + usage.ru_stime) * 1000)
    err_path = os.path.join(tests_dir, f"{i}.err")
    with open(err_path, "rb") as f:
        err = f.read(8000).decode("utf-8", "replace")

    sig = os.WTERMSIG(status) if os.WIFSIGNALED(status) else 0
    code = os.WEXITSTATUS(status) if os.WIFEXITED(status) else 0
    if timed_out.is_set() or sig == signal.SIGXCPU or cpu_ms > time_limit_ms or elapsed_ms > time_limit_ms + 100:
        return "TLE", max(elapsed_ms, time_limit_ms), mem_kb
    if sig == signal.SIGXFSZ or os.path.getsize(os.path.join(tests_dir, f"{i}.out")) >= max_output:
        return "OLE", elapsed_ms, mem_kb
    if sig or code != 0:
        if any(m in err for m in MEMORY_MARKERS) or mem_kb >= mem_mb * 1024 * 0.95:
            return "MLE", elapsed_ms, mem_kb
        note = f"Killed by signal {signal.Signals(sig).name}" if sig else f"Exit code {code}"
        with open(err_path, "w", encoding="utf-8") as f:
            f.write((err.strip() + "\n" if err.strip() else "") + note)
        return "RE", elapsed_ms, mem_kb
    return "OK", elapsed_ms, mem_kb


def main():
    (lang, src_dir, work_dir, tests_dir, count, time_limit_ms, mem_mb, max_output, stop_on_fail) = sys.argv[1:10]
    count, time_limit_ms, mem_mb, max_output = int(count), int(time_limit_ms), int(mem_mb), int(max_output)
    stop_on_fail = stop_on_fail == "true"
    if lang not in LANGS:
        print("COMPILE_ERROR", flush=True)
        open(os.path.join(tests_dir, "compile.err"), "w").write(f"Unsupported language: {lang}")
        return

    ext = LANGS[lang][2]
    src = os.path.join(src_dir, f"main.{ext}")
    if lang in ("c", "cpp"):
        binary = os.path.join(work_dir, "main")
    else:
        # scripts are run from the read/write work dir so the source dir can stay read-only
        binary = os.path.join(work_dir, f"main.{ext}")
        with open(src, "rb") as a, open(binary, "wb") as b:
            b.write(a.read())
        src = binary

    error = compile_source(lang, src, binary, tests_dir)
    if error is not None:
        with open(os.path.join(tests_dir, "compile.err"), "w", encoding="utf-8") as f:
            f.write(error)
        print("COMPILE_ERROR", flush=True)
        return

    with open(os.path.join(tests_dir, "expected.sha")) as f:
        hashes = [h.strip() for h in f.read().split("\n")]
    run_cmd = fill(LANGS[lang][1], src=src, bin=binary, mem=str(mem_mb))

    for i in range(count):
        status, ms, kb = run_test(lang, run_cmd, i, tests_dir, work_dir, time_limit_ms, mem_mb, max_output)
        if status == "OK":
            expected = hashes[i] if i < len(hashes) else "-"
            with open(os.path.join(tests_dir, f"{i}.out"), "rb") as f:
                actual = f.read().decode("utf-8", "replace")
            status = "AC" if expected == "-" or expected == sha256(normalize(actual)) else "WA"
        print(f"RESULT {i} {status} {ms} {kb}", flush=True)
        if stop_on_fail and status != "AC":
            break
    print("DONE", flush=True)


if __name__ == "__main__":
    main()

# SkillSpike

SkillSpike is a **Spring Boot 4, MySQL and React** platform for practicing data structures and algorithms. Solve problems on your own or invite someone to code with you in a live room.

[Quick start](#quick-start) · [Features](#features) · [How the judge works](#how-the-judge-works)

![SkillSpike coding room with Pair With Target Sum on the left and a live Java editor and shared console on the right](docs/screenshots/coding-room.webp)

<details>
<summary>See the accepted Java run and language options</summary>

### Test results

Both example cases passed for **Pair With Target Sum**. The console shows a runtime of **39 ms** for this run.

![Accepted Java run with two green test cases and a runtime of 39 ms](docs/screenshots/accepted-run.webp)

### Language selection

![Editor menu with Java, C++, C, Python 3 and JavaScript](docs/screenshots/languages.webp)

</details>

## Features

- Browse and filter problems by difficulty and topic
- Write code in **Java, C++, C, Python 3 or JavaScript** in the browser, **Run** on the examples (or your
  own input), **Submit** against hidden tests
- Verdicts: Accepted, Wrong Answer, Time Limit Exceeded, Memory Limit Exceeded, Runtime Error, Compilation Error
- Submission history and a dashboard: solved count, progress by difficulty/topic, acceptance rate, streaks, activity heatmap
- **Code together:** shared rooms where friends anywhere edit the same file live, with each other's
  cursors, a shared input box and shared run results
- **Every run in its own Docker container** with preset time and memory limits (like LeetCode/HackerRank)
- Admin screens for problems, test cases, users and roles
- 16 original practice problems included (loaded on first start)

---

## Quick start

### Option A: local development (no MySQL needed)

Requirements: **JDK 21** (a JDK, not a JRE) and **Node 20+**.

```bash
# 1. Backend on http://localhost:8080, using an H2 file database in ./data
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# 2. Frontend on http://localhost:5173 (proxies /api to the backend)
cd frontend
npm install
npm run dev
```

The `dev` profile creates an admin account: **admin / admin12345**.

Java runs without anything else installed. C, C++, Python and JavaScript also need `gcc`, `g++`,
`python3` and `node` on your machine. The `dev` profile runs them as plain child processes with time,
memory and output limits but **no sandbox**, so that's for your own use only. Anywhere other people can
submit code, use `JUDGE_MODE=docker`.

### Option B: backend with your local MySQL

```bash
export DB_PASSWORD='your-mysql-password'
export JWT_SECRET="$(openssl rand -base64 48)"
export ADMIN_USERNAME=admin ADMIN_PASSWORD='choose-a-password'
./mvnw spring-boot:run
```

The database `skillspike` is created automatically. On Windows (PowerShell) use
`$env:DB_PASSWORD="..."` instead of `export`.

> If you already have a `skillspike` database from the earlier version of the project, drop it
> (`DROP DATABASE skillspike;`) before the first run. The tables changed, and new required
> columns cannot be added to old rows automatically.

### Real-time rooms in local development

Rooms also need the collab server (Node 20+):

```bash
cd collab && npm install && npm start      # ws://localhost:1234, Vite proxies /collab to it
```

To use Docker sandboxes locally, build the sandbox image once and start the backend with
`JUDGE_MODE=docker`:

```bash
docker build -t skillspike-sandbox:latest sandbox/
JUDGE_MODE=docker ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### Option C: everything in Docker

```bash
cp .env.example .env      # then edit the passwords and the JWT secret
docker compose up --build
```

Open http://localhost:8081. This starts MySQL, the backend, the collab server and an nginx
container that serves the frontend and proxies `/api` and `/collab`. In this setup every run and
submission executes in its own Docker container (`JUDGE_MODE=docker`).

> On Linux the backend needs the host folder `/tmp/skillspike-judge` (created automatically) and
> access to `/var/run/docker.sock`. Docker Desktop on Windows and macOS handles both.

---

## Configuration

All settings are environment variables (see `src/main/resources/application.properties`).

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | local MySQL `skillspike` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / empty | Database login |
| `JWT_SECRET` | dev-only value | **Set this in production**, 32+ characters |
| `JWT_EXPIRATION_MINUTES` | `1440` | Token lifetime |
| `CORS_ORIGINS` | `http://localhost:5173,...` | Allowed browser origins |
| `ADMIN_USERNAME` / `ADMIN_EMAIL` / `ADMIN_PASSWORD` | empty | Admin account created at start-up if missing |
| `JUDGE_MAX_CONCURRENT` | `0` (one per CPU core) | Submissions judged at the same time |
| `SUBMIT_COOLDOWN_MS` | `1500` | Minimum gap between a user's runs/submissions |
| `SEED_PROBLEMS` | `true` | Load the built-in problems when the table is empty |
| `JUDGE_MODE` | `process` | `process` = child JVM; `docker` = a fresh container for every run |
| `JUDGE_DOCKER_IMAGE` | `skillspike-sandbox:latest` | Image for sandbox containers (built from `sandbox/`) |
| `JUDGE_ALLOW_UNSANDBOXED` | `false` (`true` in `dev`) | Allow C/C++/Python/JS without Docker (local dev only) |
| `JUDGE_DOCKER_RUNTIME` | empty | e.g. `runsc` to run sandboxes under gVisor |
| `COLLAB_INTERNAL_KEY` | dev-only value | Shared secret so the collab server can save room code (**set in production**) |

---

## Code together (real-time rooms)

1. Open a problem and click **Practice together**, or go to **Rooms** to create a blank room.
2. Click **Invite** and send the link. Friends log in and land in the same room.
3. Everyone edits the same file at the same time. Each person's cursor and selection shows live with
   their name and colour, and the People tab lists who is in the room (10 people max).
4. **Run** and **Submit** use the shared code. Results appear for everyone, labelled with who ran them.
   A submission counts for the person who clicked Submit.

How it works:

- Editing uses **Yjs**, a shared-editing library: edits made at the same moment merge
  automatically, so no one's typing is lost or overwritten. Undo only undoes your own changes.
- The **collab server** (`collab/`, Node) relays edits and cursors over WebSockets. It checks every
  connection with the backend (your login token must be valid and the room must exist), starts each
  room from the code saved in MySQL, and saves the code back a few seconds after edits stop.
- **One execution per room at a time.** If two people press Run together, only one run happens and the
  other person sees a short "already running" message. Different rooms and users still run in
  parallel, up to `JUDGE_MAX_CONCURRENT`; extra runs wait in a queue.

## Languages

| Language | Version in the sandbox | Compile / run | Time limit |
|---|---|---|---|
| Java | 21 | in-server `javac`, sandboxed JVM, class `Main` | 1× |
| C++ | C++17 (g++ -O2) | `g++ -O2 -std=c++17` | 1× |
| C | C17 (gcc -O2) | `gcc -O2 -std=c17 -lm` | 1× |
| Python | 3 | syntax check, then `python3 -I` | 3× |
| JavaScript | Node.js | `node --check`, then `node` | 1.5× |

Every program reads **stdin** and writes **stdout**. Each problem has a starter template for every
language: Java has hand-written starters that already parse the input, and the other languages get a
template that reads stdin. Admins can set their own starter per language in the problem editor.
Slower languages get proportionally more time, as on LeetCode and HackerRank. In a room, the language
is shared: switching it changes it for everyone and loads that language's template.

C, C++, Python and JavaScript run through `harness.py` (in `src/main/resources/judge/`) inside the
sandbox:

1. It compiles or syntax-checks the code.
2. It runs each test as its own process, with limits on CPU time, memory, output size, open files and
   core dumps, plus a wall-clock timeout that kills the whole process group.
3. It reports results in the same format as the Java runner. Like the Java runner, it only receives
   hashes of the expected outputs.

## How the judge works

Submissions are Java programs with a `public class Main` that read **stdin** and write **stdout**.
Each problem has a starter template that already parses the input.

1. **Compile inside the server** with the JDK's built-in compiler (`javax.tools`). This avoids
   starting a separate `javac` process, which saves roughly 0.5–1 s per submission.
2. **Run in an isolated sandbox per submission.** With `JUDGE_MODE=docker` (the Docker Compose
   default) each run starts a **fresh, throw-away Docker container**:
   - no network
   - read-only filesystem
   - all Linux capabilities dropped, plus `no-new-privileges`
   - unprivileged user (`nobody`)
   - limits: 1 CPU, the problem's memory limit (+ JVM overhead), 128 processes, 256 open files

   The container sees only that run's folders and is force-removed on timeout. With
   `JUDGE_MODE=process` it's a child JVM with the same memory and time limits, which is faster for
   local development. Either way each test loads the user classes with a fresh class loader, so
   static fields start clean, and the environment is empty (no secrets).
3. **Sandbox.** User classes get a protection domain that only allows reading the JDK and their
   own classes. Files, network, starting processes, environment variables, reflection hacks and
   `System.exit` are all blocked. The Docker setup also caps processes and memory.
4. **Answers never reach user code.** The child process only gets SHA-256 hashes of the expected
   outputs, which lets it stop at the first failing test, like LeetCode.
5. **Output comparison** ignores `\r`, trailing spaces and trailing blank lines.

The judge relies on the Java SecurityManager, so **run the backend on Java 21**. JDK 24 and later
removed the SecurityManager. On those versions the judge still runs, but without the in-process
sandbox, leaving only the process and container limits.

## Performance choices

- **Backend:** virtual threads; Caffeine caches for problem lists, details and judge test data
  (cleared on admin edits); list queries that select only the needed columns; solved and
  acceptance counters stored directly, so lists never aggregate submissions; indexes on every hot
  query; HikariCP with MySQL prepared-statement caching; gzip responses; `open-in-view` off.
- **Judge:** in-process compilation, one JVM per submission (not per test), and stop at the first
  failure. A typical submission with ~10 tests takes **~0.3–0.4 s end to end** in process mode.
  Docker mode adds roughly 0.5 s for the container to start; that's the cost of full isolation.
- **Rooms:** edits travel as tiny binary updates (only the change, not the whole file). A teammate's
  keystroke shows up within milliseconds on a local network. The room code (~32 KB gzipped) only
  loads when you open a room.
- **Frontend:** Vite build with code splitting per page. The initial load is ~80 KB gzipped. The
  editor is CodeMirror 6 (much lighter than Monaco) and loads only on problem pages, prefetched in
  the background while you browse. Problem pages prefetch on hover, recent GET responses are cached
  on the client, and code drafts autosave locally.

---

## API overview

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | public |
| GET | `/api/auth/me` | logged in |
| GET | `/api/problems?difficulty=&category=&search=&page=&size=` | public |
| GET | `/api/problems/categories`, `/api/problems/{slug or id}` | public |
| POST | `/api/problems/{id}/run` `{code, language, customInput?}` | logged in |
| POST | `/api/problems/{id}/submit` `{code, language}` | logged in |
| GET | `/api/problems/{id}/submissions`, `/api/submissions/me`, `/api/submissions/{id}` | logged in (own) |
| GET | `/api/dashboard/me` | logged in |
| POST | `/api/rooms` `{problemSlug?, title?}` | logged in |
| GET | `/api/rooms/mine`, `/api/rooms/{code}` | logged in |
| POST | `/api/rooms/{code}/run`, `/api/rooms/{code}/submit` | logged in (one run per room at a time) |
| WS | `/collab/{code}?token=<jwt>` | logged in (Yjs sync protocol) |
| GET/PUT/DELETE | `/api/users/{id}` | self or admin |
| GET/POST | `/api/users` | admin |
| PATCH | `/api/users/{id}/role` | admin |
| GET/POST/PUT/DELETE | `/api/admin/problems[/{id}]` | admin |
| POST/PUT/DELETE | `/api/admin/problems/{id}/testcases[/{testId}]` | admin |

Send the token as `Authorization: Bearer <token>`. Errors are JSON:
`{status, error, message, path, fieldErrors?}`.

---

## Adding problems

- **From the UI:** log in as admin → Admin → New problem. Mark tests as *Sample* to show them as
  examples; the rest stay hidden.
- **Built-in set:** edit `scripts/generate_seed_problems.py`, run
  `python3 scripts/generate_seed_problems.py`, and add a Java reference solution to
  `src/test/resources/reference/<slug>.java` and a Python one to
  `src/test/resources/reference-python/<slug>.py`. `SeedProblemsJudgeTest` checks that both reference
  solutions are accepted and every starter template compiles.

All included problems are original. Don't import LeetCode's problem statements; use your own
problems or openly licensed sets.

## Tests

```bash
./mvnw test                          # 61 tests: judge (all 5 languages), all seed problems, API + rooms
docker build -t skillspike-sandbox:latest sandbox/
JUDGE_TEST_MODE=docker ./mvnw test   # same judge tests, but every run in a Docker container
cd collab && npm test                # two live clients editing one room, auth checks
cd frontend && npm run build         # type-check + production build
```

## Project layout

```
src/main/java/SkillSpike/
  config/       security, properties, data seeder
  controller/   REST endpoints
  dto/          request/response records
  entity/       JPA entities
  exception/    API errors + global handler
  judge/        compiler + sandboxed runner (judge/runner runs inside the child JVM)
  repository/   Spring Data repositories
  security/     JWT service and filter
  service/      business logic
sandbox/        Docker image used for every sandboxed run (Java, GCC, Python, Node.js)
frontend/       React + Vite app
collab/         real-time collaboration server (Node, Yjs over WebSockets)
scripts/        seed problem generator
```

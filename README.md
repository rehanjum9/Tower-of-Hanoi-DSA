# Tower of Hanoi: The 20-Minute Challenge! — Java DSA Core + REST API

This project has three layers:

1. **The DSA core** (`com.towerofhanoi.dsa`) — the custom Stack ADT, move
   validation, the recursive solver, the state-aware hint algorithm, and
   the game session logic (Undo, Restart, difficulty switching, move
   history, victory detection). Pure Java, zero dependencies, tested with
   a hand-rolled test harness.
2. **The web layer** (`com.towerofhanoi.web`) — a minimal Spring Boot
   REST API that exposes the DSA core over HTTP/JSON.
3. **The frontend** (`src/main/resources/static/`) — a vanilla HTML/CSS/JS
   single-page game board that talks to the REST API. It is a
   premium-styled dark-theme dashboard, but the underlying code is plain,
   commented, framework-free JavaScript. **Phase 5** added the real
   20-minute challenge countdown, timeout enforcement, the interactive
   Step-by-Step Learning Mode, and the Final Performance Summary - see
   "Phase 5: Challenge Timer, Learning Mode & Final Summary" below.

No React, TypeScript, Tailwind, or database anywhere in this project.

See `REQUIREMENTS.md` for how every piece here maps back to the
professor's assignment brief and grading rubric.

## What is Spring Boot, and what is a REST API? (plain-language primer)

**A REST API** is just a set of URLs a program can send HTTP requests to
(the same kind of request a browser sends when you visit a web page) to
ask a server to do something and get an answer back as structured data -
in this project, that data is JSON. Instead of a human clicking links in
a browser, it's code asking "please start a new 3-disk game" or "please
make this move" and getting a predictable, structured answer back.

**Spring Boot** is a Java framework that removes almost all of the
tedious setup normally needed to accept and respond to those HTTP
requests. Without it, you would need to manually start a web server,
manually parse raw HTTP text, and manually convert Java objects to and
from JSON by hand. Spring Boot does all of that automatically once you
add a couple of annotations (`@RestController` tells it "this class
handles web requests"; `@PostMapping("/move")` tells it "this method
handles requests to this exact URL"). In this project, Spring Boot is
used **only** as that communication bridge - every line of actual Tower
of Hanoi logic still lives in the plain Java classes from Phases 1 and 2
(`com.towerofhanoi.dsa`), completely unaware that Spring Boot exists.

## Project structure

```
src/main/java/com/towerofhanoi/
    HanoiApplication.java   Spring Boot entry point (starts the server)

    dsa/                     <-- the DSA core; knows nothing about Spring Boot
        DiskStack.java       Custom array-based Stack ADT (one peg)
        Move.java            Simple data holder: one disk move (disk, from, to)
        GameBoard.java       Three pegs + Tower of Hanoi move-legality rules
        HanoiSolver.java     Recursive full solver + recursive state-aware hint
        GameEngine.java      One play session: Undo, Restart, difficulty,
                             move history, victory detection, move counting

    web/                     <-- new in Phase 3; the HTTP/JSON bridge
        GameController.java  The only class with @RestController / @PostMapping
        GameStateData.java   JSON <-> GameEngine conversion (the "stateless" bridge)
        MoveData.java        JSON-friendly twin of dsa.Move
        GameResponse.java    Shared response shape for /new /move /hint /undo /restart /difficulty
        SolutionResponse.java Response shape for /solution (learning mode)
        ErrorResponse.java   Response shape for 400 Bad Request

src/main/resources/
    application.properties  Minimal Spring Boot config
    static/                  <-- the frontend, new in Phase 4
        index.html           Page structure: board, metrics, learning panel, modals
        style.css            Premium dark theme, responsive layout, accessibility
        script.js            API calls, rendering, click-to-select interaction

src/test/java/com/towerofhanoi/
    dsa/                     Dependency-free tests (no JUnit, no Spring) - unchanged since Phase 2
        TestHarness.java         Tiny hand-rolled pass/fail test helper
        DiskStackTest.java       Tests for DiskStack
        GameBoardTest.java       Tests for GameBoard
        HanoiSolverTest.java     Tests for the recursive solver
        HintAlgorithmTest.java   Exhaustive BFS-verified proof of hint optimality
        GameEngineTest.java      Tests for Undo/Restart/difficulty/history/victory
        AllTests.java            Runs every DSA test class and prints a summary

    web/                     New in Phase 3: tests for the REST API
        GameControllerIntegrationTest.java   17 tests using Spring's MockMvc

pom.xml, mvnw, mvnw.cmd, .mvn/   Maven + Maven Wrapper (new in Phase 3)
```

## Class responsibilities (who does what, and why)

### DSA core (`com.towerofhanoi.dsa`) — unchanged since Phase 2

- **`DiskStack`** — a generic, reusable, array-based Stack. It only knows
  "push a number, pop a number, peek at the top, tell me if I'm empty or
  full." It has **zero knowledge of Tower of Hanoi rules** — that keeps it
  simple and keeps the rules in one single place instead of scattered
  around.
- **`Move`** — a small read-only label for one disk movement: which disk,
  from which peg, to which peg.
- **`GameBoard`** — the actual Tower of Hanoi rules engine: three
  `DiskStack`s (pegs A, B, C), move legality, the puzzle's own move
  counter, and validated reconstruction from raw disk arrays.
- **`HanoiSolver`** — two independent recursive algorithms: `solve()`
  (the full classic optimal solution) and `findOptimalHint()` (the
  state-aware next-move hint, proven optimal across all 351 legal
  configurations for 3/4/5 disks — see Phase 2's notes below).
- **`GameEngine`** — one play session on top of a `GameBoard`: move
  history, Undo, Restart, difficulty switching, victory detection that
  never double-counts, and the puzzle-vs-challenge move counting rules.
  **New in Phase 3:** a second constructor,
  `GameEngine(numberOfDisks, pegA, pegB, pegC, moveHistory, cumulativeValidMoves)`,
  that rebuilds a session from data handed to it (rather than always
  starting fresh) — this is what makes the stateless REST API possible,
  and `validateDifficulty()` was widened from `private` to
  `public static` so the web layer can reuse the exact same check.

### Web layer (`com.towerofhanoi.web`) — new in Phase 3

- **`HanoiApplication`** — the only class with a `main()` method. Starts
  the embedded web server and nothing else; it has no game logic.
- **`GameController`** — the **only** bridge between HTTP and the DSA
  core. Every method: (1) turns incoming JSON into DSA objects via
  `GameStateData`, (2) calls `GameEngine`/`HanoiSolver` to do the real
  work, (3) turns the result back into JSON. See "Why the backend is
  stateless" below.
- **`GameStateData`** — the plain, JSON-friendly snapshot of a game
  session that travels in both directions between the browser and the
  server. `toEngine()` rebuilds a real `GameEngine`; `fromEngine()`
  takes a snapshot of one. This is the one class that bridges the JSON
  world and the DSA world — `GameEngine` itself never imports anything
  from the `web` package, keeping the DSA core completely independent of
  Spring Boot.
- **`MoveData`**, **`GameResponse`**, **`SolutionResponse`**,
  **`ErrorResponse`** — small, logic-free DTOs (data classes), with
  public fields Jackson can read/write directly. No getters/setters
  needed, which keeps them as short as possible.

### Frontend (`static/`) — new in Phase 4

- **`index.html`** — page structure only: the three pegs, the
  difficulty/control buttons, the metrics panel, the move history list,
  the DSA learning panel, the victory modal, and the Phase 5 timer/
  learning-mode placeholder regions. No inline styles or inline scripts.
- **`style.css`** — every visual rule, as plain CSS custom properties
  (`:root { --color-accent: ... }`) so the whole theme can be re-tuned
  from one place. No preprocessor, no build step.
- **`script.js`** — the only file with logic. It does not implement any
  Tower of Hanoi rule; its entire job is: send the player's click to the
  REST API, take back whatever JSON Java returns, and draw it. See "Why
  the backend is stateless" and "Frontend state management" below for
  the two design decisions that matter most here.

## UI design rationale

The brief asked for a "premium, modern, professionally designed" look
without "excessive gradients, glassmorphism, glowing effects, [or]
decorative elements." The approach taken:

- **One consistent dark surface system** (`--color-bg` / `--color-surface`
  / `--color-surface-alt`), not a different background per section —
  this is what makes a dark UI read as "premium" rather than "default
  dark mode," and it is cheap to keep consistent since every panel pulls
  from the same three custom properties.
- **A single accent colour** (`--color-accent`, an indigo-blue) used
  sparingly — for the active difficulty, the Start Challenge button, and
  focus rings — rather than colouring everything, so it stays meaningful
  instead of decorative.
- **Real borders and flat shadows**, not glassmorphism/blur: `.panel`
  uses a 1px border plus a soft two-layer `box-shadow` for depth. This
  reads clearly even on a projector, unlike translucency effects that
  wash out under bright classroom lighting.
- **The disk colours are exactly the brief's requirement** (disk 1
  green, 2 purple, 3 red; blue and amber added for disks 4-5), with the
  disk number always printed on top of the colour, so identification
  never depends on colour alone (an explicit accessibility requirement).
- **Animations are small and purposeful**: a disk gets a brief highlight
  pulse only on the move that just placed it (`disk-just-moved`), and a
  hint highlights exactly two pegs (amber source, green target) for 4
  seconds. Nothing animates continuously or decoratively, and
  `@media (prefers-reduced-motion: reduce)` turns every animation/
  transition near-instant for players who have that OS setting on.

## Frontend state management ("one authoritative state")

`script.js` keeps exactly one variable, `currentState`, holding the
*exact* `GameStateData` JSON the backend last returned. Every rendering
function (`renderBoard`, `renderMetrics`, `renderMoveHistory`,
`renderStackTrace`) reads only from that one variable — nothing in the
UI keeps its own separate copy of "what the board looks like." After
every API call, `applyResponse()` overwrites `currentState` with the
backend's response and re-renders everything from it. This means the
displayed board can never drift out of sync with what Java actually
computed, because there is only ever one source of truth for it on the
page.

**Preventing overlapping requests:** a single boolean, `requestInFlight`,
is checked at the top of every action (move, hint, undo, restart,
difficulty switch) and set for the duration of the API call. While it is
true, clicking a peg or a button does nothing at all — the click is
simply ignored, not queued. Because the whole page only ever has at most
one request in flight, there is no scenario where an older, slower
response could arrive after a newer one and overwrite fresher data with
stale data — the classic "race condition" this requirement is about
becomes structurally impossible rather than something being carefully
avoided at runtime.

## Why the backend is stateless

A simple desktop program could keep one `GameEngine` object alive in
memory for as long as it runs. A web server is different: many different
players could be using it at once, and this project deliberately avoids
a database or any shared, server-side "current game" memory (the brief
asks for this, and it matters practically too: this app may run on
Vercel, where a request can land on a different, short-lived container
each time with nothing shared between them).

So instead: **every request that acts on a game carries the player's
current game state as JSON** (`GameStateData`) in its body. Each endpoint
rebuilds a brand-new `GameEngine` from that JSON, performs exactly one
action, and sends the new state back. The browser's only job is to
remember the state it was last given and send it back next time. Because
the server never remembers anything between requests, two different
players' games can never collide - there is no shared memory for them to
collide in.

**How victory avoids being double-counted:** every mutating endpoint
checks `engine.isPuzzleSolved()` *before* and *after* its one action, and
reports `justCompleted: true` only on the exact "not solved → solved"
transition. Re-sending an already-solved state (a retry, a duplicate
request, or polling) always has `wasSolvedBefore = true`, so the
comparison correctly stays `false` — no matter how many times the same
state is resent. Restarting or switching difficulty always builds a
fresh, unsolved board; whatever happened to the previous puzzle was
already reported once, on the request that caused it, and is never
re-evaluated afterward. See the `GameController` class comment for the
full reasoning, and `GameEngineTest`/`GameControllerIntegrationTest` for
the tests that check it.

## The Hint Algorithm — why it needed independent verification (Phase 2)

A naive approach to "suggest the next move" is to just replay the fixed
7/15/31-step solution generated by `solve()`. That breaks the moment a
player makes a *legal* move that isn't the textbook one (very easy to do
— e.g. picking the "other" empty peg on move 1), because the fixed script
no longer matches reality.

`findOptimalHint()` instead looks at the disks' **actual current pegs**
every time it's called, and works out the "spare" peg fresh at each
recursive step from where disks *actually* are (not from an assumed
role) — see the method's own Javadoc in `HanoiSolver.java` for the full
reasoning. This claim was checked exhaustively, not just asserted:
`HintAlgorithmTest` enumerates **all 3ⁿ legal board configurations** for
n = 3, 4, and 5 disks (27 + 81 + 243 = 351 total) and compares the
recursive hint against an independent Breadth-First Search over the
legal-state graph (used only in test code, never in the game itself).
Result: **0 mismatches across all 351 configurations.**

## Building and running the Spring Boot application

Requires JDK 21+ (tested with JDK 26, targeting the `--release 21`
bytecode level via the `java.version` property in `pom.xml`). Maven does
**not** need to be installed separately — the **Maven Wrapper**
(`mvnw`/`mvnw.cmd`) downloads the exact right Maven version automatically
on first use.

From the project root:

```bash
# Linux/Mac/Git-Bash:
./mvnw spring-boot:run

# Windows PowerShell/cmd:
mvnw.cmd spring-boot:run
```

This starts the server on **http://localhost:8080** and serves the
**complete application** — open that URL in a browser and the full game
(board, controls, metrics, learning panel) loads immediately; nothing
else needs to be started separately. The REST API itself is under
`http://localhost:8080/api/hanoi/...` (see below), and the frontend
calls it automatically as you play.

To stop the server, press Ctrl+C in the terminal running it.

### Testing gameplay before the Phase 5 timer exists

The header's **"Start Challenge (dev preview)"** button is a clearly
labelled, temporary stand-in: for now, clicking it just calls
`POST /api/hanoi/new` so the board becomes playable immediately, without
waiting for a real 20-minute countdown that does not exist yet. This is
documented on the page itself (the yellow banner under the header) so it
is never presented as finished functionality. In Phase 5, this same
button will be extended to also start the real countdown — it is not a
hack that gets deleted later, only its "(dev preview)" labelling and
banner text will go away once the timer is wired in.

## Docker and Vercel deployment (Phase 8A - preparation only, not deployed yet)

This section documents how to build and run the production container
locally. **Nothing has been deployed to Vercel yet** - this is
preparation, verified locally, ready for a deliberate deployment step
later.

### Building and running the container locally

Requires Docker Desktop (or any Docker-compatible engine) running
locally.

```bash
docker build -f Dockerfile.vercel -t tower-of-hanoi-dsa .
docker run -d -p 8080:8080 --name hanoi tower-of-hanoi-dsa
```

Then open **http://localhost:8080** exactly as with `./mvnw spring-boot:run`
- same homepage, same REST API, same everything. Stop it with
`docker stop hanoi && docker rm hanoi`.

### Why the file is named `Dockerfile.vercel`

Vercel's Container Runtime looks for a file with this exact name first,
and when present, builds it directly as a container deployment - this
takes precedence over Vercel trying to auto-detect a framework for what
is, from the outside, "just a Maven project." No `vercel.json` is needed
for this: it is only required to *force* container mode when a
`Dockerfile.vercel` isn't already doing that job, or for multi-service
projects - neither applies here (one Dockerfile, one service).

### The one Vercel project setting this deployment will need: `PORT`

Vercel's Container Runtime routes incoming traffic to port **80** by
default, or to whatever port you set as the `PORT` environment variable
in the Vercel project's own settings (Project → Settings → Environment
Variables) - Vercel then injects that same value into the running
container. `application.properties` reads it directly
(`server.port=${PORT:8080}`), falling back to **8080** when no `PORT` is
set at all - which is exactly what happens in ordinary local development
and in the plain `docker run` command above, so neither of those changed
at all.

**When this project is actually deployed** (a later phase, not yet), the
Vercel project's environment variables need `PORT=8080` added, so
Vercel's router and the container agree on the same port. Without this
one setting, Vercel would route to port 80 while the container is only
listening on 8080, and every request would fail to connect.

### What was verified locally before this was written

- The image builds successfully with Docker Desktop installed on this
  machine (confirmed; Docker was not running, so it was started first,
  then the build and the checks below were run against the real result -
  see the Phase 8A summary for the full list).
- The container serves the homepage, `style.css`, `script.js`, and the
  REST API (`/api/hanoi/new`, `/api/hanoi/solution`) correctly on its
  default port.
- Setting `-e PORT=3000` on `docker run` made the container listen on
  3000 instead of 8080, confirmed by both the startup log and a real
  request - proving the exact mechanism Vercel's Container Runtime relies
  on actually works in this image.
- `docker stop` triggers Spring Boot's graceful shutdown log output
  ("Commencing graceful shutdown... Graceful shutdown complete") and the
  container exits with code 143 (a clean SIGTERM exit, not a crash) -
  this matters because Vercel sends SIGTERM with a 30-second grace period
  when scaling a container down.
- The frontend's only API base URL is the relative path `/api/hanoi`
  (same-origin), and the only `localhost`/`127.0.0.1` reference anywhere
  in `script.js` is the development-only timer test hook's own guard
  condition - confirmed by searching the file directly. Once deployed,
  that hostname check will correctly evaluate to false on a real Vercel
  domain, so the hook will not exist there at all (see Phase 6's notes on
  this same mechanism).
- The stateless backend design (no server-side session, no shared
  in-memory game state - see "Why the backend is stateless" above) was
  already built for exactly this kind of environment: a container that
  can be scaled, restarted, or replaced at any time without losing
  anything, because nothing worth losing is ever stored in it.

## REST API reference

All endpoints are under `/api/hanoi`. Every endpoint that acts on a game
(`/new`, `/move`, `/hint`, `/undo`, `/restart`, `/difficulty`) returns the
same `GameResponse` shape, so the frontend always knows where to find
things no matter which action it just asked for.

Simple single values (which peg, how many disks) are sent as **query
parameters**; the whole game state is sent as the **JSON request body**,
since it is a complex object. This mixing is a deliberate, simple choice:
query parameters for simple scalars, a JSON body for the one complex
object every endpoint needs.

### `POST /api/hanoi/new?numberOfDisks=3`

Starts a brand-new puzzle. No request body needed.

```json
// Response 200 OK
{
  "state": {
    "numberOfDisks": 3,
    "pegA": [3, 2, 1],
    "pegB": [],
    "pegC": [],
    "moveHistory": [],
    "cumulativeValidMoves": 0
  },
  "minimumMoves": 7,
  "puzzleSolved": false,
  "justCompleted": false,
  "actionSucceeded": true,
  "message": "New 3-disk puzzle started.",
  "hint": null
}
```

### `POST /api/hanoi/move?fromPeg=A&toPeg=C`

Body: the current `GameStateData` (no wrapper object).

```json
// Request body
{
  "numberOfDisks": 3, "pegA": [3,2,1], "pegB": [], "pegC": [],
  "moveHistory": [], "cumulativeValidMoves": 0
}
```

```json
// Response 200 OK (legal move)
{
  "state": {
    "numberOfDisks": 3, "pegA": [3,2], "pegB": [], "pegC": [1],
    "moveHistory": [{"diskSize":1,"fromPeg":"A","toPeg":"C"}],
    "cumulativeValidMoves": 1
  },
  "minimumMoves": 7, "puzzleSolved": false, "justCompleted": false,
  "actionSucceeded": true, "message": "Moved disk from Peg A to Peg C.", "hint": null
}
```

```json
// Response 200 OK (illegal move - e.g. Peg B was empty); state/counters unchanged
{
  "actionSucceeded": false,
  "message": "Peg B has no disks to move.",
  "state": { "...": "exactly what was sent in, untouched" }
}
```

### `POST /api/hanoi/hint`

Body: the current `GameStateData`. Does not change the state.

```json
// Response 200 OK
{ "hint": {"diskSize":1,"fromPeg":"A","toPeg":"C"}, "message": "Hint ready.", "...": "..." }
```

If the puzzle is already solved: `"hint": null, "message": "The puzzle is already solved - no hint needed."`

### `POST /api/hanoi/undo`

Body: the current `GameStateData`.

- Success: `"actionSucceeded": true, "message": "Last move undone."`
- Empty history: `"actionSucceeded": false, "message": "There is no move to undo yet."`

### `POST /api/hanoi/restart`

Body: the current `GameStateData`. Returns a fresh board at the **same**
difficulty, with `moveHistory` cleared but `cumulativeValidMoves`
unchanged.

### `POST /api/hanoi/difficulty?newNumberOfDisks=5`

Body: the current `GameStateData`. Returns a fresh board at the **new**
difficulty (recalculated `minimumMoves`), with `cumulativeValidMoves`
unchanged.

### `GET /api/hanoi/solution?numberOfDisks=3`

No body - a pure lookup, used by the Step-by-Step Learning Mode.

```json
// Response 200 OK
{
  "numberOfDisks": 3,
  "minimumMoves": 7,
  "moves": [
    {"diskSize":1,"fromPeg":"A","toPeg":"C"},
    {"diskSize":2,"fromPeg":"A","toPeg":"B"},
    {"diskSize":1,"fromPeg":"C","toPeg":"B"},
    {"diskSize":3,"fromPeg":"A","toPeg":"C"},
    {"diskSize":1,"fromPeg":"B","toPeg":"A"},
    {"diskSize":2,"fromPeg":"B","toPeg":"C"},
    {"diskSize":1,"fromPeg":"A","toPeg":"C"}
  ]
}
```

### Error responses (HTTP 400 Bad Request)

Returned whenever the **request itself** is malformed - not for normal
in-game rejections (those are 200 + `actionSucceeded: false`, shown
above). This covers: an unsupported disk count, an unknown peg letter, a
negative move count, or a board state that fails `GameBoard`'s own
validation (duplicate disk, missing disk, disks in the wrong order).

```json
// Response 400 Bad Request
{ "message": "Difficulty must be 3, 4, or 5 disks, but got 2." }
```

This 200-vs-400 split is a deliberate, documented design choice: "empty
source peg" and "bigger disk on smaller disk" are *normal things that
can happen during correct play* (200, with a clear in-game message,
because they are not a client bug), while an unknown peg letter or a
corrupted board can only happen if the data sent to the server is wrong
(400, because the frontend should never legitimately produce this).

## Phase 5: Challenge Timer, Learning Mode & Final Summary

Everything in this section lives entirely in `script.js` (plus the small
amount of HTML/CSS needed to display it). **No Java file changed in this
phase** - the timer, Learning Mode, and statistics are all frontend
concerns built on top of the REST API Phase 3 already provides; the one
backend endpoint this phase newly *uses* (`GET /api/hanoi/solution`) was
already built and tested in Phase 3.

### The challenge "phases"

The page tracks one variable, `challengeState`, with exactly three
values:

- **`"not-started"`** - the page has just loaded. A preview of the chosen
  difficulty is shown (a real tower of disks on Peg A), but every
  gameplay action is blocked. This satisfies "display the initial puzzle
  but prevent active gameplay" without ever creating a real backend
  puzzle before the player is ready - the preview is pure local
  arithmetic (see `previewTowerArray()`), not a server call.
- **`"active"`** - set the moment `POST /api/hanoi/new` succeeds after
  Start Challenge is clicked. Gameplay, Hint, Undo, Restart, difficulty
  switching, and Learning Mode are all allowed.
- **`"expired"`** - set the instant the countdown reaches zero. Every
  gameplay action becomes permanently blocked for the rest of this
  challenge; only "Start a New Challenge" (inside the Final Performance
  Summary) can return the page to `"not-started"`.

Every action function (`attemptMove`, `requestHint`, `performUndo`,
`performRestart`, `switchDifficulty`) starts with
`if (!isChallengeActive()) return;` - so even if a disabled button were
somehow clicked (or the function called directly, which was tested - see
"Frontend testing performed in Phase 5" below), nothing happens. This is
the "do not rely only on visually disabling buttons" requirement: the
visual disabling (`setControlsEnabled()`) and the logical guard are two
separate, independent mechanisms.

### The countdown: a fixed deadline, not a decrementing counter

`startChallengeTimer()` does not set a "20:00" counter and subtract one
second at a time. Instead, it records a single timestamp:

```js
challengeDeadline = Date.now() + CHALLENGE_DURATION_MS; // 20 minutes, in milliseconds
```

Every tick (`tickChallengeTimer()`, running on a `setInterval` every
250ms) simply computes `challengeDeadline - Date.now()` and displays
*that*. This matters because browser tabs can throttle `setInterval` -
especially a backgrounded tab - so ticks can arrive late or get skipped
entirely. A counter that subtracts "1 second" per tick would silently
lose time whenever a tick is skipped. A fixed deadline cannot drift: no
matter how late or infrequent the ticks are, the very next one that does
run recomputes the correct remaining time directly from the real clock,
not from how many ticks happened to fire. This is also why the 5-minute
and 1-minute warnings check `remainingMs <= threshold` (a fact about the
current moment) rather than "did we just cross the threshold this tick"
(an assumption about ticks arriving in order) - both checks run on every
tick independently, so even a tick that jumps straight from 6 minutes
remaining to 30 seconds remaining (extreme throttling) still fires both
warnings rather than silently skipping one.

### Challenge-wide counting conventions (documented, since the brief does not specify every detail)

Two different "move counts" already existed from Phase 2/3 - this phase
adds challenge-wide *puzzle and hint* statistics on top of them. All four
numbers that matter are tracked as follows:

| Statistic | Where it lives | Resets on Restart/difficulty change? | Resets on New Challenge? |
|---|---|---|---|
| Current puzzle move count | `currentState.moveHistory.length` (backend) | Yes (new board) | Yes |
| **Total valid moves executed** (challenge-wide) | `currentState.cumulativeValidMoves` (backend, Phase 2/3) | **No** | Yes |
| **Hints used** (this puzzle) | `hintsUsedThisPuzzle` (frontend) | Yes | Yes |
| **Total hints utilized** (challenge-wide) | `challengeStats.totalHintsUsed` (frontend, new) | **No** | Yes |
| **Puzzles completed** (challenge-wide) | `challengeStats.puzzlesCompleted` (frontend, new) | **No** | Yes |
| **Difficulty levels cleared** (challenge-wide, unique) | `challengeStats.difficultyLevelsCleared`, a `Set` (frontend, new) | **No** | Yes |

Rules that apply to all of them:

- **Invalid moves never increment anything** - already guaranteed by the
  backend (Phase 2/3), and nothing in this phase adds a second counting
  path that could disagree with it.
- **Undo decreases the current puzzle count but never the challenge-wide
  total** - this was already true since Phase 2/3 (`GameEngine`'s class
  comment explains the backend side); Phase 5 does not touch move
  counting logic at all, only reads `cumulativeValidMoves` for display.
- **A hint only counts if the backend actually returned one** -
  `challengeStats.totalHintsUsed++` only runs inside the
  `if (response.hint)` branch, the same branch that already incremented
  the per-puzzle counter since Phase 4. Asking for a hint on an
  already-solved puzzle (which returns `hint: null`) was never counted,
  and still is not.
- **Learning Mode movements never count as player movements** - Learning
  Mode never calls `/move`, `/undo`, `/restart`, or `/difficulty`, and
  never touches `currentState` or `challengeStats` at all. It only calls
  `GET /solution` once (a read-only lookup) and then replays the result
  locally.
- **A completed puzzle is only credited once per *attempt*, not once per
  "moment it became solved"** - this is the one genuinely new rule this
  phase had to invent, because undoing the winning move and immediately
  redoing it makes the backend report `justCompleted: true` a SECOND
  time (which is correct and expected at the single-request level - see
  Phase 3's README notes on `justCompleted`). To avoid double-crediting
  that as two separate completed puzzles, a small boolean,
  `puzzleAttemptCredited`, is reset to `false` only when a genuinely NEW
  attempt begins (Start Challenge, Restart, or a difficulty change), and
  set to `true` the first time that attempt reports `justCompleted`.
  Later `justCompleted` signals within the SAME attempt still show the
  victory modal (expected, harmless feedback) but no longer increment
  `challengeStats`. This was verified directly: solving a puzzle, undoing
  the winning move, and redoing the exact same move left
  `puzzlesCompleted` at 1, not 2 (see the testing section below);
  restarting and solving again correctly DID increment it to 2, since
  that is a genuinely new attempt.
- **Difficulty levels cleared are counted uniquely** - this is simply
  what a JavaScript `Set` does: adding the number `3` to it twice still
  leaves one entry. Clearing Easy three times in the same challenge still
  shows "Easy (3 disks)" once in the Final Summary, not three times.

### Step-by-Step Learning Mode architecture

Learning Mode renders onto a **second, separate set of peg elements**
(`learning-peg-rod-A/B/C`, inside `#learning-mode-panel`) using a
**second, separate set of variables** (`learningMoves`, `learningSnapshots`,
`learningStep`) - there is no code path from any Learning Mode function
into `currentState`, so it is structurally impossible for it to
overwrite the player's real board, move history, or counters.

1. **Java still generates the solution.** `openLearningMode()` calls the
   existing `GET /api/hanoi/solution?numberOfDisks=N` endpoint (built and
   tested in Phase 3) and gets back the exact list of `Move` objects
   `HanoiSolver.solve()` produced recursively in Java.
2. **JavaScript only replays that list, it does not solve anything.**
   `buildLearningSnapshots()` walks the move list ONCE, popping a disk off
   its `fromPeg` array and pushing it onto its `toPeg` array, recording a
   snapshot of the board after each step. This is data transformation
   (turning "a list of moves" into "a list of board states"), not a
   second Tower of Hanoi algorithm - it never decides which disk should
   move where, it only replays a decision Java already made.
3. **Previous/Next/Reset** just change which snapshot index is displayed.
   **Autoplay** is a `setInterval` that calls the same "go to next step"
   function every 1.4 seconds, guarded by `autoplayIntervalId !== null` so
   a second click on Autoplay while it is already running does nothing
   (verified in testing - see below) rather than starting a second,
   overlapping interval. **Pause** just clears that interval - it is a
   completely different interval from the challenge countdown's, so
   pausing one can never affect the other.
4. **The pedagogical annotation for each step** is built from the real
   move data only. Whether a given move is "clearing disks out of the
   way" or "restacking them afterward" is determined by scanning the
   REAL move list for whether any larger disk has already moved by that
   point - a simple fact read directly out of Java's actual output, not
   an invented or guessed recursion trace.
5. **Autoplay/Learning Mode always stop** when: the solution finishes,
   Learning Mode is closed, the difficulty changes (the old snapshots
   would be for the wrong disk count), or the challenge expires - all
   four were exercised directly in testing.

### Development-only timer testing hook

There is no visible button, menu, or query-string flag anywhere in the
UI for manipulating the countdown - that is intentional, so a normal
player can never shorten or bypass a real 20-minute challenge. Instead, a
single plain JavaScript function is attached to `window`:

```js
window.__devSetRemainingSeconds(301)   // jump to just before the 5-minute warning
window.__devSetRemainingSeconds(61)    // jump to just before the 1-minute warning
window.__devSetRemainingSeconds(0)     // jump straight to timeout
```

It is only reachable by opening the browser's DevTools console and
typing it by name - there is nothing to click. It does nothing at all
unless a challenge is currently `"active"`. **How to demonstrate this in
the 8-10 minute video:** open DevTools (F12) before or during the
recording, keep the Console tab visible in a corner or a second window,
and call `__devSetRemainingSeconds(...)` live on camera to show the
5-minute warning, the 1-minute warning, and the timeout overlay without
needing to wait through an entire real 20-minute countdown. Production
players never see or need this.

## Running the tests

There are two **completely separate** test suites, matching the two
layers above:

**1. The dependency-free DSA tests** (unchanged since Phase 2 — no
Maven, no JUnit, just the JDK):

```bash
javac --release 21 -d out $(find src/main/java/com/towerofhanoi/dsa src/test/java/com/towerofhanoi/dsa -name "*.java")
java -cp out com.towerofhanoi.dsa.AllTests
```

Actual result at the end of Phase 3 (unchanged from Phase 2 — this
confirms Phase 3 did not alter any DSA behavior):

```
TOTAL: 139   PASSED: 139   FAILED: 0
```

**2. The Spring Boot API tests** (new in Phase 3 — uses JUnit 5 and
Spring's MockMvc, run through Maven):

```bash
./mvnw test
```

Actual result:

```
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0
```

(`./mvnw test` also recompiles everything first, so a compile failure
anywhere in the project would show up here too.)

## Why two different test styles

Phase 1/2 deliberately used zero dependencies for the DSA core — just the
JDK — so it stays runnable and inspectable by anyone, with nothing to
install. Testing a REST API realistically, though, means sending real
JSON requests through Spring's own request-handling machinery, which
JUnit 5 + Spring's `MockMvc` does far more simply than hand-rolling HTTP
parsing would. Keeping the two suites in separate packages (`dsa` vs.
`web`) and run with separate commands keeps each test style doing what
it is good at, without forcing the whole project into one dependency
model.

## Frontend testing performed in Phase 4 (actual, in a real browser)

The frontend was tested interactively against the real running backend
using Claude's Chrome browser automation (not simulated or assumed).
What was actually exercised, with screenshots taken at each step:

- Starting a new puzzle at each difficulty; disk colours/counts correct.
- A legal move via click-to-select (Peg A → Peg C), confirming the board,
  move counter, move history, and live Stack trace all update correctly.
- An illegal move (bigger disk onto a smaller one) — rejected with the
  exact message from `GameController`, board and counter unchanged.
- Hint: requested, the correct state-aware move was suggested, and the
  source/target pegs were visually highlighted (amber/green) for 4
  seconds, confirmed by a zoomed screenshot.
- Undo: reversed a move correctly; a second Undo with empty history
  showed "There is no move to undo yet." instead of erroring.
- Playing a full 3-disk game to completion: the victory modal appeared
  with the correct move count, the 2³−1 = 7 derivation, and "optimal
  solution" messaging.
- Switching difficulty from the victory modal ("Try Medium (4 disks)"):
  the board rebuilt correctly at 4 disks with the blue disk 4 shown, and
  `cumulativeValidMoves` correctly carried over unchanged.
- Restart Puzzle: board reset, move history cleared, challenge-wide
  total preserved.
- Backend unreachable: the Java process was killed mid-session and an
  action attempted; the frontend showed "Cannot reach the Java backend.
  Make sure the Spring Boot server is running on this address." with no
  board/state corruption, then recovered normally once the server was
  restarted.
- Keyboard-only interaction: focused Peg A and Peg C with real
  programmatic focus plus real `Enter`/`Space` key presses (not mouse
  clicks) and completed a full move this way, confirming the
  `role="button"` / `tabindex="0"` / keydown handling works end to end.
- A rapid double-click on the same peg: correctly toggled select/deselect
  with no corruption (selecting the same peg twice never calls the API at
  all, so there was nothing to race in this specific case).

**A real bug was found and fixed during this testing**, not just assumed
away: switching difficulty via the victory modal's "Try Medium/Hard"
button left the *previous* difficulty's button still visually
highlighted, because `updateDifficultyButtonStates()` was being called
**before** the `/difficulty` response came back, so it read the
still-stale `currentState.numberOfDisks`. Fixed by moving that call
inside `applyResponse()`, the one place every API response actually
flows through, so the highlight is always computed from the freshest
state. Re-tested afterward and confirmed correct.

**Known testing limitation:** the available test environment's screen is
fixed at 1280×720, and the browser automation's window-resize calls were
confirmed (via `window.innerWidth`) to not actually change the rendered
viewport size in this environment — so a true narrow mobile-width (e.g.
390px) screenshot could not be captured this phase. The responsive CSS
rules themselves were still exercised for real: two-column
(board+metrics) vs. single-column layout was observed switching
correctly at the 638px vs. 1280px widths encountered naturally during
testing, which is genuine evidence the `@media (max-width: 900px)`
breakpoint works, but a dedicated phone-width visual check with
screenshots is a gap to close in a later phase (e.g. using a real device
or a different testing setup), not something to claim as done.

## Frontend testing performed in Phase 5 (actual, in a real browser)

All of the following was executed against the real running backend using
Claude's Chrome browser automation, with the `__devSetRemainingSeconds()`
hook used to reach the warning/timeout states without waiting through a
real 20-minute countdown. No test below is asserted without having been
actually run; console output was checked after the full session and
showed **zero JavaScript errors or exceptions**.

- **Start Challenge**: clicking it called `POST /new`, started the
  countdown (confirmed ticking: 20:00 → 19:57 → 19:46 across real clicks),
  disabled the button, and hid the pre-start banner.
- **Gameplay blocked before starting**: clicking a peg before Start
  Challenge produced no selection and no state change; confirmed both
  visually and via `pegs-container`'s class list (`pegs-locked` present).
- **Continuous timer during gameplay**: a real move was made while the
  challenge was active; the timer kept counting down throughout (no pause
  observed).
- **5-minute warning**: jumped to 298 seconds remaining; the timer turned
  amber and "5 minutes remaining!" appeared in the dedicated status text,
  confirmed with a zoomed screenshot.
- **1-minute warning**: jumped to 58 seconds remaining; the timer turned
  red and "1 minute remaining - hurry!" appeared, confirmed with a zoomed
  screenshot.
- **Timeout overlay and summary**: jumped to 0 seconds; the Time's Up
  modal appeared immediately with accurate statistics matching what had
  actually been done (1 valid move executed, 0 puzzles completed at that
  point).
- **Programmatic guard, not just visual disabling**: with the challenge
  expired, `attemptMove()`, `requestHint()`, and `performUndo()` were
  called *directly* (bypassing the disabled buttons entirely) and
  confirmed to make zero change to `currentState`.
- **Timeout during autoplay**: Learning Mode's Autoplay was started, then
  the challenge was force-expired mid-playback; `autoplayIntervalId`
  became `null` immediately and stayed `null` (re-checked 3 seconds
  later), confirming autoplay does not resume or continue ticking after
  expiry.
- **Timeout while the victory modal is open**: a puzzle was solved
  (victory modal visible, showing "Challenge time remaining: 20:00" and
  the correct 7-move/optimal comparison), then the challenge was
  force-expired; the victory modal was replaced by the Time's Up modal,
  confirmed by screenshot.
- **"Start a New Challenge"**: confirmed it returns the timer to 20:00,
  restores the pre-start banner and preview board, and re-enables Start
  Challenge.
- **Previous/Next controls**: Next correctly advanced from the starting
  position to "Step 1 of 7: Move Disk 1 from Peg A to Peg C" - matching
  the brief's required first step exactly, with the correct
  `pop()`/`push()` trace and phase explanation shown.
- **Autoplay sequence for 3 disks**: run to completion; final state was
  confirmed to be all 3 disks on Peg C in the correct order (3, 2, 1
  bottom to top) after exactly 7 steps, with Step 7 correctly reported as
  "Move Disk 1 from Peg A to Peg C" - the brief's required final step.
  Autoplay stopped itself automatically (no further ticking observed).
- **4-disk and 5-disk solutions**: confirmed via the live API that
  `GET /solution?numberOfDisks=4` and `=5` report `minimumMoves` 15 and
  31 respectively; Learning Mode was opened for 5 disks in the browser
  and confirmed to produce exactly 31 steps, ending with all 5 disks
  correctly stacked on Peg C.
- **Repeated Autoplay clicks**: calling `startAutoplay()` three times in a
  row left `autoplayIntervalId` unchanged across all three calls,
  confirming a second or third click never creates an additional,
  overlapping interval.
- **Accurate cumulative statistics**: after one full solve, `summary-
  total-moves` correctly read 7 and `summary-puzzles-completed` read 1 in
  the Time's Up modal.
- **Duplicate victory prevention**: solved a puzzle (`puzzlesCompleted`
  became 1), then undid the winning move and redid the exact same move;
  `puzzlesCompleted` stayed at 1. Restarting afterward and solving again
  correctly incremented it to 2 (a genuinely new attempt), while
  `difficultyLevelsCleared` correctly stayed a one-entry set (`{3}`),
  proving both the dedup logic and the "unique levels cleared" rule work
  as designed.
- **Returning to gameplay without losing progress**: confirmed the real
  board, move history, and counters were completely unaffected by
  opening, autoplaying, and closing Learning Mode in between real moves.

**Not tested this phase, honestly reported:**

- **Genuine mobile viewport dimensions** - the same environment
  limitation as Phase 4 applies (see above): this environment's screen is
  fixed at 1280×720 and window-resize calls do not change the actual
  rendered viewport, so a true narrow-phone screenshot still could not be
  captured. The CSS written for it is unchanged from Phase 4's
  already-partially-verified breakpoints.
- **Actual browser tab backgrounding/throttling** - this was not
  triggered through real OS-level tab switching in this session. The
  deadline-based design (`challengeDeadline` compared against
  `Date.now()` on every tick, rather than a decrementing counter) is an
  architectural guarantee against drift regardless of throttling, not
  merely an assumption - but it was not additionally observed under real
  throttling conditions this phase.

## A note on this project's Spring Boot / Jackson versions

This project uses **Spring Boot 4.2.0** (the current version at the time
this phase was built) and, with it, **Jackson 3** for JSON. If you search
for Spring Boot tutorials online, most still show Spring Boot 2.x/3.x,
which used slightly different names in a couple of places relevant to
this project:

| Older tutorials (Spring Boot 2.x/3.x) | This project (Spring Boot 4.x) |
|---|---|
| `spring-boot-starter-web` | `spring-boot-starter-webmvc` |
| `spring-boot-starter-test` | `spring-boot-starter-webmvc-test` |
| `com.fasterxml.jackson.databind.ObjectMapper` | `tools.jackson.databind.ObjectMapper` (Jackson 3 renamed its base package) |
| `org.springframework.boot.test.web.client.TestRestTemplate` auto-available with `@SpringBootTest` | Needs `@AutoConfigureTestRestTemplate` explicitly (and, as of this exact release, that annotation has a framework bug — see below) |

**One real limitation found during this phase:** Spring Boot 4.2.0's new
`TestRestTemplate` auto-configuration (`TestRestTemplateTestAutoConfiguration`)
throws `@ConditionalOnMissingBean did not specify a bean... and the
attempt to deduce the bean's type failed` when used exactly as the
current documentation describes. This was verified directly (not just
assumed) by running it and reading the stack trace. Rather than fight a
brand-new framework bug, the API tests use Spring's `MockMvc` instead,
which is older, more fundamental, and not affected — this is a better
fit for this project anyway, since it does not depend on real networking
at all. If a future Spring Boot patch fixes this, `TestRestTemplate`
could be swapped back in, but there is no need to.

## Phase 6: Quality Assurance, Code Simplicity Audit & Rubric Verification

Phase 6 made **no feature changes**. It is a review phase: auditing the
five core Java classes for simplicity, re-testing everything already
built, hardening one real gap in the dev-only timer hook, and producing
report-ready evidence. See `docs/` for the detailed output of this phase.

### Java code simplicity audit — result: no changes needed

Each of `DiskStack`, `Move`, `GameBoard`, `HanoiSolver`, and `GameEngine`
was individually re-read against the brief's simplicity criteria
(beginner-friendly syntax, descriptive names, straightforward control
flow, no unnecessary abstraction, appropriate arrays/`ArrayList` usage,
meaningful comments, correctness, and efficiency). **All five already met
the bar — nothing was rewritten.** The full class-by-class explanation,
with real code excerpts and a complexity table that is honest about which
operations are and are not O(1), now lives in
`docs/JAVA_CODE_WALKTHROUGH.md`.

### One real bug found and fixed: the dev timer hook's isolation

Phase 5 built `window.__devSetRemainingSeconds()` as a console-only
function with no visible UI control. Phase 6's review correctly
identified that "console-only" is **not** sufficient isolation by itself
— anyone could still open DevTools on the real deployed site and call it.
The fix: the function is now only ever **defined** when
`window.location.hostname` is `"localhost"` or `"127.0.0.1"`:

```js
function isDevelopmentHost() {
    var hostname = window.location.hostname;
    return hostname === "localhost" || hostname === "127.0.0.1";
}

if (isDevelopmentHost()) {
    window.__devSetRemainingSeconds = function (seconds) { /* ... */ };
}
```

Once this project is deployed to a real domain (Phase 7), the `if` block
never runs, so `window.__devSetRemainingSeconds` does not exist on that
domain at all - there is nothing for a curious player to find, not even
by inspecting `window` in DevTools. This was verified directly: the hook
is present and working when `location.hostname === "localhost"` (every
test in this project runs locally), and the guard condition was read and
confirmed to exclude any other hostname.

### Testing performed this phase

All of Phases 4 and 5's automated and manual tests were re-run, plus a
substantial amount of new verification specifically targeting gaps the
brief called out: exact complexity claims checked against the real code,
statistics-counting edge cases (restart, undo, duplicate-victory
prevention, zero inflation from Learning Mode), an overlapping-request
test run as genuinely concurrent (not just sequential) calls, and a
real (if ultimately inconclusive) attempt at background-tab testing. The
full matrix — including the brief's own TC-01 through TC-05, reproduced
with their original identifiers — is in `docs/TEST_RESULTS.md`.

**Headline results:**

```
Dependency-free DSA suite:  139 / 139 passed
Spring Boot API suite:       17 /  17 passed
```

Both re-confirmed in this phase with no regressions from any prior phase.

**One test-process note, reported honestly:** during this phase's manual
browser re-verification, one check used an incorrect expected value (a
mistake in the test script itself, not in the application) and initially
reported a false failure. It was immediately re-run in isolation with a
corrected expectation and passed. This is recorded in
`docs/TEST_RESULTS.md` deliberately, rather than quietly fixed and
forgotten, since catching and correcting a testing mistake is itself part
of honest verification.

### Investigated again this phase, confirmed still not achievable here

Per this phase's explicit instruction to investigate harder before
accepting a limitation:

- **Genuine mobile/tablet/large-display viewports.** Re-attempted with
  several *in-bounds* target sizes this time (390×660, 768×660,
  1024×700 — all comfortably within the environment's 1280×720 screen).
  `resize_window` reported success in every case, but `window.innerWidth`
  /`innerHeight` never changed from 638×598, confirmed by direct
  JavaScript query after each attempt. No alternative device-emulation
  tool was found. This is now a more thoroughly confirmed limitation than
  in Phase 4/5, not merely a repeated assumption.
- **Real background-tab throttling.** A genuine second tab was created to
  take focus away from the game tab, and real wall-clock time (measured
  via an independent, actually-timed background process, not a simulated
  delay) was allowed to pass. However, `document.visibilityState` on the
  game tab read `"visible"` throughout the attempt — the browser
  automation layer runs JavaScript against a tab without routing through
  real OS-level focus/visibility changes, so genuine throttling could not
  be triggered. The deadline-based timer design remains a sound
  *architectural* safeguard against drift (verified by code reading and
  reasoning), but this phase could not additionally observe it under real
  throttling, and this README does not claim it is "immune" to every
  possible clock or browser behaviour — only resilient to `setInterval`
  throttling/tick-skipping by design.

Both are documented in detail, including exactly what was tried, in
`docs/TEST_RESULTS.md`'s "Known limitations" section.

### The `docs/` evidence folder

Four new files, written to support (not replace) the formal technical
report:

- **`docs/TEST_RESULTS.md`** — the full requirement-by-requirement
  traceability matrix (official requirement → grading criterion →
  implementation → verification procedure → actual result → Pass/Fail/Not
  Verified), including the brief's own TC-01…TC-05 under their original
  identifiers.
- **`docs/JAVA_CODE_WALKTHROUGH.md`** — all five DSA classes explained
  with real code excerpts, beginner-friendly reasoning, and a complexity
  table that distinguishes O(n) recursive call-stack space from O(2ⁿ)
  solution-list storage, and flags which `GameEngine` methods are *not*
  O(1).
- **`docs/SYSTEM_ARCHITECTURE.md`** — the actual frontend-backend
  architecture and model-view synchronization, with Mermaid sequence,
  flowchart, and package diagrams.
- **`docs/REPORT_EVIDENCE.md`** — an index of what was actually saved
  versus what was confirmed working live but not saved as a file (so nothing
  is misrepresented as a screenshot that doesn't exist), plus the verified
  three-disk recursive call tree traced directly from the real method.

### Deployment readiness assessment

- Both automated test suites pass cleanly from a fresh checkout
  (`javac`/`java` for the DSA suite, `./mvnw test` for the API suite).
- `./mvnw spring-boot:run` starts the complete application with nothing
  else to configure.
- No stray development files, unused code, or leftover scratch artifacts
  were found in the production asset folders during this phase's cleanup
  pass (the project root and `static/` were both checked directly).
- The one genuine dev-only mechanism (the timer test hook) is now
  isolated by hostname, not just by being hard to find.
- **Not yet attempted:** an actual Vercel deployment (explicitly out of
  scope for this phase) and a genuine mobile-viewport visual check (an
  honestly-reported gap, not a blocker to continuing).

## Post-Phase-6 UI/UX refinements (theme toggle, responsive header, full-challenge completion)

Between Phase 6 and Phase 7A, three further refinements were made to
`static/` only - no Java file changed, no game rule changed, no timer
policy changed. All three are **our own implementation choices**, not
official assignment requirements, and are flagged as such here and in
`REQUIREMENTS.md`.

### Light / dark theme toggle

A pill-shaped sun/moon switch in the header (`#theme-toggle-btn`) toggles
a `data-theme="light"` / `data-theme="dark"` attribute on `<html>`; every
colour in `style.css` is a CSS custom property redefined under
`:root[data-theme="light"]` versus the dark defaults, so no component's
markup or logic changes between themes - only the palette does. The
choice is remembered in `localStorage` (key `hanoi-theme`) and restored on
the next page load, defaulting to dark (the original look) for a
first-time visitor. This is purely cosmetic: `toggleTheme()` never reads
or writes `challengeState`, `currentState`, or any timer variable.

### Three-tier responsive header

The header (logo/title on one side, theme toggle/timer/Start button on
the other) now adapts at two breakpoints instead of collapsing straight
from desktop to a left-aligned mobile stack:

- **Above 900px (desktop):** unchanged - one row, branding left, controls
  right.
- **641px-900px (tablet / narrow desktop / split-screen):** two centered
  rows - the branding lockup centered on its own row, the theme
  toggle/timer/Start button centered as a group below it.
- **640px and narrower (mobile):** branding stacks logo-above-text and
  centers fully; the theme toggle moves to a small fixed top-right corner
  control, freeing the timer card and Start button to form their own
  clean, centered, stacked column (each capped at a comfortable
  tap-friendly width) instead of cramming three controls into one row.

This was verified visually (see `docs/TEST_RESULTS.md`'s updated entry)
using an `<iframe>` sized to the exact target width as a substitute for
genuine window resizing, which this environment's browser automation
still cannot perform reliably - the iframe technique gives a REAL
rendered result at that width (an iframe has its own CSS viewport), just
not a real physical device test.

### Full-challenge completion (early finish)

A small UX addition on top of the official timer requirements:
`REQUIRED_DIFFICULTY_LEVELS = [3, 4, 5]` - if a player clears all three
difficulty levels at least once within a single challenge, with time
still remaining, the countdown freezes early and a dedicated **"Challenge
Completed"** modal appears (puzzles completed, unique levels cleared,
total moves, total hints, and time remaining when finished), instead of
letting the clock run out pointlessly with nothing left to attempt.

**This does not change the official timer policy in any way the brief
cares about:** the countdown still never pauses or resets for any single
puzzle, Hint, Undo, Restart, or difficulty switch - it is only ever
stopped early in this one specific "nothing left to do" circumstance, and
only after genuinely satisfying every required difficulty. `isChallengeOver()`
now means "expired OR completed" everywhere gameplay/Learning Mode needs
to be locked, so both end states are blocked identically; they only
differ in which modal explains why, and the "Challenge Completed" modal's
"Start a New Challenge" button resets everything exactly the same way the
timeout modal's does.

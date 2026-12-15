# Requirements Checklist — Tower of Hanoi: The 20-Minute Challenge!

This checklist is built directly from the professor's assignment brief and
grading rubric (`Assignment_ Tower of Hanoi - The 20-Minute Challenge! (With
Detailed Grading Rubric).docx`), which is the single source of truth for
this project. Every row is tagged so it is always clear whether an item is
an **official requirement** from the professor, or **our own implementation
choice** made while satisfying that requirement.

Status legend: ✅ done · 🔜 planned for a later phase · — not started

---

## 1. Mandatory requirements vs. recommendations

The brief does not label anything "optional" — every bullet under Section 2
("Game Application Requirements") is mandatory for Deliverable 1. The
**grading bands** (Excellent / Proficient / Developing / Needs Improvement)
are what distinguish "did it at all" from "did it to the standard this
project is targeting." We are targeting **Excellent (80–100%)** on every
criterion, so the checklist below quotes the *Excellent*-band wording, not
just the bare minimum needed to avoid the lowest band.

---

## 2. Checklist mapped to the 10 rubric criteria

### Criterion 1 — Core Game Mechanics & Stack Validation (15 marks)
**Excellent band:** *"Stack data structures perfectly implemented (push,
pop, peek). Strict LIFO enforcement; illegal moves fully blocked with clear
feedback; zero move-count errors."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 1.1 | Custom array-based Stack ADT with push/pop/peek/isEmpty/size | OFFICIAL | ✅ `DiskStack` (Phase 1) |
| 1.2 | Each peg is a separate Stack | OFFICIAL | ✅ `GameBoard` owns 3 `DiskStack`s (Phase 1) |
| 1.3 | Only the top disk of a peg can move (LIFO) | OFFICIAL | ✅ enforced via `peek()`/`pop()` only (Phase 1) |
| 1.4 | Bigger disk can never sit on a smaller disk | OFFICIAL | ✅ `GameBoard.isMoveLegal()` (Phase 1) |
| 1.5 | Illegal move blocked *before* state changes | OFFICIAL | ✅ validated before any push/pop (Phase 1) |
| 1.6 | Clear error message explaining the rejection | OFFICIAL | ✅ end-to-end since Phase 4: `GameController`'s message ("Peg B has no disks to move.", "A bigger disk cannot be placed on top of a smaller disk.") is now rendered in a visible, colour-coded feedback banner, confirmed by real browser testing |
| 1.7 | Invalid move never increments the move counter | OFFICIAL | ✅ verified by test (Phase 1, 2 & 3 — including over real HTTP requests) |
| 1.8 | Board state reconstructable from arbitrary disk arrays, rejecting malformed input (duplicate/missing/out-of-range disks, mis-ordered pegs) | OFFICIAL (architecture doc) | ✅ `GameBoard(int, int[], int[], int[])` (Phase 1); now exercised end-to-end through the REST API in Phase 3 (malformed JSON → HTTP 400) |

### Architecture requirements (from the brief's Section on architecture, tied to Criteria 1 & 9)

These are explicit, official requirements from the brief, separate from
the 10 numbered rubric criteria but graded through them (mainly
Criterion 1's "zero move-count errors" and Criterion 9's architecture
diagram/testing table).

| # | Requirement | Source | Status |
|---|---|---|---|
| A.1 | Keep game state in the browser between requests, pass it to Java when required | OFFICIAL | ✅ `GameStateData` JSON travels in both directions on every request (Phase 3); ✅ now actually exercised end-to-end by `script.js`'s single `currentState` variable (Phase 4) |
| A.2 | Reconstruct and validate the Stack state in Java | OFFICIAL | ✅ `GameStateData.toEngine()` → `GameEngine`'s reconstruction constructor → `GameBoard`'s existing validation (Phase 3, reusing Phase 1 code unchanged) |
| A.3 | Do not rely on persistent server memory (Vercel Functions are stateless) | OFFICIAL | ✅ `GameController` holds no fields at all; a brand-new `GameEngine` is built per request (Phase 3) |
| A.4 | Preserve move history, counters, and challenge statistics across requests | OFFICIAL | ✅ carried in `GameStateData.moveHistory` / `cumulativeValidMoves`, echoed back every response (Phase 3) |
| A.5 | Validate incoming board and history data before trusting it | OFFICIAL | ✅ malformed state → `IllegalArgumentException` → HTTP 400 (Phase 3) |
| A.6 | Malformed requests must not corrupt game state | OFFICIAL | ✅ reconstruction fails fast, before any action runs — nothing is ever partially applied (Phase 3) |
| A.7 | Keep the continuous timer independent of backend requests | OFFICIAL | 🔜 Phase 5 (no timer exists yet — explicitly out of scope until then) |

### Criterion 2 — 20-Minute Continuous Timer & Final Summary (10 marks)
**Excellent band:** *"Uninterrupted 20-minute countdown system. Accurate
alert triggers at 5m/1m; robust expiration blocking; comprehensive
performance summary modal."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 2.1 | Countdown starts at 20:00 only when Start Challenge is clicked | OFFICIAL | ✅ `startChallengeTimer()`, tested in a real browser (Phase 5) |
| 2.2 | Timer uses a fixed deadline (`Date.now()`-based), not only a decrementing counter | OFFICIAL (architecture doc) | ✅ `challengeDeadline` computed once, every tick recomputes `remaining = deadline - Date.now()` (Phase 5) |
| 2.3 | Timer never pauses for Hint/Undo/Restart/difficulty/learning mode/autoplay/victory modal/API requests | OFFICIAL | ✅ the countdown interval is entirely independent of every other interval/action in the page; confirmed running uninterrupted through gameplay and through a full Learning Mode Autoplay session (Phase 5) |
| 2.4 | 5-minute and 1-minute visual warnings, not colour-only | OFFICIAL | ✅ amber/red timer state plus a separate persistent text element (`timer-status-text`); both verified firing correctly via the dev-only test hook (Phase 5) |
| 2.5 | Timeout stops all gameplay, learning mode, and shows Time's Up + summary | OFFICIAL | ✅ `handleChallengeTimeout()`; verified gameplay functions return false even when called directly, bypassing disabled buttons (Phase 5) |
| 2.6 | Timeout takes precedence over an open victory modal | OFFICIAL | ✅ verified directly: solved a puzzle, then force-expired the challenge while the victory modal was visible; it was replaced by the Time's Up modal (Phase 5) |
| 2.7 | Restarting a puzzle does not reset the global timer | OFFICIAL | ✅ `performRestart()` never touches `challengeDeadline`/`timerIntervalId` at all (Phase 5) |
| 2.8 | Repeated Start Challenge clicks handled safely | OFFICIAL | ✅ guarded by `challengeState !== "not-started"`, both visually (button disabled) and programmatically (Phase 5) |

### Architecture requirement — development-only timer testing mechanism
A function, `window.__devSetRemainingSeconds()`, with no visible UI
control anywhere - see README.md, "Development-only timer testing hook,"
for the full design and how to use it live during the video presentation.
✅ (Phase 5); **hardened in Phase 6**: console-only was correctly flagged
as insufficient isolation on its own, so the function is now only ever
*defined* when `window.location.hostname` is `localhost`/`127.0.0.1` -
on any other host (a future real deployment) it does not exist on
`window` at all. ✅ (Phase 6)

### Criterion 3 — Interactive Controls & Difficulty Modes (10 marks)
**Excellent band:** *"Flawless handling of 3, 4, and 5 disk modes. Undo,
Hint, and Restart controls function reliably without state corruption."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 3.1 | Support 3, 4, 5 disks | OFFICIAL | ✅ `GameEngine` validates and supports exactly these (Phase 2); ✅ Easy/Medium/Hard buttons wired to it and tested in a real browser (Phase 4) |
| 3.2 | Hint suggests the optimal next move | OFFICIAL | ✅ `HanoiSolver.findOptimalHint()` (Phase 2); ✅ visually highlights source (amber) and target (green) pegs without auto-executing the move (Phase 4) |
| 3.3 | Undo reverts the last valid move | OFFICIAL | ✅ `GameEngine.undoLastMove()` (Phase 2); ✅ wired to the UI and tested, including repeated/empty-history Undo (Phase 4) |
| 3.4 | Restart Puzzle | OFFICIAL | ✅ `GameEngine.restartPuzzle()` (Phase 2); ✅ wired to the UI, confirmed to clear history while preserving the challenge-wide total (Phase 4) |
| 3.5 | No state corruption across repeated Undo/Hint/Restart/difficulty changes | OFFICIAL | ✅ `GameEngineTest` (Phase 2); ✅ a real UI bug was found here in Phase 4 (difficulty button highlight going stale) and fixed - see README.md |
| 3.6 | Click-to-select interaction, animations | OFFICIAL (brief allows click-to-select OR drag-and-drop; we chose click-to-select as the simpler, equally valid option) | ✅ implemented and tested in Phase 4, including keyboard-only activation |

### Criterion 4 — Step-by-Step Learning Mode & Responsive UI (15 marks)
**Excellent band:** *"...intuitive layout, and screen responsiveness... Fully
responsive layout across standard screen sizes."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 4.1 | Step-by-Step Learning Mode (Previous/Next/Autoplay/Pause) | OFFICIAL | ✅ fully implemented on a separate demonstration board, using the real Java-generated solution (`GET /solution`); Previous/Next/Autoplay/Pause/Reset Walkthrough all tested in a real browser for 3 and 5 disks (Phase 5) |
| 4.1a | Exact required 7/15/31-step sequences | OFFICIAL | ✅ verified: Step 1 = "Disk 1: Peg A to Peg C", Step 7 (final) = "Disk 1: Peg A to Peg C" matching the brief's listed sequence exactly; 4-disk/5-disk move counts (15/31) confirmed via the live API (Phase 5) |
| 4.1b | Prevent multiple simultaneous autoplay intervals | OFFICIAL (architecture/robustness requirement) | ✅ verified: calling the start-autoplay function three times in a row left the interval ID unchanged (Phase 5) |
| 4.1c | Pausing Learning Mode never pauses the global timer | OFFICIAL | ✅ verified: the countdown kept advancing throughout a full Autoplay session (Phase 5) |
| 4.2 | Pedagogical annotations (Stack ADT, LIFO, push/pop/peek/isEmpty, base case, recursive decomposition, recurrence, 2ⁿ−1, time/space complexity distinguishing call-stack O(n) from full-solution storage O(2ⁿ)) | OFFICIAL | ✅ "Understanding the Data Structures" panel now covers every named item explicitly (Phase 5), plus a live Stack-operation trace shown after every real move AND after every Learning Mode step, generated directly from real move data (Phase 4 + 5) |
| 4.3 | Responsive layout (mobile/tablet/desktop/projector) | OFFICIAL | ✅ CSS Grid with breakpoints at 900px/640px for the main layout; the header now has its own dedicated three-tier responsive treatment (desktop one-row / tablet two-row centered / mobile stacked-and-centered with a corner theme toggle) added post-Phase-6 - see README.md, "Three-tier responsive header." Verified using an `<iframe>` sized to each target width (a genuine rendering, since an iframe gets its own CSS viewport) in both light and dark mode, at 820px and 390px; ⚠️ a real physical mobile device was still not used, so this remains the same honestly-reported gap as before, narrowed but not fully closed |
| 4.4 | Accessible buttons, keyboard focus, colour contrast, reduced motion | OFFICIAL (architecture/accessibility requirements) | ✅ `:focus-visible` outlines, `role="button"`/`tabindex`/keydown handling on pegs (tested with real keyboard input, not just mouse), disk numbers always shown (not colour-only), `prefers-reduced-motion` support |

### Criterion 5 — Live Feature & Edge-Case Demonstration (10 marks)
This is the video presentation itself — not a coding deliverable. N/A until
recording (after Phase 7).

### Criterion 6 — Technical Explanation of Stacks & Recursion (10 marks)
Presentation skill, not code — but every Java class is commented specifically
so this explanation is easy to give confidently. See "Student-friendly code
walkthrough" sections at the end of each phase summary.

### Criterion 7 — Presentation Delivery, Clarity & Time Management (5 marks)
N/A until recording (after Phase 7).

### Criterion 8 — Stack Implementation & Recursive Complexity Analysis (12 marks)
**Excellent band:** *"Flawless report section with precise structural code
snippets, fully annotated call-stack tree (n=3), and complete induction proof."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 8.1 | Annotated Stack primitives (push/pop/peek/isEmpty) | OFFICIAL | ✅ fully commented in `DiskStack` (Phase 1); walkthrough with excerpts in `docs/JAVA_CODE_WALKTHROUGH.md` (Phase 6) |
| 8.2 | O(1) complexity discussion for stack operations | OFFICIAL | ✅ true by construction (array index access), and now explicitly contrasted against the operations that are **not** O(1) (`getMoveHistory()`, `getHint()`, etc.) in `docs/JAVA_CODE_WALKTHROUGH.md`'s complexity table (Phase 6) |
| 8.3 | Call-stack trace tree for n = 3 | OFFICIAL | ✅ `docs/REPORT_EVIDENCE.md` contains the full tree, traced directly from `generateMoves()`'s real parameter order and independently cross-checked against the live `GET /solution` output (Phase 6) |
| 8.4 | Recurrence relation T(n) = 2T(n-1) + 1, T(1) = 1 | OFFICIAL | ✅ documented in `HanoiSolver` Javadoc (Phase 1); re-explained with the call tree in `docs/JAVA_CODE_WALKTHROUGH.md` (Phase 6) |
| 8.5 | Induction proof of Sₙ = 2ⁿ − 1 | OFFICIAL | 🔜 Still a technical-report writing task (Phase 6 provided the verified recurrence and call tree as source material; the formal induction write-up itself belongs in the report, not this codebase) |

### Criterion 9 — System Architecture & Testing Documentation (8 marks)
**Excellent band:** *"...an exhaustive, faultless testing table covering edge
conditions."*

| # | Requirement | Source | Status |
|---|---|---|---|
| 9.1 | System architecture diagram | OFFICIAL | ✅ `docs/SYSTEM_ARCHITECTURE.md` (Phase 6): Mermaid sequence diagram (a single move, end to end), flowchart (Learning Mode's data flow), and package diagram (dependency direction between `dsa`/`web`/`static`) |
| 9.2 | Testing table covering edge conditions (brief's TC-01…TC-05 are the stated minimum) | OFFICIAL | ✅ `docs/TEST_RESULTS.md` (Phase 6) is now the authoritative version: the brief's TC-01…TC-05 reproduced under their original identifiers, plus 156 automated checks and a large matrix of manual-testing parts (A-I) covering every area the brief lists, each with an actually-observed result and an honest Pass/Not Verified status |

### Criterion 10 — Report Structure, Formatting & Academic Writing (5 marks)
Entirely a technical-report writing concern (Phase 6/7). `docs/` now holds
the source material (code excerpts, verified call tree, architecture
diagrams, test results) the report will draw from, but the formal
document itself has not been written.

---

## 3. Our implementation choices (not professor requirements)

These are *our* engineering decisions made in service of the official
requirements above — useful to call out explicitly in the report so it's
clear what was specified versus what was designed:

- **Maven-style `src/main/java` / `src/test/java` folder layout**, even
  before any build tool is introduced — chosen now so adopting Spring Boot
  in Phase 3 is a drop-in, not a restructure.
- **Hand-rolled `TestHarness`** instead of JUnit — Phase 1/2 intentionally
  has zero external dependencies; nothing but the JDK is needed to compile
  and run every test. JUnit can be introduced in Phase 3 once Maven is set
  up for Spring Boot, if wanted.
- **`Move` as its own tiny class** — not required by the brief, but it
  cleanly carries the data needed by both the solver's output and the move
  history log, without duplicating fields across classes.
- **`GameBoard(int, int[], int[], int[])` reconstruction constructor** —
  anticipates the Phase 3 stateless-backend requirement (the brief says the
  browser keeps state and the Java backend must reconstruct and validate
  it), but it is pure, testable Stack-validation logic, so it was built now
  while the Stack ADT was already the focus.
- **BFS used only in test code** (`HintAlgorithmTest`) as an independent
  "answer key" to verify the recursive hint algorithm — never used in
  production code. This was explicitly agreed as acceptable ("advanced
  testing techniques are fine if kept separate from the core game
  implementation").
- **`GameEngine`** as a second production class layered on top of
  `GameBoard` — introduced because Phase 2 adds session-level concerns
  (undo history, difficulty switching, cumulative statistics) that are a
  genuinely different responsibility from `GameBoard`'s pure stack-rules
  job, and mixing them would have made `GameBoard` harder to explain.
- **Counting convention** (current puzzle moves vs. cumulative challenge
  moves) — the brief does not specify this level of detail, so we defined
  and documented it ourselves in `GameEngine`'s class comment (see the
  Phase 2 summary for the full rationale).
- **Spring Boot 4.2.0 / Java 21 via Maven Wrapper** — the brief says "Java
  21" and "minimal Spring Boot"; it does not pin an exact Boot version.
  We used the current version Spring Initializr generates, and included
  the Maven Wrapper (`mvnw`/`mvnw.cmd`) so the project builds identically
  on any machine without requiring Maven to be installed separately.
- **`GameStateData` as the one JSON ↔ DSA bridge class** — not required
  by the brief by name, but it is the single place that converts between
  `GameEngine` and plain JSON, so `GameEngine` itself never needs to know
  Spring Boot or JSON exist. This keeps the dependency direction one-way
  (`web` depends on `dsa`, never the reverse).
- **Mixing query parameters and a JSON body in the same request** (e.g.
  `POST /api/hanoi/move?fromPeg=A&toPeg=C` with the game state as the
  body) — simpler than wrapping every single value inside a request
  object, and it meant zero extra "request DTO" classes were needed.
- **HTTP 200 + `actionSucceeded:false` for normal gameplay rejections,
  HTTP 400 for malformed requests** — the brief lists both categories of
  error together, but we judged them to be different kinds of problem
  (a player can legitimately click an empty peg during normal play; a
  request with an unknown peg letter or a corrupted board can only come
  from a bug or tampering) and split them accordingly. Documented in
  README.md under "REST API reference".
- **`justCompleted` computed per-request by comparing solved-before vs.
  solved-after, instead of reusing `GameEngine.hasJustWonPuzzle()`'s
  one-shot flag** — the flag-based approach only makes sense for a
  single, long-lived `GameEngine` instance; since Phase 3 rebuilds a new
  one on every request, the before/after comparison is the version of
  "report victory exactly once" that is actually correct for a stateless
  REST API. (`hasJustWonPuzzle()` itself was left in `GameEngine`
  unchanged, since it remains correct for any future non-stateless use.)
- **Spring's `MockMvc` instead of `TestRestTemplate` for the API tests** —
  not a style preference; `TestRestTemplate`'s auto-configuration has a
  genuine bug in this exact Spring Boot release (see README.md, "A note
  on this project's Spring Boot / Jackson versions," for the verified
  stack trace). `MockMvc` is older, more fundamental, and unaffected.
- **Click-to-select instead of drag-and-drop** (Phase 4) — the brief
  explicitly allows either ("click-to-select or drag-and-drop"); we chose
  the simpler one, since it needs no pointer-drag-tracking JavaScript and
  is equally intuitive, and it is naturally keyboard-accessible (a real
  drag-and-drop implementation would need a separate keyboard-only path
  built on top anyway).
- **A single `requestInFlight` boolean guard**, not a request-ID/
  cancellation scheme (Phase 4) — simpler to write and explain, and it
  fully satisfies the brief's requirement by construction: since at most
  one request is ever in flight, there is no "which response arrived
  last" race to resolve in the first place.
- **One shared `GameResponse` JSON shape for every mutating endpoint**
  (Phase 3, exercised fully in Phase 4) — the frontend has exactly one
  function, `applyResponse()`, that updates the whole page from any
  response, regardless of which action produced it.
- **Hints-used counter is client-side only, reset by restart/difficulty/
  new** (Phase 4) — the backend's `GameEngine` does not track this yet
  (a deliberate Phase 2 scope decision), so the brief's "hints used,
  where supported by the existing state model" is satisfied honestly: it
  is shown, but documented as not yet backend-persisted, rather than
  silently faked as if it were.
- **Development-only "Start Challenge" button kept, not deleted, going
  into Phase 5** (Phase 4) — it already does the one thing Phase 5 needs
  it to do (start a fresh puzzle); only its temporary labelling/banner
  will be removed once the real timer is wired to the same click.
- **A fixed deadline (`Date.now()`-based), not a per-second decrement**
  (Phase 5) — the brief explicitly asked for this, for a concrete reason:
  it cannot drift under browser tab throttling, since every tick
  recomputes remaining time from the real clock rather than trusting how
  many ticks actually fired.
- **A console-only dev timer hook (`window.__devSetRemainingSeconds`),
  not a visible UI control** (Phase 5) — satisfies "do not expose a
  timer bypass... to normal players" by construction: there is nothing
  to click, see, or stumble onto in the rendered page.
- **`puzzleAttemptCredited` as a single extra boolean, not a backend
  statistics system** (Phase 5) — the brief explicitly says a new Java
  backend statistics system is not necessary unless genuinely required;
  this one boolean, reset only when a new attempt begins, was sufficient
  to satisfy the "no duplicate completion records" requirement, verified
  directly in browser testing.
- **Learning Mode replays Java's move list via plain array pop/push, not
  a second recursive solver** (Phase 5) — `buildLearningSnapshots()`
  never decides which disk moves where; it only applies decisions Java
  already made, which is why it does not count as "a second recursive
  Tower of Hanoi solver in JavaScript."
- **Phase annotation ("clearing" vs. "restacking") determined by
  scanning the real move list, not a recursive trace** (Phase 5) — avoids
  the brief's explicit warning against "invented recursion traces": the
  question "has a larger disk already moved by this step?" is answered
  by reading Java's actual output, not by re-deriving recursion depth.
- **One shared Final Summary modal combining "Time's Up!" with the
  statistics**, rather than two separate sequential overlays (Phase 5) —
  the brief describes both as required content; showing them together
  is simpler to implement and read, and loses nothing the brief asks for.
- **Hostname-based gating for the dev timer hook, not an environment
  variable or build flag** (Phase 6) — this is a vanilla static site with
  no build step, so introducing a config/env-var system just to flip one
  function on or off would itself be the kind of unnecessary architecture
  the brief repeatedly warns against. A plain `window.location.hostname`
  check needs no new files, no build tooling, and naturally stops working
  the moment the site is deployed to a real domain.
- **`docs/` as a separate evidence folder, not inline in README.md**
  (Phase 6) — README.md and REQUIREMENTS.md stay focused on "how to run
  and what's done"; the much larger, more detailed testing matrix,
  code walkthrough, architecture diagrams, and report-evidence index live
  in their own files so they can be read (or handed to the report) on
  their own terms.
- **No code changes to the five DSA classes this phase** — the brief
  explicitly says not to rewrite correct, readable code just to shorten
  it. The Phase 6 audit's conclusion (recorded in
  `docs/JAVA_CODE_WALKTHROUGH.md`) was that all five already met the
  simplicity bar; the only change made anywhere in `src/` this phase was
  the one-function dev-hook hardening in `script.js`.
- **Light/dark theme toggle** (post-Phase-6) — not requested by the
  brief, added as a presentation-polish nicety. Implemented with only CSS
  custom properties re-scoped under `:root[data-theme="..."]` plus one
  attribute toggle - no component's markup or logic branches on theme, so
  it carries zero risk to game logic.
- **Three-tier responsive header** (post-Phase-6) — refines, rather than
  replaces, the existing `900px`/`640px` breakpoints already used by the
  rest of the page, so the whole page continues adapting in sync at the
  same widths instead of introducing a header-specific breakpoint value.
- **"Full-challenge completion" early finish** (post-Phase-6) — explicitly
  an unofficial UX addition (see its own code comment in `script.js`:
  *"This is a UX refinement, not an official assignment rule"*). It was
  added because, without it, a player who deliberately clears all three
  difficulties early has nothing left to do but watch an unused clock run
  out. It reuses the exact same `challengeStats.difficultyLevelsCleared`
  set already built for the Final Summary - no new counting mechanism was
  introduced, only a new condition (`isFullChallengeComplete()`) checked
  against data that already existed.

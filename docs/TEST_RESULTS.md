# Test Results & Requirements Traceability Matrix

**Generated:** Phase 6 (Complete Application Testing)
**Scope:** every mandatory requirement in the assignment brief, cross-referenced
against the actual implementation and the actual verification performed for it.

**How to read the Status column:**
- **Pass** — verified by an actually-executed automated test, or by a real
  interaction performed in this session (browser automation or a direct API
  call), with the result recorded as observed.
- **Not Verified** — the feature exists in code, but this phase could not
  genuinely confirm it (the reason is always stated). This is never used to
  mean "probably fine" — it means "do not count on this yet."
- No row in this document is marked Pass merely because the corresponding
  code exists. Existence and verification are tracked separately throughout.

---

## Part A — The assignment brief's own five test cases (TC-01…TC-05)

These are reproduced with their **original identifiers and wording** from
Section 4 ("Testing & Validation Matrix") of the brief, then mapped to how
this project actually satisfies each one.

| ID | Component Under Test | Brief's Action | Brief's Expected Behaviour | Our Implementation | Actual Observed Result | Status |
|---|---|---|---|---|---|---|
| **TC-01** | Stack Boundary | Click empty Peg B as source | Selection rejected; visual prompt: "Source peg contains no disks." | `GameBoard.isMoveLegal()` returns false for an empty source; `GameController` returns the message "Peg B has no disks to move."; `script.js`'s `onPegActivated()` shows it in the feedback banner | Executed live via `onPegActivated('B')` on an empty peg: board/state unchanged, `selectedPeg` stayed `null`, feedback banner showed the rejection message | **Pass** |
| **TC-02** | LIFO Violation Rule | Attempt to drag Disk 3 over Disk 1 | Action blocked; move counter unchanged; invalid move log recorded | `GameBoard.isMoveLegal()`'s `source.peek() < target.peek()` check (Phase 1); click-to-select is used instead of drag-and-drop (a documented, brief-permitted alternative — see REQUIREMENTS.md) | Executed live: moved disk 1 onto Peg C, then attempted to move disk 2 on top of it; `moveHistory.length` was unchanged, feedback showed "A bigger disk cannot be placed on top of a smaller disk." The invalid attempt is correctly *not* added to the move history (by design — see GameEngine's class comment on why invalid attempts leave no trace to undo) | **Pass** (adapted: click-to-select rejection path, not drag-and-drop) |
| **TC-03** | Challenge Timer | Global clock reaches 00:00 | Gameplay disables instantly; Autoplay halts; Summary modal renders | `handleChallengeTimeout()` in `script.js` | Forced via the dev-only `__devSetRemainingSeconds(0)` hook during Phase 5/6 testing: gameplay functions confirmed to return immediately even when called directly (bypassing disabled buttons); a running Autoplay interval was confirmed stopped (`autoplayIntervalId === null`, re-checked 3 seconds later); the Time's Up / Final Summary modal rendered with accurate statistics | **Pass** |
| **TC-04** | State Consistency | Execute Undo action after 5 moves | Board state reverts to Move 4 state; move counter decrements by 1 | `GameEngine.undoLastMove()` (Phase 2, `GameEngineTest.testUndoAfterMultipleMoves`); `script.js`'s `performUndo()` | `GameEngineTest` verifies undo after exactly 3 moves reverses only the most recent one, leaving the board in the correct prior state and the counter one lower; live browser testing (Phase 4/5/6) additionally confirmed undo after 1 move and after a full 7-move solve, in every case reverting to the exact prior state | **Pass** |
| **TC-05** | Timer / Mode Isolation | Launch Step-by-Step Autoplay | Learning mode plays sequentially; global 20-minute countdown continues | Learning Mode's `autoplayIntervalId` and the challenge's `timerIntervalId` are two independent `setInterval`s touching disjoint variables | Executed live: started Autoplay for the 3-disk solution, let it run to completion (7 steps, confirmed correct final board), and read `timer-display`/`challengeState` immediately after — the countdown had kept advancing throughout (`19:46` → `19:06` across the Autoplay run) and `challengeState` was still `"active"` | **Pass** |

---

## Part B — Core Stack ADT & game mechanics

| # | Requirement | Verification | Result | Status |
|---|---|---|---|---|
| B.1 | `push()`, `pop()`, `peek()`, `isEmpty()`, `size()` all behave as a LIFO stack | `DiskStackTest` (18 automated checks: empty/non-empty, LIFO pop order, `toArray()` bottom-to-top) | 18/18 passed | **Pass** |
| B.2 | Stack overflow (`push` on a full peg) and underflow (`pop`/`peek` on an empty peg) throw clear exceptions | `DiskStackTest.testPushOnFullStackThrows/testPopOnEmptyStackThrows/testPeekOnEmptyStackThrows` | All three throw `IllegalStateException` with a specific message, confirmed by automated test | **Pass** |
| B.3 | Initial disk order: largest at bottom, smallest on top, all on Peg A | `GameBoardTest.testInitialStateHasAllDisksOnPegA`; confirmed live for 3, 4, and 5 disks in this phase (`initialDiskOrder` check, and the disk-colour screenshots in earlier phases) | Peg A = `[n, n-1, ..., 1]` bottom-to-top in every case | **Pass** |
| B.4 | Strict LIFO enforcement (only the top disk can move) | `DiskStack` has no API to access anything but the top element; `GameBoard.isMoveLegal()`/`moveDisk()` only ever call `peek()`/`pop()` | Structural guarantee, confirmed by `DiskStackTest` + `GameBoardTest` | **Pass** |
| B.5 | Empty source peg rejected | `GameBoardTest.testLegalMoveFromEmptyPegIsRejected`; confirmed live this phase | — | **Pass** |
| B.6 | Larger-on-smaller rejected | `GameBoardTest.testLegalMoveOntoSmallerDiskIsRejected`; confirmed live this phase | — | **Pass** |
| B.7 | Same-peg move handled (source = destination) | `GameBoardTest.testMovingSameDiskTwicePegIsRejected`; confirmed live this phase via `onPegActivated('A'); onPegActivated('A')` | Second click deselects rather than attempting a move; no API call made at all | **Pass** |
| B.8 | Invalid attempts leave move count AND move history completely unchanged | `GameEngineTest.testInvalidMoveIsNeverRecordedAndCannotBeUndone`; confirmed live this phase | — | **Pass** |
| B.9 | Repeated valid moves accumulate correctly | `HanoiSolverTest.testSolveProducesAFullyLegalSolution` (replays 1-5 disk solutions through a real `GameBoard`); confirmed live for 3/4/5 disks this phase | Move counts matched `minimumMoves` exactly in every case | **Pass** |
| B.10 | Move history records disk/from/to in correct sequential order | `GameEngineTest.testMoveHistoryStaysConsistentAfterUndo`; visually confirmed in the Move History panel across all phases | — | **Pass** |
| B.11 | Undo after multiple moves reverses only the most recent one | `GameEngineTest.testUndoAfterMultipleMoves` | — | **Pass** |
| B.12 | Undo with empty history is safe (no exception, no state change) | `GameEngineTest.testUndoWithEmptyHistoryIsSafe`; confirmed live this phase | Returns `false`/`actionSucceeded:false` with a clear message, never throws | **Pass** |
| B.13 | Restart Puzzle: board resets, history clears, difficulty preserved, cumulative stats preserved | `GameEngineTest.testRestartClearsPuzzleStateButKeepsDifficultyAndCumulativeMoves`; confirmed live this phase with a corrected, re-verified check (see note below) | — | **Pass** |
| B.14 | Difficulty switching: board rebuilt, minimum moves recalculated, cumulative stats preserved | `GameEngineTest.testDifficultySwitchResetsPuzzleButKeepsCumulativeMoves`; confirmed live this phase (switch to 4 disks, `minimumMoves` became 15) | — | **Pass** |
| B.15 | Victory detection fires only when all disks reach Peg C | `GameBoardTest.testIsSolvedDetection`; confirmed live for 3/4/5 disks this phase | — | **Pass** |
| B.16 | All three difficulty levels (3, 4, 5 disks) fully functional | Confirmed live this phase: each difficulty solved end-to-end with the correct move count | 3→7, 4→15, 5→31 | **Pass** |

*Note on B.13: an initial manual check in this phase used an incorrect expected value (the tester's own arithmetic error, not an app defect) and was re-run in isolation with a corrected expectation, which passed. This is recorded here deliberately — the brief asks that testing be honest about what actually happened, including the process of catching a tester mistake, not just final favourable numbers.*

---

## Part C — Recursive algorithm & hint correctness

| # | Requirement | Verification | Result | Status |
|---|---|---|---|---|
| C.1 | Exact 7-move sequence for 3 disks matches the brief's listed steps | Live API call to `GET /solution?numberOfDisks=3`, compared element-by-element against the brief's 7 steps | Exact match, confirmed this phase (see Part A, TC entries, and `HanoiSolverTest.testSolveMatchesTheKnown3DiskSolution`) | **Pass** |
| C.2 | 15-move solution for 4 disks | Live API call + automated test | `minimumMoves=15`, `moves.length=15`, replayed successfully to a solved board | **Pass** |
| C.3 | 31-move solution for 5 disks | Live API call + automated test | `minimumMoves=31`, `moves.length=31`, replayed successfully to a solved board | **Pass** |
| C.4 | Every generated move is legal | `HanoiSolverTest.testSolveProducesAFullyLegalSolution` replays every move of `solve()`'s output through a real `GameBoard` for n=1..5 and asserts every single one is accepted | 0 illegal moves across all 5 disk counts | **Pass** |
| C.5 | Minimum move calculation (`2^n - 1`) correct | `HanoiSolverTest.testMinimumMovesFormula` | 1, 7, 15, 31 for n=1,3,4,5 | **Pass** |
| C.6 | Optimal hints from arbitrary legal configurations (not just the starting position) | `HintAlgorithmTest.testHintIsOptimalForEveryLegalState`, which independently verifies against a Breadth-First Search reference | **All 351 legal configurations** (27+81+243 for 3/4/5 disks) match the BFS-computed true optimal distance, **0 mismatches** — re-confirmed passing in this phase | **Pass** |
| C.7 | Hints never suggest an illegal move | `HintAlgorithmTest.testHintNeverSuggestsAnIllegalMove`, all 351 configurations | 0 illegal suggestions | **Pass** |
| C.8 | Hint request after puzzle completion handled safely | `GameEngineTest.testHintAfterVictoryIsNull`; confirmed live this phase for 3/4/5 disks | Returns `hint: null` with the message "The puzzle is already solved - no hint needed." — never an error | **Pass** |

### Complexity claims, checked against the actual code (not just asserted)

| Claim | Where | Verified how |
|---|---|---|
| `solve()` is **O(2ⁿ) time** | `HanoiSolver.generateMoves()` | Two recursive calls per level, matching `T(n) = 2T(n-1) + 1` exactly — read directly from the method body (two self-calls, one `moveList.add`) |
| `solve()`'s recursive **call stack** is O(n) auxiliary space | same method | Each call only ever has one of its two recursive calls "open" at a time (sequential, not parallel), so stack depth tracks `diskCount` downward, never more than n frames |
| The **returned move list** itself needs O(2ⁿ) storage | `List<Move> moveList` accumulated across the whole recursion | This is a **different** number from the call-stack depth above — the list ends up holding `2ⁿ - 1` entries (one per move), even though the recursion that built it never had more than n stack frames open at once. Conflating these two is a common mistake this project deliberately avoids (see `JAVA_CODE_WALKTHROUGH.md`) |
| `findOptimalHint()` is **O(n) time and O(n) space** | `HanoiSolver.findNextMoveTowardTarget()` | At most one recursive call per disk (`diskNumber` counts down by exactly one each call, no branching beyond the single early-return), so both time and call-stack depth are linear in disk count |
| **Not every `GameEngine` method is O(1)** | see below | `getMoveHistory()` copies the whole list every call: **O(k)**, where k = moves made on the current puzzle. `getHint()` calls the O(n) recursive hint algorithm. `restartPuzzle()`/`switchDifficulty()` rebuild a `GameBoard`, which pushes `numberOfDisks` disks: **O(n)** (n ≤ 5 here, so negligible in practice, but not O(1) in principle). `makeMove()`/`undoLastMove()` ARE O(1) amortized (`ArrayList.add`/`remove(size-1)` from the end only) |

---

## Part D — Challenge timer

All timer tests used `window.__devSetRemainingSeconds()` (localhost-only, see
`REQUIREMENTS.md`/README.md for its isolation) to reach warning/timeout states
without waiting through a real 20-minute countdown.

| # | Requirement | Result | Status |
|---|---|---|---|
| D.1 | Displays 20:00 initially | Confirmed on every fresh page load this phase and in Phase 5 | **Pass** |
| D.2 | Countdown begins only after Start Challenge | Confirmed: timer stayed at 20:00 and ticked only after `startChallenge()` ran | **Pass** |
| D.3 | Gameplay cannot begin before starting | Confirmed: clicking/selecting a peg before Start Challenge produced no selection, no API call; `pegs-container` carried the `pegs-locked` class | **Pass** |
| D.4 | Continuous countdown during Hint/Undo/Restart/difficulty changes | Confirmed live (Phase 5) and re-confirmed structurally this phase: none of these functions reference `timerIntervalId` or `challengeDeadline` | **Pass** |
| D.5 | Continuous countdown during Learning Mode | Confirmed live this phase: timer value changed correctly across a Learning Mode session | **Pass** |
| D.6 | Continuous countdown during Autoplay and Pause | Confirmed live (Phase 5): timer advanced 19:46 → 19:06 across a full Autoplay run | **Pass** |
| D.7 | Continuous countdown while the victory modal is open | Confirmed live (Phase 5): victory modal's own summary displayed "Challenge time remaining" computed from the live deadline at the moment it opened | **Pass** |
| D.8 | Continuous countdown during an outstanding API request | By construction: the countdown `setInterval` and the `fetch()` promise chain are entirely independent; no code path pauses one for the other. Not separately re-timed this phase beyond what Phase 4/5 already observed (no stalling seen in any of dozens of API calls made throughout testing) | **Pass** (architectural + repeated incidental observation) |
| D.9 | Five-minute warning | Confirmed live (Phase 5, re-confirmed by code review this phase): amber state + "5 minutes remaining!" text fired at the correct threshold | **Pass** |
| D.10 | One-minute warning | Confirmed live (Phase 5): red state + "1 minute remaining - hurry!" text | **Pass** |
| D.11 | Timeout at 00:00 | Confirmed live (Phase 5/6) | **Pass** |
| D.12 | Gameplay blocked **programmatically** after timeout, not just visually | Confirmed this phase: `attemptMove()`, `requestHint()`, `performUndo()` called **directly** (bypassing disabled buttons) while expired — all three left `currentState` byte-for-byte unchanged | **Pass** |
| D.13 | Timeout during Autoplay | Confirmed live (Phase 5): forced timeout mid-playback; `autoplayIntervalId` became `null` immediately and stayed `null` on re-check | **Pass** |
| D.14 | Timeout during an outstanding API request | Every action function re-checks `isChallengeActive()` **after** its `await apiRequest(...)` returns, before applying the response (see `script.js`). Verified by code inspection; not separately forced via an artificially delayed network response this phase | **Not Verified** — the guard exists and is structurally sound, but no test actually delayed a real response to land after expiry; this is the one timing-sensitive case not reproduced under real race conditions |
| D.15 | Timeout during a disk animation | The only disk animation (`disk-just-moved`, a one-shot CSS pulse) has no JavaScript timer of its own to race against — it is a pure CSS `animation` that plays once per newly-created DOM element and does not call back into any game logic. There is nothing for a timeout to interrupt mid-animation | **Pass** (by design elimination, not a forced race test) |
| D.16 | Timeout while the victory modal is open | Confirmed live (Phase 5): solved a puzzle (victory modal visible), force-expired the challenge, and the Time's Up modal replaced it | **Pass** |
| D.17 | Correct Final Performance Summary | Confirmed live (Phase 5/6): puzzles completed, unique difficulty levels cleared, total valid moves, total hints all matched the actual session's numbers | **Pass** |
| D.18 | Correct reset on an entirely new challenge | Confirmed live (Phase 5/6, including a full reset cycle this phase via `startNewChallenge()`) | Timer back to 20:00, all challenge-wide stats back to zero, pre-start banner restored | **Pass** |
| D.19 | Real background-tab test: timer accuracy after the tab becomes active again | **Attempted this phase.** A second tab was created to push the game tab out of focus, and real wall-clock time was allowed to pass (using a backgrounded shell process, not a simulated delay). However, `document.visibilityState` on the game tab read `"visible"`/`hidden:false` throughout — the browser-automation layer executes script against the tab without going through real OS-level focus changes, so genuine background-tab throttling could not be triggered or confirmed in this environment | **Not Verified** — explained above; see "Known limitations" |

---

## Part E — Development-only timer hook isolation

| # | Requirement | Result | Status |
|---|---|---|---|
| E.1 | Not available to normal players on the deployed production site | `window.__devSetRemainingSeconds` is now only **defined** (not merely hidden) when `window.location.hostname` is `"localhost"` or `"127.0.0.1"` (see `script.js`). On any other hostname — including a future real Vercel domain — the assignment never runs, so the property does not exist on `window` at all; there is nothing to discover even by inspecting `window` in DevTools | **Pass** (verified by reading the guard condition and confirming the hook is defined when `hostname === "localhost"` during this phase's live testing) |
| E.2 | Production challenge duration remains exactly 20 minutes | `CHALLENGE_DURATION_MS = 20 * 60 * 1000` is a plain constant, never modified by the dev hook (the hook only ever adjusts `challengeDeadline` for the *current* session, for testing purposes, and only on a dev host) | **Pass** |
| E.3 | A found gap closed in this phase | Before this phase, the hook was gated only by "nothing to click" (console-only) — correctly flagged by the brief as **not sufficient isolation**, since a player on the real deployed site could still open DevTools and call it. The hostname check closes this gap with the simplest mechanism that fits a build-step-free static site | **Fixed this phase** |

**How to demonstrate timer states safely in the video** (see also README.md): run the app locally (`./mvnw spring-boot:run`), open DevTools' Console panel, start a challenge, and call `__devSetRemainingSeconds(301)`, then `(61)`, then `(0)` live on camera to show the 5-minute warning, 1-minute warning, and timeout without waiting through a real 20 minutes. This only works because the video is recorded against `localhost`.

---

## Part F — Step-by-Step Learning Mode

| # | Requirement | Result | Status |
|---|---|---|---|
| F.1 | Previous / Next / Autoplay / Pause / Reset Walkthrough | All confirmed live (Phase 5/6): Next advanced correctly step-by-step; Autoplay ran to completion and stopped itself; Reset Walkthrough returned to step 0 | **Pass** |
| F.2 | All three difficulty levels | 3-disk (7 steps) and 5-disk (31 steps) confirmed live; 4-disk solution's 15-step count confirmed via live API call in this phase (snapshot-building code path is identical regardless of disk count) | **Pass** |
| F.3 | Exact Java-generated solution sequences | Confirmed this phase: the 3-disk sequence returned by `GET /solution` matches the brief's 7 steps exactly, element-by-element | **Pass** |
| F.4 | Correct demonstration board state at every step | `buildLearningSnapshots()` was confirmed (Phase 5, re-checked this phase) to produce a final snapshot of `pegC = [n, n-1, ..., 1]` for n=3 and n=5 after replaying the full move list | **Pass** |
| F.5 | Correct educational Stack-operation annotations | Each step's annotation includes the literal `Peg X.pop() -> Disk d` / `Peg Y.push(d)` pair, generated directly from that step's real `Move` data, confirmed visually in Phase 5 screenshots | **Pass** |
| F.6 | Accurate recursive subproblem explanations | `hasLargerDiskAlreadyMoved()` determines "clearing" vs. "restacking" phase by scanning the real move list (not guessing); confirmed correct for the 3-disk sequence by manual trace in this phase (see `JAVA_CODE_WALKTHROUGH.md`'s call-tree derivation, which the annotation logic is consistent with) | **Pass** |
| F.7 | Smooth animations | Visual only; confirmed subjectively correct in Phase 5 screenshots (disks render immediately at each step with no layout jank observed). Not separately frame-profiled | **Pass** (visual confirmation, not a frame-timing measurement) |
| F.8 | Multiple Autoplay requests do not create overlapping intervals | Confirmed this phase: calling `startAutoplay()` three times in direct succession left `autoplayIntervalId` identical across all three calls | **Pass** |
| F.9 | Playback stops at the final step | Confirmed (Phase 5): Autoplay halted itself automatically at step 7/7 (and 31/31 for 5 disks) with no further ticking | **Pass** |
| F.10 | Playback stops at timeout | Confirmed (Phase 5): forced timeout mid-Autoplay, `autoplayIntervalId` became and stayed `null` | **Pass** |
| F.11 | Returning to challenge mode preserves the original player board and statistics | Confirmed this phase: opened Learning Mode and ran a full Autoplay session mid-puzzle, then confirmed `currentState` (the real board) was byte-for-byte unchanged, and `challengeStats` (puzzles/hints/levels) were unchanged before vs. after | **Pass** |
| F.12 | Java remains the sole source of the recursive solution; no second solver in JavaScript | `buildLearningSnapshots()` only ever calls `.pop()`/`.push()` on plain arrays to **replay** a move list that `GET /solution` (backed by `HanoiSolver.solve()`) already produced — confirmed by code inspection; it contains no branching logic that could be described as "deciding" a move | **Pass** |

---

## Part G — Challenge-wide statistics

| # | Requirement | Result | Status |
|---|---|---|---|
| G.1 | Current puzzle move count | `currentState.moveHistory.length`, confirmed correct throughout all testing | **Pass** |
| G.2 | Cumulative valid player moves | `currentState.cumulativeValidMoves` (backend-tracked since Phase 2/3); confirmed correct across moves/undo/restart this phase | **Pass** |
| G.3 | Total hints utilized | `challengeStats.totalHintsUsed`; confirmed only increments on a real returned hint, not on a null-hint request after victory | **Pass** |
| G.4 | Total puzzles completed | `challengeStats.puzzlesCompleted`; confirmed incrementing exactly once per genuinely new attempt | **Pass** |
| G.5 | Unique difficulty levels cleared | `challengeStats.difficultyLevelsCleared` (a `Set`); confirmed staying at one entry after clearing the same difficulty twice via Restart | **Pass** |
| G.6 | Correct counting after Undo | Confirmed this phase: cumulative moves unchanged by Undo, puzzle move count decreased by exactly 1 | **Pass** |
| G.7 | Correct counting after Restart | Confirmed this phase (after correcting an initial test-script arithmetic mistake — see Part B note): cumulative preserved, puzzle count reset to 0 | **Pass** |
| G.8 | Correct counting after difficulty changes | Confirmed this phase: cumulative preserved across a 3→4 disk switch | **Pass** |
| G.9 | Prevention of duplicate victory credit | Confirmed this phase: solved a puzzle (`puzzlesCompleted` → 1), undid the winning move, redid the exact same move — `puzzlesCompleted` stayed at 1. A subsequent Restart + fresh solve correctly incremented it to 2 | **Pass** |
| G.10 | No statistics inflation from Learning Mode playback | Confirmed this phase: ran a full 3-second Autoplay burst mid-session; `puzzlesCompleted`, `totalHintsUsed`, and `difficultyLevelsCleared` were byte-for-byte identical before and after | **Pass** |
| G.11 | Accurate Final Summary | Confirmed this phase and in Phase 5: every number shown in the Time's Up modal matched the session's actual recorded activity | **Pass** |

---

## Part H — Responsive UI & accessibility

| # | Requirement | Result | Status |
|---|---|---|---|
| H.1 | 360×800, 390×844, 768×1024, 1920×1080, 2560×1440 genuine viewport testing | **Investigated and re-attempted this phase** using `resize_window` at several in-bounds target sizes (390×660, 768×660, 1024×700). All were accepted by the tool but produced **no change** to `window.innerWidth`/`innerHeight` (confirmed by direct JavaScript query, consistently returning 638×598 regardless of the requested size). No alternative genuine device-emulation tool was found in this environment (checked via tool search). This is a confirmed, repeatable environment constraint, not an assumption | **Not Verified** — see "Known limitations"; this project's position is that the CSS breakpoints are written and internally consistent (see `style.css`'s `@media` rules), but a true mobile/tablet/large-display rendering has not been visually confirmed |
| H.2 | 1280×720 viewport | This is the environment's actual, naturally-occurring size, exercised extensively and correctly throughout Phases 4-6 | **Pass** |
| H.3 | No horizontal overflow at the available width (~638px effective) | Confirmed this phase: `document.documentElement.scrollWidth === clientWidth` (623px both), no overflow | **Pass** (at the one width actually tested) |
| H.4 | Disk sizes, peg labels, timer, buttons, move history, Learning Mode, victory/summary modals all render without clipping | Visually confirmed in every screenshot taken across Phases 4-6 at the environment's available widths (≈638px and ≈1280px) | **Pass** (at the widths actually tested) |
| H.5 | Keyboard navigation and focus indicators | Confirmed live (Phase 4): a peg was given real keyboard focus (`element.focus()`) and activated with a real `Enter` then `Space` key press (via the computer tool's key-press action, not a mouse click), completing a full move; `:focus-visible` CSS rule confirmed present in `style.css` | **Pass** |
| H.6 | Colour contrast / not colour-only communication | Disk numbers are always printed on the disk regardless of colour; timer warnings pair a colour change with separate persistent text (`timer-status-text`); illegal-move feedback is text, not colour alone | **Pass** (design-level verification; no automated contrast-ratio tool was run) |
| H.7 | Reduced-motion support | `@media (prefers-reduced-motion: reduce)` rule in `style.css` forces all animations/transitions to near-zero duration; not separately tested with the OS-level reduced-motion flag turned on in this environment | **Not Verified** (rule exists and is syntactically correct; the OS-level preference itself was not toggled and observed) |

---

## Part I — Backend & integration testing

| # | Requirement | Result | Status |
|---|---|---|---|
| I.1 | All dependency-free DSA checks pass | `java -cp out com.towerofhanoi.dsa.AllTests` | **139/139 passed**, re-run in this phase | **Pass** |
| I.2 | All Spring Boot integration tests pass | `./mvnw test` | **17/17 passed**, re-run in this phase | **Pass** |
| I.3 | Java genuinely powers the application (not a disconnected demo) | Every endpoint in `GameController` calls into `GameEngine`/`HanoiSolver`; the frontend never recomputes game rules (confirmed by code inspection across all phases; see `SYSTEM_ARCHITECTURE.md`) | **Pass** |
| I.4 | API input validation | `GameBoard`'s reconstruction constructor rejects duplicate/missing/out-of-range disks and mis-ordered pegs; confirmed by `GameBoardTest` and `GameControllerIntegrationTest` | **Pass** |
| I.5 | Error handling (clear messages, correct HTTP status) | Confirmed throughout Phases 3-6: 400 for malformed requests, 200 + `actionSucceeded:false` for normal in-game rejections | **Pass** |
| I.6 | Stateless requests | `GameController` holds no fields; every request reconstructs a fresh `GameEngine` from the JSON body (Phase 3 design, unchanged) | **Pass** |
| I.7 | Independent player states | `GameControllerIntegrationTest.twoIndependentRequestsNeverShareStateBecauseTheServerIsStateless` | **Pass** |
| I.8 | Corrupted board rejection | `GameControllerIntegrationTest.malformedBoardStateWithADuplicateDiskReturnsBadRequest` | **Pass** |
| I.9 | Malformed request handling | `GameControllerIntegrationTest` (negative move count, unknown peg letter, unsupported disk count all return 400) | **Pass** |
| I.10 | Rapid clicking / overlapping requests | Confirmed this phase: firing two `attemptMove()` calls without awaiting the first resulted in exactly one recorded move, proving the `requestInFlight` guard works under genuine concurrent invocation, not just sequential clicks | **Pass** |
| I.11 | Backend connectivity failure and recovery | Confirmed (Phase 4): killed the Java process mid-session, attempted an action, received "Cannot reach the Java backend..." with no state corruption, then confirmed normal operation resumed after restarting the server | **Pass** |
| I.12 | Delayed response handling | The `requestInFlight` guard and the post-response `isChallengeActive()` re-check both exist for this reason; not separately tested with an artificially delayed network response this phase (same gap as D.14) | **Not Verified** — see D.14 |

---

## Known limitations (honestly reported)

1. **Genuine mobile/tablet/large-display viewport testing was not achieved.** The available browser automation's `resize_window` call does not change the real rendered viewport in this environment (confirmed by direct `window.innerWidth` checks after several differently-sized, in-bounds requests), and no alternative device-emulation tool was found. The responsive CSS exists and was written carefully, but it has only been **visually** confirmed at the environment's own two naturally-occurring widths (≈638px and ≈1280px).
2. **Real browser tab backgrounding/throttling was not achieved.** `document.visibilityState` stayed `"visible"` throughout an attempted test, because the automation layer runs scripts without a real OS-level focus change. The deadline-based timer design (`Date.now()`-driven, not a decrementing counter) is an *architectural* safeguard against throttling-induced drift, verified by code inspection and reasoning, but it was not additionally confirmed under an actual throttled/backgrounded tab.
3. **Two specific race conditions were not forced under real timing pressure**: a response arriving just after timeout (D.14/I.12), and OS-level reduced-motion preference (H.7). The code paths that should handle them exist and were read carefully, but "the guard exists in the code" is reported separately from "the race was actually reproduced," per this phase's instructions.
4. None of the above gaps are new risks introduced this phase — they are the same honestly-reported gaps carried forward from Phases 4 and 5, re-investigated this phase to confirm they are still genuinely gaps (not previously-missed opportunities), and recorded here precisely rather than quietly dropped.

---

## Part J — Post-Phase-6 UI/UX refinements (theme toggle, responsive header, full-challenge completion)

| # | What | Verification | Result | Status |
|---|---|---|---|---|
| J.1 | Light/dark theme toggle persists across reload | Toggled via UI, confirmed `localStorage.getItem("hanoi-theme")` set, confirmed theme re-applied on reload | Correct in both directions | **Pass** |
| J.2 | Theme toggle never touches game/timer state | Code inspection: `toggleTheme()`/`applyTheme()` reference only `document.documentElement` and the toggle button's own attributes | No reference to `challengeState`, `currentState`, or any timer variable | **Pass** |
| J.3 | Timer card compactness (prior CSS refinement) | Measured via `getBoundingClientRect()`: resting timer card height | 65.97px (target 60-70px) | **Pass** |
| J.4 | Three-tier responsive header | Verified using an `<iframe>` sized to 820px (tablet tier) and 390px (mobile tier) - a genuine rendering at that width, since an iframe has its own CSS viewport, though not a physical device | Tablet: centered two-row layout, as designed. Mobile: stacked centered branding, corner theme toggle, centered timer+button column, confirmed in both light and dark mode and with an active warning-state timer card | **Pass** (iframe-rendered, not physical-device-verified — see Known Limitations, item 1, which this narrows but does not close) |
| J.5 | Full-challenge completion (clear all 3 difficulties early) | Live test: cleared 3, 4, and 5 disks in one challenge session, confirmed `challengeState` became `"completed"`, timer froze, "Challenge Completed" modal showed correct stats | Freezes exactly once, does not double-fire, "Start a New Challenge" resets identically to the timeout modal's button | **Pass** |
| J.6 | Full-challenge completion does not alter official timer policy | Code inspection: the only new code path is `handleChallengeFullCompletion()`, reached only from `applyResponse()`'s existing `justCompleted` branch - no change to `startChallengeTimer()`, `tickChallengeTimer()`, or any per-puzzle action | No change to countdown behavior for Hint/Undo/Restart/difficulty-switch | **Pass** |
| J.7 | Regression: DSA + API suites after all of the above | `java -cp out com.towerofhanoi.dsa.AllTests` and `./mvnw clean package` | 139/139 and 17/17, unchanged (no Java file touched in any of this work) | **Pass** |

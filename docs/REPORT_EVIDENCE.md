# Report Evidence Index

This indexes material actually produced during development and testing,
for use while writing the formal technical report. **It is a pointer list,
not the report itself.** Every item below either points to a real saved
file or is marked as something you should recapture yourself (with exact
steps), rather than inventing a screenshot that does not exist.

## Screenshots actually saved to disk during this project

Only four screenshots were saved as standalone files during development
(most browser testing was viewed live rather than saved, since the point
was verifying behaviour, not building a gallery). These are genuine,
not reconstructed:

| File | Phase taken | What it shows |
|---|---|---|
| `screenshot-1797321239152-0.jpg` | Phase 4 | The initial game screen before Phase 5's timer work: header, difficulty selector, empty pegs, "Start Challenge (dev preview)" button and the development banner that existed at the time (since removed — see Phase 5/6) |
| `screenshot-1797321256751-1.jpg` | Phase 4 | The victory modal after solving the 3-disk puzzle in 7 moves, showing the "optimal solution - well played!" message (an earlier version, before Phase 5 added the "challenge time remaining" line) |
| `screenshot-1797321274674-2.jpg` | Phase 4 | The Metrics panel and Move History list after a completed 7-move solve |
| `screenshot-1797322383018-3.jpg` | Phase 5 | The current, production header and pre-start preview board — **no** dev-preview labelling, the "Start Challenge" button and pre-start banner as they exist now |

These files are managed by the Claude Code session's screenshot tooling,
not committed into the project's own `docs/` folder — copy them out if
you want them alongside this evidence index.

## UI states confirmed working live, but not saved as image files

These were all directly observed and verified during Phase 4, 5, and 6
browser testing (see `TEST_RESULTS.md` for the specific test and result),
but the screenshot was viewed in-session rather than written to disk. To
get report-ready images, run `./mvnw spring-boot:run`, open
`http://localhost:8080`, and reproduce each with the steps below — every
one of these is a genuinely working feature, confirmed in this phase or
an earlier one, not a guess at what it "should" look like.

| Evidence needed | How to reproduce it | Confirmed working in |
|---|---|---|
| Legal move (disk mid-transition) | Start a challenge, click Peg A then Peg C | Phases 4-6 |
| Illegal move rejection (bigger-on-smaller) | After the above, click Peg A then Peg C again | Phases 4-6 |
| Live Stack-operation trace | Visible under "Live Stack Trace" immediately after any move | Phases 4-6 |
| Hint highlighting (amber source / green target peg) | Click Hint during an active challenge | Phase 5 (zoomed screenshot taken and reviewed, not saved) |
| Step-by-Step Learning Mode mid-walkthrough | Click "Show Me the Solution", then Next a few times | Phases 5-6 |
| 5-minute timer warning | On `localhost`, open DevTools Console, run `__devSetRemainingSeconds(298)` | Phase 5 (zoomed screenshot taken and reviewed, not saved) |
| 1-minute timer warning | `__devSetRemainingSeconds(58)` | Phase 5 (as above) |
| Final Performance Summary ("Time's Up!") modal | `__devSetRemainingSeconds(0)` | Phases 5-6 |
| Light/dark theme toggle | Click the sun/moon switch in the header | Post-Phase-6 (zoomed screenshot taken and reviewed, not saved) |
| Responsive header - tablet/narrow-desktop tier | Resize the browser to ~800-820px wide (or use the project's own `<iframe>`-based verification method noted in `TEST_RESULTS.md`, Part J.4) | Post-Phase-6 (rendered and reviewed via iframe, not a physical device, not saved) |
| Responsive header - mobile tier | Resize to ~390px wide, or the iframe method above | Post-Phase-6 (as above) |
| "Challenge Completed" modal (early finish) | Clear all three difficulties (3, 4, 5 disks) once each within one challenge | Post-Phase-6 |
| Responsive layout at a genuinely different viewport, **on a real physical device** | **Not currently reproducible in this environment.** The iframe technique above gives a real CSS-viewport rendering, which is better evidence than nothing, but it is still not a physical device. If you have access to a real phone, tablet, or a different machine/browser, this remains the one piece of evidence worth capturing yourself before submission | Not verified (honestly reported) |

## The exact three-disk recursive call tree

This is traced directly from the real method signature in
`HanoiSolver.generateMoves(int diskCount, char fromPeg, char toPeg, char sparePeg, List<Move> moveList)`,
for the top-level call `generateMoves(3, 'A', 'C', 'B', moveList)`. It was
verified two ways: by hand-tracing the parameter substitutions below, and
separately by actually calling `GET /api/hanoi/solution?numberOfDisks=3`
and confirming the returned sequence matches exactly (see
`TEST_RESULTS.md`, C.1).

```
generateMoves(3, A, C, B)
├─ generateMoves(2, A, B, C)
│  ├─ generateMoves(1, A, C, B)
│  │  ├─ generateMoves(0, A, B, C) → base case, returns immediately
│  │  ├─ ADD Move: Disk 1, A → C
│  │  └─ generateMoves(0, B, C, A) → base case, returns immediately
│  ├─ ADD Move: Disk 2, A → B
│  └─ generateMoves(1, C, B, A)
│     ├─ generateMoves(0, C, A, B) → base case, returns immediately
│     ├─ ADD Move: Disk 1, C → B
│     └─ generateMoves(0, A, B, C) → base case, returns immediately
├─ ADD Move: Disk 3, A → C
└─ generateMoves(2, B, C, A)
   ├─ generateMoves(1, B, A, C)
   │  ├─ generateMoves(0, B, C, A) → base case, returns immediately
   │  ├─ ADD Move: Disk 1, B → A
   │  └─ generateMoves(0, C, A, B) → base case, returns immediately
   ├─ ADD Move: Disk 2, B → C
   └─ generateMoves(1, A, C, B)
      ├─ generateMoves(0, A, B, C) → base case, returns immediately
      ├─ ADD Move: Disk 1, A → C
      └─ generateMoves(0, B, C, A) → base case, returns immediately
```

**Reading the moves in the order they get added** (left to right, depth
first, exactly how Java actually executes it) gives:

1. Disk 1, A → C
2. Disk 2, A → B
3. Disk 1, C → B
4. Disk 3, A → C
5. Disk 1, B → A
6. Disk 2, B → C
7. Disk 1, A → C

This is an **exact match** for the seven steps required by the assignment
brief — not a coincidence, but the direct, traceable consequence of the
recursive structure: the tree has exactly 7 "ADD Move" leaves because
`T(3) = 2·T(2) + 1 = 2·3 + 1 = 7`, and their left-to-right order is fixed
by the "clear smaller disks, move the big one, restack smaller disks"
pattern applied recursively.

## Code excerpts worth including directly in the report

All of the following are real excerpts, already reproduced with full
context in `JAVA_CODE_WALKTHROUGH.md` — pick whichever best fits the
report section you are writing:

- `DiskStack.push()`/`pop()`/`peek()` — for the Stack ADT section.
- `GameBoard.isMoveLegal()` — for the move-validation section.
- `HanoiSolver.generateMoves()` — for the recursion/recurrence section,
  paired with the call tree above.
- `HanoiSolver.findNextMoveTowardTarget()` — for the "state-aware hint"
  section; pair it with the BFS-verification result (0 mismatches across
  351 configurations) from `TEST_RESULTS.md`, Part C.6.
- `GameEngine.makeMove()`/`undoLastMove()` — for the move-history/Undo
  section.

## What NOT to claim in the report

- Do not claim mobile responsiveness was verified on a genuine mobile
  viewport — it was not, in this environment (see `TEST_RESULTS.md`, H.1).
- Do not claim every `GameEngine` method is O(1) — several are O(n) or
  O(k) (see `JAVA_CODE_WALKTHROUGH.md`'s summary table).
- Do not claim the deadline-based timer is "immune" to every possible
  system-clock or browser behaviour — it is specifically designed to be
  resilient to `setInterval` throttling and tick-skipping, which is a
  narrower, accurate claim (see `TEST_RESULTS.md`, Part D and "Known
  limitations").

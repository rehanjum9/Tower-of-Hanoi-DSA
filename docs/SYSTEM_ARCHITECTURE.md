# System Architecture

This document explains how the frontend and backend actually fit together
in this project, for the technical report's architecture section.

## The three layers

1. **DSA core** (`com.towerofhanoi.dsa`) — plain Java, zero dependencies.
   `DiskStack`, `Move`, `GameBoard`, `HanoiSolver`, `GameEngine`. This
   layer has no idea Spring Boot, HTTP, or JSON exist.
2. **Web layer** (`com.towerofhanoi.web`) — a thin Spring Boot REST API
   (`GameController` plus small DTO classes) that translates JSON to/from
   DSA objects and calls into the DSA core to do the actual work.
3. **Frontend** (`src/main/resources/static/`) — vanilla HTML/CSS/JS,
   served directly by Spring Boot. Talks to the web layer over `fetch()`.

```
Browser (script.js)  --HTTP/JSON-->  GameController  --calls-->  GameEngine / HanoiSolver
      ^                                    |                         |
      |                                    v                         v
      '------------ JSON response -- GameStateData <---- GameBoard (3x DiskStack)
```

## Why the backend is stateless, and what that means for "the model"

There is no database, no server-side session, and no single long-lived
`GameEngine` object sitting in memory waiting for the next request. A web
server could be handling many different players at once, and this project
may eventually run on Vercel, where a request can land on a different,
short-lived container each time with nothing shared between them.

So the **browser holds the model**, not the server. Every request that
acts on the game carries the player's entire current state as JSON
(`GameStateData`: disk arrays, move history, cumulative move count) in its
body. `GameController` rebuilds a fresh `GameEngine` from that JSON,
performs exactly one action, and sends the new state back. The browser's
only job is to remember whatever it was last given and send it back next
time.

## Model-view synchronization

"The model" is the JSON (`GameStateData`) the backend last returned,
stored in exactly one JavaScript variable: `currentState`. Every rendering
function (`renderBoard()`, `renderMetrics()`, `renderMoveHistory()`,
`renderStackTrace()`) reads *only* from that variable — nothing else in
the page keeps its own separate copy of "what the board looks like."

The synchronization rule is simple and one-directional:

1. User does something (clicks a peg, presses Hint, etc.).
2. `script.js` sends the *current* `currentState` plus the action to the
   REST API.
3. Java validates and performs the action, using `GameEngine`/`GameBoard`/
   `HanoiSolver` — the single source of truth for what is legal and what
   the result is.
4. Java returns the *new* complete state as JSON.
5. `applyResponse()` overwrites `currentState` with that JSON and
   re-renders everything from it.

The view is never updated optimistically ahead of the server's answer,
and the model is never computed or guessed on the frontend — it only ever
holds what Java last said. This means the displayed board can never drift
out of sync with what Java actually computed.

## Sequence: a single move, end to end

```mermaid
sequenceDiagram
    participant Player
    participant Browser as script.js
    participant API as GameController
    participant Engine as GameEngine / GameBoard
    participant Solver as HanoiSolver

    Player->>Browser: clicks Peg A, then Peg C
    Browser->>API: POST /api/hanoi/move?fromPeg=A&toPeg=C (body: currentState)
    API->>Engine: GameStateData.toEngine() rebuilds GameEngine
    API->>Engine: engine.makeMove('A','C')
    Engine->>Engine: board.moveDisk('A','C') (isMoveLegal -> pop -> push)
    Engine-->>API: true (move accepted)
    API->>API: GameStateData.fromEngine(engine) builds the response
    API-->>Browser: 200 OK, GameResponse JSON
    Browser->>Browser: applyResponse() overwrites currentState, re-renders
    Browser-->>Player: updated board, move history, Stack trace
```

Note that `Solver` (HanoiSolver) is only involved for `/hint` and
`/solution` requests — a plain move never needs it, since move legality
is entirely `GameBoard`'s job.

## Where the Step-by-Step Learning Mode fits

Learning Mode is architecturally a *side branch*, not a variant of the
main flow above:

```mermaid
flowchart LR
    A["GET /api/hanoi/solution?numberOfDisks=N"] --> B["HanoiSolver.solve() (Java, recursive)"]
    B --> C["List of Move objects (JSON)"]
    C --> D["buildLearningSnapshots() (JavaScript)"]
    D --> E["Array of board snapshots, one per step"]
    E --> F["Separate demonstration board (learning-peg-rod-A/B/C)"]
```

Java still generates the move sequence recursively; JavaScript only
*replays* that already-decided sequence onto plain arrays to produce
board snapshots for each step — it never decides which disk moves where.
This is why it is not "a second recursive solver": the only thing being
computed client-side is "what does the board look like after these N
already-known moves," which is a simple array pop/push replay, not a
search or decision process. The player's real `currentState` is never
touched by this branch at all, which is also why Learning Mode cannot
corrupt the player's board, history, or statistics.

## Package-level responsibility separation

```mermaid
graph TD
    subgraph "com.towerofhanoi.dsa (pure Java, no dependencies)"
        DS[DiskStack]
        MV[Move]
        GB[GameBoard]
        HS[HanoiSolver]
        GE[GameEngine]
        GB -->|owns 3x| DS
        GE -->|owns 1x| GB
        GE -->|calls| HS
        HS -->|produces/consumes| MV
    end
    subgraph "com.towerofhanoi.web (Spring Boot)"
        GC[GameController]
        GSD[GameStateData]
        GC --> GSD
        GSD -->|toEngine / fromEngine| GE
    end
    subgraph "static/ (vanilla JS)"
        SJ[script.js]
    end
    SJ <-->|HTTP/JSON| GC
```

The arrows only ever point from `web` into `dsa`, never the other way —
`GameEngine` and the rest of the DSA core have zero imports from the `web`
package, so the core logic could be reused by a completely different
frontend (or no frontend at all) without any change.

## A note on the theme toggle and responsive header (post-Phase-6)

Neither changes this architecture at all. The light/dark theme toggle is
a single HTML attribute (`<html data-theme="...">`) read only by
`style.css`'s CSS custom properties - no request, response, or DSA class
is aware it exists. The three-tier responsive header is CSS media queries
over the same DOM the model-view synchronization loop already renders
into. Both are presentation-layer concerns that sit entirely inside the
"Browser (script.js)" box in the diagrams above; they do not add a new
box or a new arrow.

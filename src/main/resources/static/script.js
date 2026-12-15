"use strict";

/* =========================================================================
   Tower of Hanoi: The 20-Minute Challenge! - frontend logic.

   This file does NOT implement any Tower of Hanoi rule, and it does NOT
   implement a second recursive solver. Every rule (LIFO stack validation,
   the recursive solver, the optimal hint, move counting) lives in Java on
   the backend. This script's jobs are: (1) send the player's clicks to
   the Java REST API, (2) take whatever JSON Java sends back and draw it,
   and, new in Phase 5, (3) run the 20-minute challenge countdown and
   replay the Java-generated solution sequence for Learning Mode. If a bug
   ever makes an illegal move "look" successful, that is a backend bug -
   this file trusts the server completely and never re-checks its rules.
   ========================================================================= */

const API_BASE = "/api/hanoi";
const CHALLENGE_DURATION_MS = 20 * 60 * 1000;
const FIVE_MINUTES_MS = 5 * 60 * 1000;
const ONE_MINUTE_MS = 60 * 1000;
const AUTOPLAY_STEP_DELAY_MS = 1400;

/* The three difficulty levels the full challenge path requires - used only
   to decide when to show the "Challenge Completed" early-finish summary
   (see handleChallengeFullCompletion below). This does NOT change the
   official timer policy: the countdown still never pauses or resets for
   any single puzzle, hint, undo, restart, or difficulty switch. */
const REQUIRED_DIFFICULTY_LEVELS = [3, 4, 5];

/* ---------------------------------------------------------------------
   Authoritative puzzle state. `currentState` is EXACTLY the GameStateData
   the Java backend last sent us - the same JSON object we must send back
   on the next request, since the backend keeps no memory of its own
   between requests (see README.md, "Why the backend is stateless").
   There is only one copy of this in the whole page; every part of the
   UI renders FROM it, nothing keeps its own separate copy.
   --------------------------------------------------------------------- */
let currentState = null;      // GameStateData | null (null = no puzzle started yet)
let minimumMoves = 7;         // from the last GameResponse
let puzzleSolved = false;     // from the last GameResponse
let selectedPeg = null;       // 'A' | 'B' | 'C' | null - the peg clicked first
let pendingDifficulty = 3;    // chosen before Start Challenge is pressed
let hintsUsedThisPuzzle = 0;  // client-side only, resets every puzzle; see README
let activeHintPegs = null;    // { source: 'A', target: 'C' } | null
let hintClearTimer = null;
let lastMovedDisk = null;     // { diskSize, toPeg } | null - used only for the "just moved" animation

/* requestInFlight is the ONLY thing standing between the user and the
   backend getting two overlapping requests. While it is true, every
   action function below refuses to start a new request. Because no two
   requests are ever in flight together, there is no "which response
   arrives first" race to worry about for ordinary gameplay requests. */
let requestInFlight = false;

/* ---------------------------------------------------------------------
   Challenge-wide state (new in Phase 5). "Challenge" means the whole
   20-minute session, as opposed to "puzzle", which means the one board
   currently on screen. A player can complete several puzzles (and
   restart or switch difficulty many times) within a single challenge.
   --------------------------------------------------------------------- */
let challengeState = "not-started"; // "not-started" | "active" | "expired"
let challengeDeadline = null;        // epoch ms timestamp when time runs out
let timerIntervalId = null;
let warningsShown = { five: false, one: false };

/**
 * Challenge-wide statistics, required by the Final Performance Summary.
 * These are DELIBERATELY separate from puzzle-specific state (currentState)
 * and are never reset by Restart or a difficulty change - only by starting
 * a brand new challenge. See README.md's "Challenge-wide counting
 * conventions" section for the full rationale behind each one:
 *   - puzzlesCompleted / difficultyLevelsCleared only increase through the
 *     puzzleAttemptCredited guard below, which stops undo-then-resolve from
 *     crediting the same attempt twice.
 *   - totalHintsUsed only increases when the backend actually returned a
 *     real hint (not when the puzzle was already solved).
 *   - total valid moves executed is NOT duplicated here - it is read
 *     directly from currentState.cumulativeValidMoves, which the backend
 *     already tracks correctly (see GameEngine's class comment).
 */
let challengeStats = {
    puzzlesCompleted: 0,
    difficultyLevelsCleared: new Set(),
    totalHintsUsed: 0
};

/**
 * True once the CURRENT puzzle attempt's completion has already been
 * credited to challengeStats. Reset to false every time a fresh attempt
 * begins (Start Challenge, Restart, or a difficulty change). This is what
 * stops a player from solving a puzzle, undoing the winning move, and
 * redoing it to inflate "puzzles completed" - the victory modal and
 * justCompleted can still fire again (that is normal, expected feedback),
 * but the STATISTIC only ever counts the attempt once.
 */
let puzzleAttemptCredited = false;

/* =========================================================================
   Small DOM helpers
   ========================================================================= */

function byId(id) {
    return document.getElementById(id);
}

function isChallengeActive() {
    return challengeState === "active";
}

/* True once the challenge can no longer be played - either the 20-minute
   timer ran out ("expired") or the player cleared every required
   difficulty early ("completed"). Both states lock gameplay and learning
   mode identically; they only differ in which modal explained why. */
function isChallengeOver() {
    return challengeState === "expired" || challengeState === "completed";
}

function pegArray(pegLetter) {
    if (currentState) {
        return currentState["peg" + pegLetter];
    }
    // No real puzzle exists yet (challenge not started). The brief asks
    // for the initial puzzle to be visible but not playable, so we show a
    // local PREVIEW of the chosen difficulty without ever talking to the
    // backend - there is no real GameEngine behind this preview at all.
    if (pegLetter === "A") {
        return previewTowerArray(pendingDifficulty);
    }
    return [];
}

function previewTowerArray(numberOfDisks) {
    const tower = [];
    for (let disk = numberOfDisks; disk >= 1; disk--) {
        tower.push(disk);
    }
    return tower;
}

/**
 * The real minimum-moves VALUE always comes from the backend
 * (GameResponse.minimumMoves) once a puzzle exists. Before that, there is
 * no response to read it from yet, so this tiny formula - the exact same
 * 2^n - 1 already printed as static text on the difficulty buttons - is
 * used purely to keep the Metrics panel's preview accurate. It is not a
 * second implementation of any game rule, just arithmetic for a label.
 */
function minimumMovesFor(numberOfDisks) {
    return Math.pow(2, numberOfDisks) - 1;
}

function difficultyLabel(numberOfDisks) {
    if (numberOfDisks === 3) return "Easy (3 disks)";
    if (numberOfDisks === 4) return "Medium (4 disks)";
    if (numberOfDisks === 5) return "Hard (5 disks)";
    return numberOfDisks + " disks";
}

/* =========================================================================
   Talking to the Java backend
   ========================================================================= */

/**
 * Sends one request to the REST API and returns the parsed JSON body.
 * Throws a plain Error with a readable message for three distinct
 * failure cases: the network/server is unreachable, the response body
 * is not valid JSON, or the backend returned an HTTP error status (400
 * Bad Request, for a malformed request - see README.md's "REST API
 * reference" for exactly when this happens versus a normal in-game
 * rejection, which is still HTTP 200).
 */
async function apiRequest(method, path, queryParams, bodyObject) {
    let url = API_BASE + path;
    if (queryParams) {
        url += "?" + new URLSearchParams(queryParams).toString();
    }

    let response;
    try {
        response = await fetch(url, {
            method: method,
            headers: bodyObject ? { "Content-Type": "application/json" } : undefined,
            body: bodyObject ? JSON.stringify(bodyObject) : undefined
        });
    } catch (networkError) {
        throw new Error("Cannot reach the Java backend. Make sure the Spring Boot server is running on this address.");
    }

    let data;
    try {
        data = await response.json();
    } catch (parseError) {
        throw new Error("The backend sent a response that was not valid JSON.");
    }

    if (!response.ok) {
        throw new Error(data.message || ("The backend rejected this request (HTTP " + response.status + ")."));
    }

    return data;
}

/**
 * Wraps every user action: shows the loading indicator, disables the
 * controls so a second click cannot start an overlapping request, runs
 * the action, and always re-enables everything afterward - whether the
 * action succeeded or failed. This is the single guard that satisfies
 * "prevent overlapping requests, rapid double clicks, and delayed
 * responses from corrupting the board."
 */
async function withRequestGuard(action) {
    if (requestInFlight) {
        return;
    }
    requestInFlight = true;
    setLoading(true);
    setControlsEnabled(false);
    try {
        await action();
    } catch (error) {
        showFeedback(error.message, "error");
    } finally {
        requestInFlight = false;
        setLoading(false);
        setControlsEnabled(true);
    }
}

/* =========================================================================
   Game actions - each one talks to exactly one REST endpoint
   ========================================================================= */

async function startChallenge() {
    // "Handle repeated Start Challenge clicks safely": once a challenge has
    // begun (or already expired), this button does nothing at all - it is
    // also disabled visually, but the state check here is the real guard.
    if (challengeState !== "not-started") {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/new", { numberOfDisks: pendingDifficulty });

        challengeState = "active";
        hintsUsedThisPuzzle = 0;
        puzzleAttemptCredited = false;
        lastMovedDisk = null;
        clearHintHighlight();
        applyResponse(response);
        showFeedback(response.message, "info");

        startChallengeTimer();
        byId("start-challenge-btn-label").textContent = "Challenge In Progress";
        byId("pre-start-banner").classList.add("hidden");
    });
}

async function attemptMove(fromPeg, toPeg) {
    if (!isChallengeActive()) {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/move", { fromPeg: fromPeg, toPeg: toPeg }, currentState);

        // Checked again now that the response has arrived: the challenge
        // could have expired WHILE this request was in flight. If so, the
        // result must be discarded instead of updating an expired game.
        if (!isChallengeActive()) {
            return;
        }

        lastMovedDisk = response.actionSucceeded
            ? { diskSize: findMovedDiskSize(response.state, toPeg), toPeg: toPeg }
            : null;
        applyResponse(response);
        showFeedback(response.message, response.actionSucceeded ? "success" : "error");
    });
}

async function requestHint() {
    if (!isChallengeActive()) {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/hint", null, currentState);
        if (!isChallengeActive()) {
            return;
        }

        applyResponse(response);
        if (response.hint) {
            hintsUsedThisPuzzle++;
            challengeStats.totalHintsUsed++; // count successful hint requests only
            renderMetrics();
            highlightHint(response.hint);
            showFeedback(
                "Hint: move Disk " + response.hint.diskSize + " from Peg " + response.hint.fromPeg +
                " to Peg " + response.hint.toPeg + ". This does not move the disk for you.",
                "info"
            );
        } else {
            showFeedback(response.message, "info");
        }
    });
}

async function performUndo() {
    if (!isChallengeActive()) {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/undo", null, currentState);
        if (!isChallengeActive()) {
            return;
        }

        selectedPeg = null;
        lastMovedDisk = null;
        clearHintHighlight();
        applyResponse(response);
        showFeedback(response.message, response.actionSucceeded ? "success" : "error");
    });
}

async function performRestart() {
    if (!isChallengeActive()) {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/restart", null, currentState);
        if (!isChallengeActive()) {
            return;
        }

        hintsUsedThisPuzzle = 0;
        puzzleAttemptCredited = false; // restarting abandons the previous attempt; a fresh one begins
        selectedPeg = null;
        lastMovedDisk = null;
        clearHintHighlight();
        applyResponse(response);
        showFeedback(response.message, "info");
    });
}

async function switchDifficulty(numberOfDisks) {
    if (!isChallengeActive()) {
        return;
    }
    await withRequestGuard(async () => {
        const response = await apiRequest("POST", "/difficulty", { newNumberOfDisks: numberOfDisks }, currentState);
        if (!isChallengeActive()) {
            return;
        }

        hintsUsedThisPuzzle = 0;
        puzzleAttemptCredited = false; // a new difficulty always starts a fresh, uncredited attempt
        selectedPeg = null;
        lastMovedDisk = null;
        clearHintHighlight();
        stopAutoplay();
        closeLearningMode(); // the demonstration board would otherwise show the OLD difficulty's solution
        applyResponse(response);
        showFeedback(response.message, "info");
    });
}

/**
 * The response only tells us the disk's final peg, not its size
 * directly - but the moved disk is always the TOP disk of its
 * destination peg right after a successful move, so we can read it
 * straight back off the state the backend just gave us.
 */
function findMovedDiskSize(state, toPeg) {
    const contents = state["peg" + toPeg];
    return contents.length > 0 ? contents[contents.length - 1] : null;
}

/* =========================================================================
   Applying a GameResponse to the page
   ========================================================================= */

function applyResponse(response) {
    currentState = response.state;
    minimumMoves = response.minimumMoves;
    puzzleSolved = response.puzzleSolved;

    renderBoard();
    renderMetrics();
    renderMoveHistory();
    renderStackTrace();
    // Re-checked here (not just after the difficulty buttons are clicked)
    // because currentState.numberOfDisks only becomes the NEW difficulty
    // once this response actually arrives - doing it only at click time
    // would highlight the wrong button until the next unrelated render.
    updateDifficultyButtonStates();

    if (response.justCompleted) {
        if (!puzzleAttemptCredited) {
            puzzleAttemptCredited = true;
            challengeStats.puzzlesCompleted++;
            challengeStats.difficultyLevelsCleared.add(currentState.numberOfDisks);
        }

        // Full-completion check runs AFTER crediting, so it sees this
        // puzzle's difficulty. Only short-circuits to the completion
        // modal when the challenge is still genuinely active - if it was
        // already over (shouldn't happen, applyResponse is never called
        // once isChallengeActive() is false, but this keeps the order of
        // checks explicit) the ordinary victory modal is skipped anyway.
        if (isChallengeActive() && isFullChallengeComplete()) {
            handleChallengeFullCompletion();
        } else {
            showVictoryModal();
        }
    }
}

/* =========================================================================
   Rendering
   ========================================================================= */

function renderBoard() {
    ["A", "B", "C"].forEach(function (pegLetter) {
        const rod = byId("peg-rod-" + pegLetter);
        rod.innerHTML = "";

        const contents = pegArray(pegLetter);
        contents.forEach(function (diskSize) {
            const diskEl = document.createElement("div");
            diskEl.className = "disk disk-" + diskSize;
            diskEl.textContent = String(diskSize);

            const isTopDisk = diskSize === contents[contents.length - 1];
            if (isTopDisk && selectedPeg === pegLetter) {
                diskEl.classList.add("disk-selected");
            }
            if (lastMovedDisk && lastMovedDisk.toPeg === pegLetter && lastMovedDisk.diskSize === diskSize && isTopDisk) {
                diskEl.classList.add("disk-just-moved");
            }
            rod.appendChild(diskEl);
        });

        const pegEl = document.querySelector('.peg[data-peg="' + pegLetter + '"]:not(.peg-demo)');
        pegEl.classList.toggle("peg-selected", selectedPeg === pegLetter);
        pegEl.classList.toggle("peg-hint-source", !!activeHintPegs && activeHintPegs.source === pegLetter);
        pegEl.classList.toggle("peg-hint-target", !!activeHintPegs && activeHintPegs.target === pegLetter);

        const pegRoleLabel = { A: "Source", B: "Spare", C: "Target" }[pegLetter];
        const description = contents.length === 0 ? "empty" : (contents.length + " disk" + (contents.length === 1 ? "" : "s") + ", top disk " + contents[contents.length - 1]);
        pegEl.setAttribute("aria-label", "Peg " + pegLetter + ", " + pegRoleLabel + ", " + description);
    });

    byId("pegs-container").classList.toggle("pegs-locked", !isChallengeActive());
}

function renderMetrics() {
    const currentMoves = currentState ? currentState.moveHistory.length : 0;
    const activeMinimumMoves = currentState ? minimumMoves : minimumMovesFor(pendingDifficulty);
    byId("metric-current-moves").textContent = String(currentMoves);
    byId("metric-min-moves").textContent = String(activeMinimumMoves);
    byId("metric-difficulty").textContent = difficultyLabel(currentState ? currentState.numberOfDisks : pendingDifficulty);
    byId("metric-hints-used").textContent = String(hintsUsedThisPuzzle);
    byId("metric-cumulative-moves").textContent = currentState ? String(currentState.cumulativeValidMoves) : "0";
}

function renderMoveHistory() {
    const list = byId("move-history-list");
    list.innerHTML = "";

    if (!currentState || currentState.moveHistory.length === 0) {
        const emptyItem = document.createElement("li");
        emptyItem.className = "move-history-empty";
        emptyItem.textContent = "No moves yet.";
        list.appendChild(emptyItem);
        return;
    }

    currentState.moveHistory.forEach(function (move, index) {
        const item = document.createElement("li");
        item.textContent = "Move " + (index + 1) + ": Disk " + move.diskSize + " from Peg " + move.fromPeg + " to Peg " + move.toPeg;
        list.appendChild(item);
    });

    list.scrollTop = list.scrollHeight;
}

/**
 * Shows the exact Stack operations GameBoard.moveDisk() performs for
 * the most recent move, in the same order the real Java code calls
 * them: pop() the disk off its source peg, then push() it onto the
 * destination peg. See GameBoard.java's moveDisk() method - this is a
 * direct narration of that method, not a separate simulation.
 */
function renderStackTrace() {
    const traceEl = byId("stack-trace");
    if (!currentState || currentState.moveHistory.length === 0) {
        traceEl.textContent = "Make a move to see the real Java Stack operations.";
        return;
    }
    const lastMove = currentState.moveHistory[currentState.moveHistory.length - 1];
    traceEl.textContent =
        "Peg " + lastMove.fromPeg + ".pop()  -> Disk " + lastMove.diskSize + "\n" +
        "Peg " + lastMove.toPeg + ".push(" + lastMove.diskSize + ")";
}

/* =========================================================================
   Feedback banner, loading indicator, control enabling
   ========================================================================= */

function showFeedback(message, type) {
    const banner = byId("feedback-banner");
    banner.textContent = message || "";
    banner.classList.remove("feedback-success", "feedback-error", "feedback-info");
    if (type) {
        banner.classList.add("feedback-" + type);
    }
}

function setLoading(isLoading) {
    byId("loading-indicator").classList.toggle("hidden", !isLoading);
}

/**
 * Enables/disables every control according to BOTH whether a request is
 * currently in flight (the `enabled` parameter) AND the challenge's
 * current phase. Gameplay controls (Hint/Undo/Restart/pegs) only ever
 * become clickable while the challenge is genuinely "active" - this is
 * the visual half of the lock; the real enforcement is the
 * isChallengeActive() check at the top of every action function, which
 * still applies even if a button were somehow clicked while disabled.
 */
function setControlsEnabled(enabled) {
    const gameplayAllowed = enabled && isChallengeActive();

    byId("hint-btn").disabled = !gameplayAllowed;
    byId("undo-btn").disabled = !gameplayAllowed;
    byId("restart-btn").disabled = !gameplayAllowed;
    byId("start-challenge-btn").disabled = !enabled || challengeState !== "not-started";

    document.querySelectorAll(".difficulty-btn").forEach(function (btn) {
        btn.disabled = !enabled || isChallengeOver();
    });

    setLearningControlsEnabled();
}

/* =========================================================================
   Hint highlighting
   ========================================================================= */

function highlightHint(hint) {
    activeHintPegs = { source: hint.fromPeg, target: hint.toPeg };
    renderBoard();

    if (hintClearTimer) {
        clearTimeout(hintClearTimer);
    }
    hintClearTimer = setTimeout(clearHintHighlight, 4000);
}

function clearHintHighlight() {
    activeHintPegs = null;
    if (hintClearTimer) {
        clearTimeout(hintClearTimer);
        hintClearTimer = null;
    }
    renderBoard();
}

/* =========================================================================
   Peg selection / click-to-move interaction
   ========================================================================= */

function onPegActivated(pegLetter) {
    if (!isChallengeActive() || requestInFlight) {
        return;
    }

    if (selectedPeg === null) {
        if (pegArray(pegLetter).length === 0) {
            showFeedback("Peg " + pegLetter + " has no disks to select.", "error");
            return;
        }
        selectedPeg = pegLetter;
        renderBoard();
        return;
    }

    if (selectedPeg === pegLetter) {
        selectedPeg = null;
        renderBoard();
        return;
    }

    const fromPeg = selectedPeg;
    selectedPeg = null;
    renderBoard();
    attemptMove(fromPeg, pegLetter);
}

/* =========================================================================
   Difficulty selection
   ========================================================================= */

function onDifficultyButtonClick(numberOfDisks) {
    if (isChallengeOver()) {
        return;
    }
    pendingDifficulty = numberOfDisks;

    if (challengeState === "active") {
        // Do NOT update the button highlight here: currentState.numberOfDisks
        // is still the OLD difficulty until the /difficulty response comes
        // back, so applyResponse() is what refreshes it once that happens.
        switchDifficulty(numberOfDisks);
    } else {
        stopAutoplay();
        closeLearningMode(); // a stale demonstration for the OLD disk count must not linger
        updateDifficultyButtonStates();
        renderMetrics();
        renderBoard(); // refresh the pre-start preview tower to the new disk count
    }
}

function updateDifficultyButtonStates() {
    const activeDisks = currentState ? currentState.numberOfDisks : pendingDifficulty;
    document.querySelectorAll(".difficulty-btn").forEach(function (btn) {
        btn.classList.toggle("active", parseInt(btn.dataset.disks, 10) === activeDisks);
    });
}

/* =========================================================================
   The 20-minute challenge countdown
   ========================================================================= */

/**
 * Starts the countdown using a FIXED DEADLINE (challengeDeadline), not a
 * counter that gets decremented once a second. Every tick simply asks
 * "what is Date.now() compared to that fixed deadline?" This matters
 * because browser tabs can throttle setInterval (especially when a tab is
 * in the background) - ticks can arrive late, or be skipped entirely. A
 * decrementing counter would silently lose time when that happens; a
 * fixed deadline cannot drift, because every single tick recomputes the
 * remaining time from scratch using the real clock.
 */
function startChallengeTimer() {
    challengeDeadline = Date.now() + CHALLENGE_DURATION_MS;
    warningsShown = { five: false, one: false };

    if (timerIntervalId !== null) {
        clearInterval(timerIntervalId);
    }
    // 250ms is frequent enough to feel instant, without being wasteful.
    // Even if the browser throttles this and ticks arrive late, the very
    // next tick still computes the correct remaining time from the deadline.
    timerIntervalId = setInterval(tickChallengeTimer, 250);
    tickChallengeTimer();
}

function tickChallengeTimer() {
    if (challengeState !== "active") {
        return;
    }

    const remainingMs = challengeDeadline - Date.now();
    renderTimerDisplay(remainingMs);

    // Both checks run independently (not else-if): if the tab was
    // throttled hard enough that remaining time jumps from, say, 6
    // minutes straight past both thresholds in one tick, both warnings
    // still fire rather than silently skipping the 5-minute one.
    if (remainingMs <= FIVE_MINUTES_MS && remainingMs > 0 && !warningsShown.five) {
        warningsShown.five = true;
        showTimerWarning("five");
    }
    if (remainingMs <= ONE_MINUTE_MS && remainingMs > 0 && !warningsShown.one) {
        warningsShown.one = true;
        showTimerWarning("one");
    }

    if (remainingMs <= 0) {
        handleChallengeTimeout();
    }
}

function renderTimerDisplay(remainingMs) {
    const clampedMs = Math.max(0, remainingMs);
    const totalSeconds = Math.ceil(clampedMs / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;
    const text = String(minutes).padStart(2, "0") + ":" + String(seconds).padStart(2, "0");

    const isWarningFive = remainingMs <= FIVE_MINUTES_MS && remainingMs > ONE_MINUTE_MS;
    const isWarningOne = remainingMs <= ONE_MINUTE_MS && remainingMs > 0;
    const isExpired = remainingMs <= 0;

    byId("timer-display").textContent = text;

    // The warning/expired state is set on the whole .timer-card (not just
    // the digits) so the icon, border, label, and progress bar all change
    // together - the colour is never the only signal, see .timer-status-text.
    const cardEl = byId("timer-card");
    cardEl.classList.toggle("timer-warning-five", isWarningFive);
    cardEl.classList.toggle("timer-warning-one", isWarningOne);
    cardEl.classList.toggle("timer-expired", isExpired);

    updateTimerProgress(remainingMs, isWarningFive, isWarningOne, isExpired);
}

/**
 * Drives the slim progress bar from the SAME remainingMs the digits just
 * rendered from - there is no separate timer or interval behind it, it is
 * purely a visual read-out of the one real countdown in challengeDeadline.
 */
function updateTimerProgress(remainingMs, isWarningFive, isWarningOne, isExpired) {
    const pct = Math.max(0, Math.min(100, (remainingMs / CHALLENGE_DURATION_MS) * 100));
    const fillEl = byId("timer-progress-fill");
    fillEl.style.width = pct + "%";
    fillEl.classList.toggle("timer-progress-warning-five", isWarningFive);
    fillEl.classList.toggle("timer-progress-warning-one", isWarningOne);
    fillEl.classList.toggle("timer-progress-expired", isExpired);
}

/**
 * The warning text is a SEPARATE, persistent element (not just a colour
 * change on the timer itself) specifically so the warning is never
 * conveyed by colour alone - screen reader users and colour-blind players
 * get the same clear information as everyone else.
 */
function showTimerWarning(kind) {
    const statusEl = byId("timer-status-text");
    if (kind === "five") {
        statusEl.textContent = "5 minutes remaining!";
    } else if (kind === "one") {
        statusEl.textContent = "1 minute remaining - hurry!";
    }
}

function formatRemainingTime(remainingMs) {
    const clampedMs = Math.max(0, remainingMs);
    const totalSeconds = Math.ceil(clampedMs / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;
    return String(minutes).padStart(2, "0") + ":" + String(seconds).padStart(2, "0");
}

/**
 * Fires exactly once, the moment the countdown reaches zero. Everything
 * this function does is listed explicitly in the assignment brief's
 * timeout-enforcement requirements: stop gameplay, stop learning mode,
 * clear transient UI state, and show the required overlay/summary -
 * replacing the victory modal if it happened to be open at that instant.
 */
function handleChallengeTimeout() {
    if (isChallengeOver()) {
        return; // already handled (timed out, or already fully completed) - never run this twice
    }
    challengeState = "expired";

    clearInterval(timerIntervalId);
    timerIntervalId = null;
    stopAutoplay();

    selectedPeg = null;
    clearHintHighlight();
    renderBoard();
    renderMetrics();

    byId("timer-status-text").textContent = "Time's up!";
    byId("timer-card").classList.add("timer-expired");
    setControlsEnabled(true); // re-evaluate every control now that challengeState is "expired"

    hideVictoryModal(); // the timeout summary always takes precedence
    showTimeoutModal();
}

/**
 * True once the player has cleared every required difficulty level
 * (Easy, Medium, Hard) at least once during this challenge. This is a UX
 * refinement, not an official assignment rule: it only decides when to
 * stop the timer early, it never blocks a player from finishing a
 * difficulty they already cleared or from using the remaining time.
 */
function isFullChallengeComplete() {
    return REQUIRED_DIFFICULTY_LEVELS.every(function (disks) {
        return challengeStats.difficultyLevelsCleared.has(disks);
    });
}

/**
 * Fires once, the moment the player clears the LAST required difficulty
 * level with time still on the clock. Freezes the global timer (so it
 * does not keep counting down pointlessly after there is nothing left to
 * attempt) and shows a dedicated "Challenge Completed" summary instead of
 * the ordinary per-puzzle victory modal. This does not retroactively
 * change how any earlier puzzle completion was handled - completing the
 * 3-disk or 4-disk puzzle alone never stopped or reset the timer, and
 * still doesn't.
 */
function handleChallengeFullCompletion() {
    if (isChallengeOver()) {
        return;
    }
    challengeState = "completed";

    clearInterval(timerIntervalId);
    timerIntervalId = null;
    stopAutoplay();

    byId("timer-status-text").textContent = "Challenge completed!";
    byId("timer-card").classList.add("timer-complete");
    setControlsEnabled(true); // re-evaluate every control now that challengeState is "completed"

    hideVictoryModal(); // the full-completion summary takes precedence
    showChallengeCompleteModal();
}

/* =========================================================================
   Victory modal
   ========================================================================= */

function showVictoryModal() {
    const puzzleMoveCount = currentState.moveHistory.length;
    const extraMoves = puzzleMoveCount - minimumMoves;
    const remainingMs = challengeDeadline ? challengeDeadline - Date.now() : 0;

    let summary = "You solved the " + difficultyLabel(currentState.numberOfDisks) + " puzzle in " + puzzleMoveCount + " moves. " +
        "The mathematical minimum is 2^" + currentState.numberOfDisks + " - 1 = " + minimumMoves + " moves.";
    summary += extraMoves <= 0
        ? " That is the optimal solution - well played!"
        : " That is " + extraMoves + " more than optimal.";
    summary += " Challenge time remaining: " + formatRemainingTime(remainingMs) + ".";

    byId("victory-summary").textContent = summary;

    const nextDisks = Math.min(currentState.numberOfDisks + 1, 5);
    const nextBtn = byId("victory-next-difficulty");
    if (nextDisks === currentState.numberOfDisks) {
        nextBtn.textContent = "Play Hard Again";
    } else {
        nextBtn.textContent = "Try " + difficultyLabel(nextDisks);
    }
    nextBtn.dataset.nextDisks = String(nextDisks);

    byId("victory-modal").classList.remove("hidden");
}

function hideVictoryModal() {
    byId("victory-modal").classList.add("hidden");
}

/* =========================================================================
   Challenge Completed modal (early finish - see handleChallengeFullCompletion)
   ========================================================================= */

function showChallengeCompleteModal() {
    byId("complete-puzzles-completed").textContent = String(challengeStats.puzzlesCompleted);

    const clearedLevels = Array.from(challengeStats.difficultyLevelsCleared).sort(function (a, b) { return a - b; });
    byId("complete-levels-cleared").textContent = clearedLevels.length > 0
        ? clearedLevels.map(difficultyLabel).join(", ")
        : "None";

    byId("complete-total-moves").textContent = currentState ? String(currentState.cumulativeValidMoves) : "0";
    byId("complete-total-hints").textContent = String(challengeStats.totalHintsUsed);

    const remainingMs = challengeDeadline ? challengeDeadline - Date.now() : 0;
    byId("complete-time-remaining").textContent = formatRemainingTime(remainingMs);

    byId("challenge-complete-modal").classList.remove("hidden");
}

function hideChallengeCompleteModal() {
    byId("challenge-complete-modal").classList.add("hidden");
}

/* =========================================================================
   Time's Up / Final Performance Summary modal
   ========================================================================= */

function showTimeoutModal() {
    byId("summary-puzzles-completed").textContent = String(challengeStats.puzzlesCompleted);

    const clearedLevels = Array.from(challengeStats.difficultyLevelsCleared).sort(function (a, b) { return a - b; });
    byId("summary-levels-cleared").textContent = clearedLevels.length > 0
        ? clearedLevels.map(difficultyLabel).join(", ")
        : "None";

    byId("summary-total-moves").textContent = currentState ? String(currentState.cumulativeValidMoves) : "0";
    byId("summary-total-hints").textContent = String(challengeStats.totalHintsUsed);

    byId("timeout-modal").classList.remove("hidden");
}

function hideTimeoutModal() {
    byId("timeout-modal").classList.add("hidden");
}

/**
 * Starts a completely new challenge: every challenge-wide statistic is
 * reset to zero, a brand new 20-minute countdown will begin the next time
 * Start Challenge is pressed, and the board returns to the pre-start
 * preview. This button only ever appears inside the timeout modal or the
 * challenge-completed modal, both of which only ever appear once the
 * challenge is genuinely over - so there is no path for this to be used
 * as a hidden mid-challenge timer reset.
 */
function startNewChallenge() {
    hideTimeoutModal();
    hideChallengeCompleteModal();

    challengeState = "not-started";
    challengeDeadline = null;
    warningsShown = { five: false, one: false };
    challengeStats = { puzzlesCompleted: 0, difficultyLevelsCleared: new Set(), totalHintsUsed: 0 };

    currentState = null;
    minimumMoves = minimumMovesFor(pendingDifficulty);
    puzzleSolved = false;
    selectedPeg = null;
    hintsUsedThisPuzzle = 0;
    puzzleAttemptCredited = false;
    lastMovedDisk = null;
    clearHintHighlight();
    closeLearningMode();

    byId("timer-display").textContent = "20:00";
    byId("timer-status-text").textContent = "";

    const cardEl = byId("timer-card");
    cardEl.classList.remove("timer-warning-five", "timer-warning-one", "timer-expired", "timer-complete");

    const fillEl = byId("timer-progress-fill");
    fillEl.style.width = "100%";
    fillEl.classList.remove("timer-progress-warning-five", "timer-progress-warning-one", "timer-progress-expired");

    byId("pre-start-banner").classList.remove("hidden");
    byId("start-challenge-btn-label").textContent = "Start Challenge";

    renderBoard();
    renderMetrics();
    renderMoveHistory();
    renderStackTrace();
    updateDifficultyButtonStates();
    setControlsEnabled(true);
    showFeedback("", null);
}

/* =========================================================================
   Step-by-Step Learning Mode

   This replays the Java-generated solution on a SEPARATE demonstration
   board (learning-peg-rod-A/B/C) - a completely different set of DOM
   elements from the player's real board, with its own variables below.
   Nothing here ever reads or writes currentState, so the player's puzzle,
   move history, move counter, and challenge statistics cannot be touched
   by using this feature. The move SEQUENCE always comes from Java
   (GET /api/hanoi/solution); this code only replays it by applying each
   move's pop()/push() to plain JavaScript arrays, one step at a time - it
   does not decide what the moves are, so it is not a second solver.
   ========================================================================= */

let learningModeOpen = false;
let learningMoves = [];        // MoveData[] - exactly what Java returned
let learningSnapshots = [];    // board snapshots, index 0..learningMoves.length
let learningStep = 0;          // which snapshot is currently shown
let autoplayIntervalId = null;

async function openLearningMode() {
    if (isChallengeOver() || requestInFlight) {
        return;
    }
    const numberOfDisks = currentState ? currentState.numberOfDisks : pendingDifficulty;

    setLoading(true);
    try {
        const response = await apiRequest("GET", "/solution", { numberOfDisks: numberOfDisks }, null);
        learningMoves = response.moves;
        learningSnapshots = buildLearningSnapshots(numberOfDisks, learningMoves);
        learningStep = 0;
        learningModeOpen = true;

        byId("learning-mode-panel").classList.remove("hidden");
        byId("open-learning-mode-btn").classList.add("hidden");
        renderLearningStep();
    } catch (error) {
        showFeedback(error.message, "error");
    } finally {
        setLoading(false);
    }
}

function closeLearningMode() {
    stopAutoplay();
    learningModeOpen = false;
    byId("learning-mode-panel").classList.add("hidden");
    byId("open-learning-mode-btn").classList.remove("hidden");
}

/**
 * Turns the flat list of moves Java generated into a full sequence of
 * board snapshots, one per step: snapshots[0] is the starting position,
 * snapshots[k] is the board after the first k moves. This is pure data
 * replay (pop the disk off its source array, push it onto its
 * destination array) - it does not decide which disk moves where, Java
 * already decided that; this just lets the UI jump straight to any step
 * without re-sending every move.
 */
function buildLearningSnapshots(numberOfDisks, moves) {
    const pegs = { A: previewTowerArray(numberOfDisks), B: [], C: [] };
    const snapshots = [cloneLearningPegs(pegs)];

    moves.forEach(function (move) {
        const disk = pegs[move.fromPeg].pop();
        pegs[move.toPeg].push(disk);
        snapshots.push(cloneLearningPegs(pegs));
    });

    return snapshots;
}

function cloneLearningPegs(pegs) {
    return { A: pegs.A.slice(), B: pegs.B.slice(), C: pegs.C.slice() };
}

function renderLearningStep() {
    const snapshot = learningSnapshots[learningStep];

    ["A", "B", "C"].forEach(function (pegLetter) {
        const rod = byId("learning-peg-rod-" + pegLetter);
        rod.innerHTML = "";
        snapshot[pegLetter].forEach(function (diskSize) {
            const diskEl = document.createElement("div");
            diskEl.className = "disk disk-" + diskSize;
            diskEl.textContent = String(diskSize);
            rod.appendChild(diskEl);
        });
    });

    const totalSteps = learningMoves.length;
    byId("learning-step-counter").textContent = "Step " + learningStep + " of " + totalSteps;
    byId("learning-annotation").innerHTML = buildAnnotationHtml(learningStep, learningMoves);
    setLearningControlsEnabled();
}

/**
 * Builds the pedagogical explanation for the CURRENT step, derived only
 * from the real Java move sequence - never invented. "Has a larger disk
 * already moved?" is answered by scanning the moves Java already
 * returned, up to this point - a simple linear check, not a recursive
 * solver, and not a guess: it reads a fact directly out of Java's output.
 */
function buildAnnotationHtml(step, moves) {
    const numberOfDisks = moves.length > 0 ? Math.max.apply(null, moves.map(function (m) { return m.diskSize; })) : 0;

    if (step === 0) {
        return "<p><strong>Starting position.</strong> All " + numberOfDisks +
            " disks begin on Peg A, largest at the bottom. Press Next or Autoplay to begin.</p>";
    }

    const move = moves[step - 1];
    const isLargestDisk = move.diskSize === numberOfDisks;
    const biggerDiskAlreadyMoved = hasLargerDiskAlreadyMoved(moves, step - 1, move.diskSize);

    let subproblemNote;
    if (isLargestDisk) {
        subproblemNote = "This is the pivotal \"+1\" move in the recurrence T(n) = 2·T(n−1) + 1: " +
            "with all " + (numberOfDisks - 1) + " smaller disks already cleared out of the way, the largest " +
            "disk can finally move directly to Peg " + move.toPeg + ".";
    } else if (biggerDiskAlreadyMoved) {
        subproblemNote = "A larger disk has already reached its target, so this move is part of restacking " +
            "the smaller disks back on top of it - one of the T(n−1) moves in the SECOND half of the " +
            "recurrence (moving the smaller tower from the spare peg onto the target).";
    } else {
        subproblemNote = "This move is part of clearing the smaller disks out of the way first, so a larger " +
            "disk underneath them will be free to move - one of the T(n−1) moves in the FIRST half of " +
            "the recurrence (moving the smaller tower onto the spare peg).";
    }

    return "<p><strong>Step " + step + " of " + moves.length + ":</strong> Move Disk " + move.diskSize +
        " from Peg " + move.fromPeg + " to Peg " + move.toPeg + ".</p>" +
        "<pre class=\"stack-trace\">Peg " + move.fromPeg + ".pop()  -> Disk " + move.diskSize + "\nPeg " +
        move.toPeg + ".push(" + move.diskSize + ")</pre>" +
        "<p>" + subproblemNote + "</p>";
}

function hasLargerDiskAlreadyMoved(moves, uptoIndexExclusive, diskSize) {
    for (let i = 0; i < uptoIndexExclusive; i++) {
        if (moves[i].diskSize > diskSize) {
            return true;
        }
    }
    return false;
}

function learningGoToStep(newStep) {
    if (!learningModeOpen || learningSnapshots.length === 0) {
        return;
    }
    learningStep = Math.max(0, Math.min(learningSnapshots.length - 1, newStep));
    renderLearningStep();
}

function learningPrevious() {
    stopAutoplay();
    learningGoToStep(learningStep - 1);
}

function learningNext() {
    stopAutoplay();
    learningGoToStep(learningStep + 1);
}

function learningReset() {
    stopAutoplay();
    learningGoToStep(0);
}

/**
 * Starts automatic step-by-step playback. The `autoplayIntervalId !== null`
 * check is what "prevents multiple simultaneous autoplay intervals" -
 * clicking Autoplay again while it is already running does nothing,
 * rather than stacking a second interval on top of the first.
 */
function startAutoplay() {
    if (!learningModeOpen || autoplayIntervalId !== null || isChallengeOver()) {
        return;
    }
    if (learningStep >= learningSnapshots.length - 1) {
        learningGoToStep(0); // already finished - restart from the beginning
    }

    autoplayIntervalId = setInterval(function () {
        // Checked on every tick: if the challenge expires/completes or
        // learning mode is closed mid-playback, autoplay must stop
        // immediately rather than continuing to run moves no one can use.
        if (isChallengeOver() || !learningModeOpen) {
            stopAutoplay();
            return;
        }
        if (learningStep >= learningSnapshots.length - 1) {
            stopAutoplay();
            return;
        }
        learningGoToStep(learningStep + 1);
    }, AUTOPLAY_STEP_DELAY_MS);

    setLearningControlsEnabled();
}

/**
 * Pausing Learning Mode's autoplay NEVER touches timerIntervalId or
 * challengeDeadline - they are completely separate variables, driven by a
 * completely separate interval, so the 20-minute countdown keeps running
 * no matter what this function does.
 */
function stopAutoplay() {
    if (autoplayIntervalId !== null) {
        clearInterval(autoplayIntervalId);
        autoplayIntervalId = null;
    }
    setLearningControlsEnabled();
}

function setLearningControlsEnabled() {
    const allowed = !isChallengeOver();
    const hasSteps = learningSnapshots.length > 0;

    byId("open-learning-mode-btn").disabled = !allowed;
    byId("learning-prev-btn").disabled = !allowed || !hasSteps || learningStep === 0;
    byId("learning-next-btn").disabled = !allowed || !hasSteps || learningStep >= learningSnapshots.length - 1;
    byId("learning-autoplay-btn").disabled = !allowed || !hasSteps || autoplayIntervalId !== null;
    byId("learning-pause-btn").disabled = !allowed || autoplayIntervalId === null;
    byId("learning-reset-btn").disabled = !allowed || !hasSteps;
    byId("close-learning-mode-btn").disabled = !allowed;
}

/* =========================================================================
   Wiring up event listeners
   ========================================================================= */

byId("start-challenge-btn").addEventListener("click", startChallenge);
byId("hint-btn").addEventListener("click", requestHint);
byId("undo-btn").addEventListener("click", performUndo);
byId("restart-btn").addEventListener("click", performRestart);

document.querySelectorAll(".difficulty-btn").forEach(function (btn) {
    btn.addEventListener("click", function () {
        onDifficultyButtonClick(parseInt(btn.dataset.disks, 10));
    });
});

document.querySelectorAll(".peg:not(.peg-demo)").forEach(function (pegEl) {
    pegEl.addEventListener("click", function () {
        onPegActivated(pegEl.dataset.peg);
    });
    pegEl.addEventListener("keydown", function (event) {
        if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            onPegActivated(pegEl.dataset.peg);
        }
    });
});

byId("victory-play-again").addEventListener("click", function () {
    hideVictoryModal();
    if (isChallengeActive()) {
        performRestart();
    }
});

byId("victory-next-difficulty").addEventListener("click", function () {
    const nextDisks = parseInt(byId("victory-next-difficulty").dataset.nextDisks, 10);
    hideVictoryModal();
    if (isChallengeActive()) {
        pendingDifficulty = nextDisks;
        switchDifficulty(nextDisks);
    }
});

byId("victory-close").addEventListener("click", hideVictoryModal);

byId("open-learning-mode-btn").addEventListener("click", openLearningMode);
byId("close-learning-mode-btn").addEventListener("click", closeLearningMode);
byId("learning-prev-btn").addEventListener("click", learningPrevious);
byId("learning-next-btn").addEventListener("click", learningNext);
byId("learning-autoplay-btn").addEventListener("click", startAutoplay);
byId("learning-pause-btn").addEventListener("click", stopAutoplay);
byId("learning-reset-btn").addEventListener("click", learningReset);

byId("timeout-new-challenge-btn").addEventListener("click", startNewChallenge);
byId("challenge-complete-new-challenge-btn").addEventListener("click", startNewChallenge);

/* =========================================================================
   Light / dark theme toggle

   Purely cosmetic - never touches challengeState, currentState, or the
   timer. The chosen theme is remembered in localStorage so it survives a
   page reload, and defaults to dark (the original look) the first time a
   visitor opens the page.
   ========================================================================= */

const THEME_STORAGE_KEY = "hanoi-theme";

function applyTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    const toggleBtn = byId("theme-toggle-btn");
    // aria-checked models "is dark mode on" - a plain boolean a switch can
    // express accessibly, independent of the sun/moon icons either sighted
    // or screen-reader users rely on.
    toggleBtn.setAttribute("aria-checked", theme === "light" ? "false" : "true");
    toggleBtn.setAttribute(
        "aria-label",
        theme === "light" ? "Switch to dark theme" : "Switch to light theme"
    );
}

function toggleTheme() {
    const current = document.documentElement.getAttribute("data-theme") === "light" ? "light" : "dark";
    const next = current === "light" ? "dark" : "light";
    try {
        localStorage.setItem(THEME_STORAGE_KEY, next);
    } catch (storageError) {
        // Private browsing or storage disabled - the toggle still works
        // for this page view, it just won't be remembered next time.
    }
    applyTheme(next);
}

byId("theme-toggle-btn").addEventListener("click", toggleTheme);

(function initTheme() {
    let savedTheme = null;
    try {
        savedTheme = localStorage.getItem(THEME_STORAGE_KEY);
    } catch (storageError) {
        savedTheme = null;
    }
    applyTheme(savedTheme === "light" ? "light" : "dark");
})();

/* =========================================================================
   Development-only timer testing hook (NOT part of the production UI)

   There is no visible button or menu for this anywhere on the page - it
   is a plain JavaScript function attached to `window`, reachable only by
   opening the browser's DevTools console and calling it by name. That is
   intentional: the brief asks for a way to test the 5-minute warning, the
   1-minute warning, and timeout quickly, WITHOUT adding any control a
   normal player could stumble onto or any way to shorten a real 20-minute
   challenge in front of a player.

   Being console-only is NOT enough isolation by itself - anyone could
   still open DevTools on the real deployed site and call it. So this
   function is only ever DEFINED (it does not just silently refuse to run
   - it does not exist at all as a property of window) when the page is
   being served from a local development address. Once this project is
   deployed (Phase 7, a real Vercel domain), isDevelopmentHost() returns
   false and the entire `if` block below never executes, so
   window.__devSetRemainingSeconds is simply undefined in production -
   there is nothing for a curious player to find or call.

   Usage from the browser console, on a local dev server, once a
   challenge is active:
     __devSetRemainingSeconds(301)   // jump to just before the 5-min warning
     __devSetRemainingSeconds(61)    // jump to just before the 1-min warning
     __devSetRemainingSeconds(0)     // jump straight to timeout
   ========================================================================= */
function isDevelopmentHost() {
    var hostname = window.location.hostname;
    return hostname === "localhost" || hostname === "127.0.0.1";
}

if (isDevelopmentHost()) {
    window.__devSetRemainingSeconds = function (seconds) {
        if (challengeState !== "active") {
            return "No active challenge to adjust.";
        }
        challengeDeadline = Date.now() + Math.max(0, seconds) * 1000;
        tickChallengeTimer();
        return "Remaining time set to " + seconds + " seconds.";
    };
}

/* =========================================================================
   Initial render (before any challenge has been started)
   ========================================================================= */

minimumMoves = minimumMovesFor(pendingDifficulty);
updateDifficultyButtonStates();
renderBoard();
renderMetrics();
renderMoveHistory();
renderStackTrace();
setControlsEnabled(true);

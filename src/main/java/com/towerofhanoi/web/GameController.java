package com.towerofhanoi.web;

import com.towerofhanoi.dsa.GameBoard;
import com.towerofhanoi.dsa.GameEngine;
import com.towerofhanoi.dsa.HanoiSolver;
import com.towerofhanoi.dsa.Move;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * GameController is the ONLY bridge between the browser and our Java
 * DSA core (GameBoard, GameEngine, HanoiSolver, Move, in the
 * com.towerofhanoi.dsa package). Every method here does exactly three
 * things, in order:
 *   1. turns the incoming JSON into real DSA objects,
 *   2. asks GameEngine or HanoiSolver to do the actual work,
 *   3. turns the result back into JSON.
 * No Tower of Hanoi RULE (stack legality, recursion, counting
 * conventions) is implemented here - all of that already exists and
 * was already tested in Phases 1 and 2. This class only connects it to
 * HTTP.
 *
 * --- Why this backend is "stateless" ---
 * A simple desktop program could just keep ONE GameEngine object alive
 * in memory for as long as the program runs. A web server is different:
 * many different players could be using it at the same time, and this
 * project specifically avoids a database or any shared, server-side
 * "current game" memory (partly because the brief asks for that, and
 * partly because this app may run on Vercel, where a request can land
 * on a different, short-lived container each time with no memory
 * shared between them at all).
 *
 * So instead, EVERY request that acts on a game carries the player's
 * current game state as JSON (GameStateData) in its request body. Each
 * method below rebuilds a brand new GameEngine from that data, performs
 * exactly ONE action, and sends the new state back. The browser's job
 * is simply to remember the state it was last given and send it back
 * on the next request. Because the server never remembers anything
 * from one request to the next, there is no shared memory for two
 * different players' games to ever collide in.
 *
 * --- How victory is reported exactly once ---
 * Each mutating endpoint checks engine.isPuzzleSolved() BEFORE and
 * AFTER performing its one action, and sets justCompleted = true only
 * on the exact transition from "not solved" to "solved". Since that
 * comparison is recalculated fresh from the request's own state every
 * single time, simply re-sending the same (already solved) state again -
 * whether by accident, a retry, or polling - can never report the same
 * victory a second time: the "before" state would already show solved,
 * so the before/after comparison correctly stays false. Restarting or
 * switching difficulty always builds a fresh, unsolved board, so the
 * previous puzzle's completion (already reported once, on the request
 * that caused it) is never re-counted afterward.
 */
@RestController
@RequestMapping("/api/hanoi")
public class GameController {

    @PostMapping("/new")
    public GameResponse newGame(@RequestParam int numberOfDisks) {
        GameEngine engine = new GameEngine(numberOfDisks);
        return buildResponse(engine, true, "New " + numberOfDisks + "-disk puzzle started.", false, null);
    }

    @PostMapping("/move")
    public GameResponse move(@RequestParam char fromPeg, @RequestParam char toPeg,
                              @RequestBody GameStateData currentState) {
        GameEngine engine = currentState.toEngine();
        boolean wasSolvedBefore = engine.isPuzzleSolved();

        boolean moveAccepted = engine.makeMove(fromPeg, toPeg);
        String message = moveAccepted
                ? "Moved disk from Peg " + fromPeg + " to Peg " + toPeg + "."
                : describeWhyMoveWasRejected(engine, fromPeg, toPeg);

        boolean justCompleted = !wasSolvedBefore && engine.isPuzzleSolved();
        return buildResponse(engine, moveAccepted, message, justCompleted, null);
    }

    @PostMapping("/hint")
    public GameResponse hint(@RequestBody GameStateData currentState) {
        GameEngine engine = currentState.toEngine();
        Move hintMove = engine.getHint();

        String message = (hintMove == null) ? "The puzzle is already solved - no hint needed." : "Hint ready.";
        return buildResponse(engine, true, message, false, hintMove);
    }

    @PostMapping("/undo")
    public GameResponse undo(@RequestBody GameStateData currentState) {
        GameEngine engine = currentState.toEngine();
        boolean undone = engine.undoLastMove();

        String message = undone ? "Last move undone." : "There is no move to undo yet.";
        return buildResponse(engine, undone, message, false, null);
    }

    @PostMapping("/restart")
    public GameResponse restart(@RequestBody GameStateData currentState) {
        GameEngine engine = currentState.toEngine();
        engine.restartPuzzle();
        return buildResponse(engine, true, "Puzzle restarted.", false, null);
    }

    @PostMapping("/difficulty")
    public GameResponse switchDifficulty(@RequestParam int newNumberOfDisks,
                                          @RequestBody GameStateData currentState) {
        GameEngine engine = currentState.toEngine();
        engine.switchDifficulty(newNumberOfDisks);
        return buildResponse(engine, true, "Difficulty changed to " + newNumberOfDisks + " disks.", false, null);
    }

    /**
     * Returns the full, optimal move sequence for the Step-by-Step
     * Learning Mode. This does not depend on any player's state at
     * all, so it is a GET request with no body - just a plain lookup.
     */
    @GetMapping("/solution")
    public SolutionResponse solution(@RequestParam int numberOfDisks) {
        GameEngine.validateDifficulty(numberOfDisks);

        List<Move> fullSolution = HanoiSolver.solve(numberOfDisks, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);
        List<MoveData> moveDataList = new ArrayList<MoveData>();
        for (Move move : fullSolution) {
            moveDataList.add(new MoveData(move));
        }

        SolutionResponse response = new SolutionResponse();
        response.numberOfDisks = numberOfDisks;
        response.minimumMoves = HanoiSolver.minimumMoves(numberOfDisks);
        response.moves = moveDataList;
        return response;
    }

    /**
     * Every validation check in GameBoard and GameEngine (unsupported
     * disk count, duplicate disk, missing disk, disks stacked in the
     * wrong order, a negative move count, and so on) throws
     * IllegalArgumentException. This one method catches all of those,
     * for every endpoint in this controller, and turns them into a
     * proper HTTP 400 response with a clear message - instead of
     * repeating a try/catch block in every single method above.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidGameState(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new ErrorResponse(exception.getMessage()));
    }

    /**
     * Works out a clear, specific reason a move was rejected, by
     * checking the same conditions GameBoard.isMoveLegal() checks, in
     * the same order. (If fromPeg/toPeg were not valid peg letters at
     * all, GameEngine.makeMove() would already have thrown
     * IllegalArgumentException before this method is ever reached -
     * that case is handled by handleInvalidGameState() above instead.)
     */
    private String describeWhyMoveWasRejected(GameEngine engine, char fromPeg, char toPeg) {
        if (fromPeg == toPeg) {
            return "Peg " + fromPeg + " cannot be both the source and the destination.";
        }
        if (engine.getBoard().getPegContents(fromPeg).length == 0) {
            return "Peg " + fromPeg + " has no disks to move.";
        }
        return "A bigger disk cannot be placed on top of a smaller disk.";
    }

    /**
     * Builds the one shared response shape used by every action
     * endpoint, from whatever the engine looks like right now.
     */
    private GameResponse buildResponse(GameEngine engine, boolean actionSucceeded, String message,
                                        boolean justCompleted, Move hint) {
        GameResponse response = new GameResponse();
        response.state = GameStateData.fromEngine(engine);
        response.minimumMoves = engine.getMinimumMoves();
        response.puzzleSolved = engine.isPuzzleSolved();
        response.justCompleted = justCompleted;
        response.actionSucceeded = actionSucceeded;
        response.message = message;
        response.hint = (hint == null) ? null : new MoveData(hint);
        return response;
    }
}

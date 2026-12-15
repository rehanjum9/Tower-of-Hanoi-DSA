package com.towerofhanoi.dsa;

import java.util.ArrayList;
import java.util.List;

/**
 * GameEngine manages ONE Tower of Hanoi play session on top of a
 * GameBoard: making moves, undoing moves, restarting, switching
 * difficulty, keeping the move history, and detecting victory.
 *
 * GameBoard (Phase 1) only knows about a single puzzle's Stacks and
 * rules. GameEngine adds everything a real play SESSION needs on top of
 * that: remembering past moves so Undo and the on-screen history log
 * work, and knowing the difference between "this one puzzle" and "the
 * whole 20-minute challenge".
 *
 * --- Two move counts, on purpose ---
 * This class deliberately tracks TWO different numbers:
 *
 *   1. The CURRENT PUZZLE move count - how many moves the player has
 *      made on the puzzle that is on screen right now. This actually
 *      lives inside GameBoard (getValidMoveCount()), and it goes DOWN
 *      again when the player uses Undo, because an undone move no
 *      longer counts as part of solving this puzzle.
 *
 *   2. The CUMULATIVE valid move count - how many valid moves the
 *      player has made across the WHOLE challenge so far, including
 *      puzzles they have already restarted or finished. This lives
 *      here, in cumulativeValidMoves, and it NEVER goes down - not
 *      after Undo, not after Restart, not after switching difficulty -
 *      because none of those actions erase the fact that the player
 *      already made those moves during the challenge.
 *
 * Restart and difficulty switching only reset PUZZLE-SPECIFIC state
 * (the board, the move history, the victory flag). They never touch
 * cumulativeValidMoves. The 20-minute countdown itself, and
 * challenge-wide totals such as "puzzles completed" or "hints used",
 * belong to a later phase - this class only sets up the counting rules
 * that future phase will rely on.
 */
public class GameEngine {

    private GameBoard board;
    private List<Move> moveHistory;
    private int cumulativeValidMoves;
    private boolean victoryAlreadyRecorded;

    /**
     * Starts a brand new game session with a fresh board.
     *
     * @param numberOfDisks must be 3, 4, or 5
     */
    public GameEngine(int numberOfDisks) {
        validateDifficulty(numberOfDisks);
        this.board = new GameBoard(numberOfDisks);
        this.moveHistory = new ArrayList<Move>();
        this.cumulativeValidMoves = 0;
        this.victoryAlreadyRecorded = false;
    }

    /**
     * Rebuilds a game session from data that was sent back to us from
     * outside this class - most importantly, from a web browser talking
     * to a stateless REST API (see GameController in the web package
     * for the full explanation of why that is necessary).
     *
     * All the real validation work happens inside the GameBoard
     * constructor this calls: if the disk arrangement is not a legal
     * Tower of Hanoi state (duplicate disk, missing disk, wrong order,
     * and so on), it throws IllegalArgumentException, and this
     * constructor does not catch it - that is intentional, so whoever
     * is reconstructing the game (the web layer) can turn it into a
     * clear error response instead of silently accepting bad data.
     *
     * @param existingMoveHistory      the moves already made on this puzzle, oldest first
     * @param existingCumulativeMoves  the total valid moves made so far across the whole challenge
     */
    public GameEngine(int numberOfDisks, int[] pegAContents, int[] pegBContents, int[] pegCContents,
                       List<Move> existingMoveHistory, int existingCumulativeMoves) {
        validateDifficulty(numberOfDisks);
        if (existingCumulativeMoves < 0) {
            throw new IllegalArgumentException("Cumulative move count cannot be negative.");
        }

        this.board = new GameBoard(numberOfDisks, pegAContents, pegBContents, pegCContents);
        this.moveHistory = new ArrayList<Move>(existingMoveHistory);
        this.cumulativeValidMoves = existingCumulativeMoves;

        // Each request builds a brand new GameEngine, so there is no
        // long-lived "have we already told the player they won?" flag
        // to restore here. The web layer works this out itself, by
        // comparing whether the puzzle was solved before versus after
        // the one action this request performs - see GameController.
        this.victoryAlreadyRecorded = false;
    }

    /**
     * Checks that numberOfDisks is one of the three supported
     * difficulties. Public and static so other layers (such as the web
     * layer's REST endpoints) can reuse this exact same check instead
     * of duplicating the list of valid disk counts somewhere else.
     */
    public static void validateDifficulty(int numberOfDisks) {
        if (numberOfDisks != 3 && numberOfDisks != 4 && numberOfDisks != 5) {
            throw new IllegalArgumentException(
                    "Difficulty must be 3, 4, or 5 disks, but got " + numberOfDisks + ".");
        }
    }

    /**
     * Attempts to move the top disk from fromPeg to toPeg.
     *
     * On success: the move is appended to the history log, the puzzle
     * move count goes up (inside GameBoard), and the cumulative challenge
     * move count goes up too.
     *
     * On failure: nothing changes anywhere. GameBoard already guarantees
     * the board and its own counter stay untouched, and because the
     * failed attempt is never added to moveHistory, there is nothing for
     * Undo to accidentally reverse later - invalid attempts leave no
     * trace at all.
     *
     * @return true if the move happened, false if it was illegal
     */
    public boolean makeMove(char fromPeg, char toPeg) {
        boolean moveSucceeded = board.moveDisk(fromPeg, toPeg);
        if (!moveSucceeded) {
            return false;
        }

        // The disk that just moved is now sitting on top of toPeg - that
        // is the simplest way to know which disk size to record, without
        // needing GameBoard.moveDisk() to hand back extra information.
        int[] destinationPegContents = board.getPegContents(toPeg);
        int movedDiskSize = destinationPegContents[destinationPegContents.length - 1];

        moveHistory.add(new Move(movedDiskSize, fromPeg, toPeg));
        cumulativeValidMoves++;
        return true;
    }

    /**
     * Reverses the most recent move the player made, if there is one.
     * Safe to call even when there is nothing to undo.
     *
     * @return true if a move was undone, false if the history was already empty
     */
    public boolean undoLastMove() {
        if (moveHistory.isEmpty()) {
            return false; // nothing to undo - handled safely, no exception thrown
        }

        // Move history behaves like a Stack here: the LAST move added is
        // the FIRST one undone. We remove it from the end of the list,
        // which is exactly the same idea as DiskStack's pop().
        Move lastMove = moveHistory.remove(moveHistory.size() - 1);
        board.undoLastMove(lastMove.getFromPeg(), lastMove.getToPeg());

        // Undoing can turn a solved puzzle back into an unsolved one, so
        // allow victory to be detected again if the player re-solves it.
        victoryAlreadyRecorded = false;
        return true;
    }

    /**
     * Puts all disks back on Peg A and clears this puzzle's move history.
     * The number of disks stays the same. Cumulative challenge statistics
     * are left untouched on purpose - see the class comment above.
     */
    public void restartPuzzle() {
        int numberOfDisks = board.getNumberOfDisks();
        this.board = new GameBoard(numberOfDisks);
        this.moveHistory = new ArrayList<Move>();
        this.victoryAlreadyRecorded = false;
    }

    /**
     * Starts a brand new puzzle at a different difficulty. Just like
     * restartPuzzle(), this only resets puzzle-specific state - the
     * cumulative challenge move count keeps its value exactly as it was.
     *
     * @param newNumberOfDisks must be 3, 4, or 5
     */
    public void switchDifficulty(int newNumberOfDisks) {
        validateDifficulty(newNumberOfDisks);
        this.board = new GameBoard(newNumberOfDisks);
        this.moveHistory = new ArrayList<Move>();
        this.victoryAlreadyRecorded = false;
    }

    /**
     * Works out the best next move from the board's CURRENT state, using
     * the recursive algorithm in HanoiSolver. This method only returns a
     * suggestion - it never plays the move itself. The player (or the
     * UI, in a later phase) decides whether to actually use the hint.
     *
     * @return the suggested Move, or null if the puzzle is already solved
     */
    public Move getHint() {
        char[] diskLocations = board.getDiskLocations();
        return HanoiSolver.findOptimalHint(board.getNumberOfDisks(), diskLocations, GameBoard.PEG_C);
    }

    /**
     * Checks for victory, but only reports true the FIRST time it is
     * called after the puzzle becomes solved. This stops future
     * challenge-statistics code (added in a later phase) from counting
     * the same completed puzzle twice if it happens to check more than once.
     */
    public boolean hasJustWonPuzzle() {
        if (board.isSolved() && !victoryAlreadyRecorded) {
            victoryAlreadyRecorded = true;
            return true;
        }
        return false;
    }

    /**
     * Plain, repeatable check for whether the puzzle is currently solved -
     * unlike hasJustWonPuzzle(), calling this again and again never
     * changes anything.
     */
    public boolean isPuzzleSolved() {
        return board.isSolved();
    }

    public int getCurrentPuzzleMoveCount() {
        return board.getValidMoveCount();
    }

    public int getCumulativeValidMoves() {
        return cumulativeValidMoves;
    }

    /**
     * The mathematical minimum number of moves for the CURRENT difficulty,
     * recalculated fresh every time from 2^n - 1. Used by the victory
     * screen to compare the player's move count against the ideal.
     */
    public int getMinimumMoves() {
        return HanoiSolver.minimumMoves(board.getNumberOfDisks());
    }

    public int getNumberOfDisks() {
        return board.getNumberOfDisks();
    }

    /**
     * Returns a copy of the move history, oldest move first, for
     * displaying the sequential "Move 1, Move 2, ..." log in the UI.
     * The move number shown to the player is simply "position in this
     * list + 1" - we do not store a separate move-number field on Move,
     * since it would only duplicate information this list already holds.
     *
     * A copy is returned (not the real internal list) so that nothing
     * outside this class can accidentally change the recorded history.
     */
    public List<Move> getMoveHistory() {
        return new ArrayList<Move>(moveHistory);
    }

    public GameBoard getBoard() {
        return board;
    }
}

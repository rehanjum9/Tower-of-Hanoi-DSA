package com.towerofhanoi.dsa;

import java.util.List;

/**
 * Tests for GameEngine: Undo, Restart, difficulty switching, move
 * history, victory detection, and the puzzle-vs-challenge counting
 * conventions described in the GameEngine class comment.
 */
public class GameEngineTest {

    public static void runAll() {
        System.out.println("GameEngineTest:");

        testUndoAfterOneMove();
        testUndoAfterMultipleMoves();
        testUndoWithEmptyHistoryIsSafe();
        testInvalidMoveIsNeverRecordedAndCannotBeUndone();
        testRepeatedUndoReturnsToTheStart();
        testRestartClearsPuzzleStateButKeepsDifficultyAndCumulativeMoves();
        testDifficultySwitchResetsPuzzleButKeepsCumulativeMoves();
        testDifficultySwitchRecalculatesMinimumMoves();
        testInvalidDifficultyIsRejected();
        testMoveHistoryStaysConsistentAfterUndo();
        testVictoryDetectedOnlyOnce();
        testHintAfterVictoryIsNull();
        testCumulativeMovesNeverDecreaseAfterUndo();
    }

    private static void testUndoAfterOneMove() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C);

        boolean undone = engine.undoLastMove();

        TestHarness.check("undo after one move reports success", undone);
        TestHarness.check("undo after one move restores the puzzle move count to 0",
                engine.getCurrentPuzzleMoveCount() == 0);
        TestHarness.check("undo after one move empties the move history",
                engine.getMoveHistory().isEmpty());
        TestHarness.check("undo after one move puts the disk back on Peg A",
                engine.getBoard().getPegContents(GameBoard.PEG_A).length == 3);
    }

    private static void testUndoAfterMultipleMoves() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1 -> C
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B); // disk 2 -> B
        engine.makeMove(GameBoard.PEG_C, GameBoard.PEG_B); // disk 1 -> B

        engine.undoLastMove(); // should reverse disk 1: B -> C

        TestHarness.check("undo after three moves leaves exactly two moves recorded",
                engine.getMoveHistory().size() == 2);
        TestHarness.check("undo after three moves leaves the puzzle move count at 2",
                engine.getCurrentPuzzleMoveCount() == 2);
        TestHarness.check("undo correctly reversed the LAST move only (disk 1 back on Peg C)",
                engine.getBoard().getPegContents(GameBoard.PEG_C)[0] == 1);
    }

    private static void testUndoWithEmptyHistoryIsSafe() {
        GameEngine engine = new GameEngine(3);
        boolean undone = engine.undoLastMove();
        TestHarness.check("undo with no moves made returns false instead of throwing", !undone);
        TestHarness.check("puzzle move count is still 0 after a no-op undo", engine.getCurrentPuzzleMoveCount() == 0);
    }

    private static void testInvalidMoveIsNeverRecordedAndCannotBeUndone() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1 -> C (valid)
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B); // disk 2 -> B (valid)

        boolean illegalMoveResult = engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C); // disk 3 onto disk 1: illegal
        TestHarness.check("an illegal move through GameEngine is rejected", !illegalMoveResult);
        TestHarness.check("an illegal move is not added to the move history", engine.getMoveHistory().size() == 2);

        // Undo now should reverse the last VALID move (disk 2: A -> B), not the
        // rejected attempt, since the rejected attempt was never recorded.
        engine.undoLastMove();
        TestHarness.check("undo after an illegal attempt reverses the last valid move, not the illegal one",
                engine.getBoard().getPegContents(GameBoard.PEG_A).length == 2);
        TestHarness.check("move history has exactly 1 entry after that undo", engine.getMoveHistory().size() == 1);
    }

    private static void testRepeatedUndoReturnsToTheStart() {
        GameEngine engine = new GameEngine(3);
        List<Move> fullSolution = HanoiSolver.solve(3, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);
        for (Move move : fullSolution) {
            engine.makeMove(move.getFromPeg(), move.getToPeg());
        }
        TestHarness.check("puzzle is solved after playing the full optimal solution", engine.isPuzzleSolved());

        for (int i = 0; i < fullSolution.size(); i++) {
            engine.undoLastMove();
        }

        TestHarness.check("undoing every move returns the puzzle move count to 0", engine.getCurrentPuzzleMoveCount() == 0);
        TestHarness.check("undoing every move empties the move history", engine.getMoveHistory().isEmpty());
        TestHarness.check("undoing every move restores all disks to Peg A",
                engine.getBoard().getPegContents(GameBoard.PEG_A).length == 3);
        TestHarness.check("one extra undo beyond the start is still safe", !engine.undoLastMove());
    }

    private static void testRestartClearsPuzzleStateButKeepsDifficultyAndCumulativeMoves() {
        GameEngine engine = new GameEngine(4);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B);
        int cumulativeBeforeRestart = engine.getCumulativeValidMoves();

        engine.restartPuzzle();

        TestHarness.check("restart keeps the same number of disks", engine.getNumberOfDisks() == 4);
        TestHarness.check("restart resets the puzzle move count to 0", engine.getCurrentPuzzleMoveCount() == 0);
        TestHarness.check("restart clears the move history", engine.getMoveHistory().isEmpty());
        TestHarness.check("restart puts every disk back on Peg A",
                engine.getBoard().getPegContents(GameBoard.PEG_A).length == 4);
        TestHarness.check("restart does NOT reduce the cumulative challenge move count",
                engine.getCumulativeValidMoves() == cumulativeBeforeRestart);
    }

    private static void testDifficultySwitchResetsPuzzleButKeepsCumulativeMoves() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C);
        int cumulativeBeforeSwitch = engine.getCumulativeValidMoves();

        engine.switchDifficulty(5);

        TestHarness.check("switching difficulty updates the number of disks", engine.getNumberOfDisks() == 5);
        TestHarness.check("switching difficulty resets the puzzle move count", engine.getCurrentPuzzleMoveCount() == 0);
        TestHarness.check("switching difficulty clears the move history", engine.getMoveHistory().isEmpty());
        TestHarness.check("switching difficulty does NOT reduce the cumulative challenge move count",
                engine.getCumulativeValidMoves() == cumulativeBeforeSwitch);
    }

    private static void testDifficultySwitchRecalculatesMinimumMoves() {
        GameEngine engine = new GameEngine(3);
        TestHarness.check("minimum moves for 3 disks is 7", engine.getMinimumMoves() == 7);

        engine.switchDifficulty(4);
        TestHarness.check("minimum moves for 4 disks is 15", engine.getMinimumMoves() == 15);

        engine.switchDifficulty(5);
        TestHarness.check("minimum moves for 5 disks is 31", engine.getMinimumMoves() == 31);
    }

    private static void testInvalidDifficultyIsRejected() {
        boolean exceptionOnConstruction = false;
        try {
            new GameEngine(2);
        } catch (IllegalArgumentException expected) {
            exceptionOnConstruction = true;
        }
        TestHarness.check("creating a GameEngine with an unsupported disk count is rejected", exceptionOnConstruction);

        GameEngine engine = new GameEngine(3);
        boolean exceptionOnSwitch = false;
        try {
            engine.switchDifficulty(6);
        } catch (IllegalArgumentException expected) {
            exceptionOnSwitch = true;
        }
        TestHarness.check("switching to an unsupported disk count is rejected", exceptionOnSwitch);
        TestHarness.check("a rejected difficulty switch leaves the engine on the previous difficulty",
                engine.getNumberOfDisks() == 3);
    }

    private static void testMoveHistoryStaysConsistentAfterUndo() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C); // move 1: disk 1, A -> C
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B); // move 2: disk 2, A -> B
        engine.undoLastMove();                             // removes move 2
        engine.makeMove(GameBoard.PEG_C, GameBoard.PEG_B); // move 2 (new): disk 1, C -> B

        List<Move> history = engine.getMoveHistory();
        TestHarness.check("history has exactly 2 entries after undo + a new move", history.size() == 2);
        TestHarness.check("history entry 1 is still the original first move",
                history.get(0).getDiskSize() == 1 && history.get(0).getFromPeg() == 'A' && history.get(0).getToPeg() == 'C');
        TestHarness.check("history entry 2 is the NEW move, not the undone one",
                history.get(1).getDiskSize() == 1 && history.get(1).getFromPeg() == 'C' && history.get(1).getToPeg() == 'B');
    }

    private static void testVictoryDetectedOnlyOnce() {
        GameEngine engine = new GameEngine(3);
        List<Move> fullSolution = HanoiSolver.solve(3, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);
        for (Move move : fullSolution) {
            engine.makeMove(move.getFromPeg(), move.getToPeg());
        }

        TestHarness.check("hasJustWonPuzzle is true the first time the puzzle becomes solved", engine.hasJustWonPuzzle());
        TestHarness.check("hasJustWonPuzzle is false on a second check (no duplicate completion)", !engine.hasJustWonPuzzle());
        TestHarness.check("hasJustWonPuzzle is false on a third check as well", !engine.hasJustWonPuzzle());
        TestHarness.check("isPuzzleSolved keeps reporting true regardless", engine.isPuzzleSolved());
        TestHarness.check("the player matched the mathematical minimum move count",
                engine.getCurrentPuzzleMoveCount() == engine.getMinimumMoves());

        // Undo should allow victory to be detected again if the player re-solves it.
        engine.undoLastMove();
        TestHarness.check("undoing the winning move un-solves the puzzle", !engine.isPuzzleSolved());
        engine.makeMove(fullSolution.get(fullSolution.size() - 1).getFromPeg(), fullSolution.get(fullSolution.size() - 1).getToPeg());
        TestHarness.check("hasJustWonPuzzle fires again after re-solving following an undo", engine.hasJustWonPuzzle());
    }

    private static void testHintAfterVictoryIsNull() {
        GameEngine engine = new GameEngine(3);
        List<Move> fullSolution = HanoiSolver.solve(3, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);
        for (Move move : fullSolution) {
            engine.makeMove(move.getFromPeg(), move.getToPeg());
        }

        Move hint = engine.getHint();
        TestHarness.check("requesting a hint after the puzzle is solved returns null, not an error", hint == null);
    }

    private static void testCumulativeMovesNeverDecreaseAfterUndo() {
        GameEngine engine = new GameEngine(3);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_C);
        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B);
        TestHarness.check("cumulative moves equal 2 after two valid moves", engine.getCumulativeValidMoves() == 2);

        engine.undoLastMove();
        TestHarness.check("cumulative moves still equal 2 after an undo (they never go down)",
                engine.getCumulativeValidMoves() == 2);
        TestHarness.check("the current puzzle move count DID go down after the undo",
                engine.getCurrentPuzzleMoveCount() == 1);

        engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_B); // one more valid move
        TestHarness.check("cumulative moves increase to 3 after another valid move",
                engine.getCumulativeValidMoves() == 3);

        boolean illegalAttempt = engine.makeMove(GameBoard.PEG_A, GameBoard.PEG_A); // same peg: always illegal
        TestHarness.check("the illegal attempt was indeed rejected", !illegalAttempt);
        TestHarness.check("an illegal attempt never increases the cumulative move count",
                engine.getCumulativeValidMoves() == 3);
    }
}

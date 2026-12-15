package com.towerofhanoi.dsa;

import java.util.List;

/**
 * Tests for HanoiSolver: the minimum-moves formula and the recursive
 * optimal solution generator.
 *
 * The most important test here is testSolveProducesAFullyLegalSolution,
 * which does not just check numbers - it actually REPLAYS every move the
 * recursive solver generates through a real GameBoard (built from the
 * Stack ADT) and confirms every single move is accepted as legal and
 * the puzzle ends up solved. This proves the recursive algorithm and
 * the Stack-based rule engine agree with each other.
 */
public class HanoiSolverTest {

    public static void runAll() {
        System.out.println("HanoiSolverTest:");

        testMinimumMovesFormula();
        testSolveProducesTheCorrectNumberOfMoves();
        testSolveMatchesTheKnown3DiskSolution();
        testSolveProducesAFullyLegalSolution();
    }

    private static void testMinimumMovesFormula() {
        TestHarness.check("minimumMoves(1) == 1 (2^1 - 1)", HanoiSolver.minimumMoves(1) == 1);
        TestHarness.check("minimumMoves(3) == 7 (2^3 - 1)", HanoiSolver.minimumMoves(3) == 7);
        TestHarness.check("minimumMoves(4) == 15 (2^4 - 1)", HanoiSolver.minimumMoves(4) == 15);
        TestHarness.check("minimumMoves(5) == 31 (2^5 - 1)", HanoiSolver.minimumMoves(5) == 31);
    }

    private static void testSolveProducesTheCorrectNumberOfMoves() {
        for (int disks = 1; disks <= 5; disks++) {
            List<Move> moves = HanoiSolver.solve(disks, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);
            TestHarness.check("solve() for " + disks + " disk(s) returns exactly " + HanoiSolver.minimumMoves(disks) + " moves",
                    moves.size() == HanoiSolver.minimumMoves(disks));
        }
    }

    private static void testSolveMatchesTheKnown3DiskSolution() {
        List<Move> moves = HanoiSolver.solve(3, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);

        // This is the exact 7-step sequence listed in the assignment brief
        // for the 3-disk "Optimal 7-Step Solution Display".
        TestHarness.check("move 1 is Disk 1: A -> C", matches(moves.get(0), 1, 'A', 'C'));
        TestHarness.check("move 2 is Disk 2: A -> B", matches(moves.get(1), 2, 'A', 'B'));
        TestHarness.check("move 3 is Disk 1: C -> B", matches(moves.get(2), 1, 'C', 'B'));
        TestHarness.check("move 4 is Disk 3: A -> C", matches(moves.get(3), 3, 'A', 'C'));
        TestHarness.check("move 5 is Disk 1: B -> A", matches(moves.get(4), 1, 'B', 'A'));
        TestHarness.check("move 6 is Disk 2: B -> C", matches(moves.get(5), 2, 'B', 'C'));
        TestHarness.check("move 7 is Disk 1: A -> C", matches(moves.get(6), 1, 'A', 'C'));
    }

    private static boolean matches(Move move, int expectedDisk, char expectedFrom, char expectedTo) {
        return move.getDiskSize() == expectedDisk && move.getFromPeg() == expectedFrom && move.getToPeg() == expectedTo;
    }

    private static void testSolveProducesAFullyLegalSolution() {
        for (int disks = 1; disks <= 5; disks++) {
            GameBoard board = new GameBoard(disks);
            List<Move> moves = HanoiSolver.solve(disks, GameBoard.PEG_A, GameBoard.PEG_C, GameBoard.PEG_B);

            boolean everyMoveWasLegal = true;
            for (Move move : moves) {
                boolean moveSucceeded = board.moveDisk(move.getFromPeg(), move.getToPeg());
                if (!moveSucceeded) {
                    everyMoveWasLegal = false;
                }
            }

            TestHarness.check(disks + "-disk solution: every generated move was accepted as legal by GameBoard",
                    everyMoveWasLegal);
            TestHarness.check(disks + "-disk solution: board is solved after replaying every move", board.isSolved());
            TestHarness.check(disks + "-disk solution: move counter equals the minimum-moves formula",
                    board.getValidMoveCount() == HanoiSolver.minimumMoves(disks));
        }
    }
}

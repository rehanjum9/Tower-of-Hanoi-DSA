package com.towerofhanoi.dsa;

/**
 * Tests for GameBoard: Tower of Hanoi move validation and LIFO rule
 * enforcement built on top of DiskStack.
 */
public class GameBoardTest {

    public static void runAll() {
        System.out.println("GameBoardTest:");

        testInitialStateHasAllDisksOnPegA();
        testLegalMoveFromEmptyPegIsRejected();
        testLegalMoveOntoSmallerDiskIsRejected();
        testMovingSameDiskTwicePegIsRejected();
        testValidMoveSucceedsAndIncrementsCounter();
        testIllegalMoveDoesNotIncrementCounter();
        testIsSolvedDetection();
        testReconstructedBoardAcceptsLegalState();
        testReconstructedBoardRejectsOutOfOrderPeg();
        testReconstructedBoardRejectsMissingDisk();
        testReconstructedBoardRejectsDuplicateDisk();
        testReconstructedBoardRejectsOutOfRangeDiskSize();
        testUndoLastMoveReversesStackChangeAndCounter();
        testGetDiskLocationsReflectsCurrentBoard();
    }

    private static void testInitialStateHasAllDisksOnPegA() {
        GameBoard board = new GameBoard(3);
        int[] pegA = board.getPegContents(GameBoard.PEG_A);
        TestHarness.check("Peg A starts with all 3 disks", pegA.length == 3);
        TestHarness.check("Peg A's bottom disk is the biggest (3)", pegA[0] == 3);
        TestHarness.check("Peg A's top disk is the smallest (1)", pegA[2] == 1);
        TestHarness.check("Peg B starts empty", board.getPegContents(GameBoard.PEG_B).length == 0);
        TestHarness.check("Peg C starts empty", board.getPegContents(GameBoard.PEG_C).length == 0);
        TestHarness.check("move counter starts at 0", board.getValidMoveCount() == 0);
    }

    private static void testLegalMoveFromEmptyPegIsRejected() {
        GameBoard board = new GameBoard(3);
        boolean legal = board.isMoveLegal(GameBoard.PEG_B, GameBoard.PEG_C);
        TestHarness.check("moving from an empty peg is reported as illegal", !legal);
    }

    private static void testLegalMoveOntoSmallerDiskIsRejected() {
        GameBoard board = new GameBoard(3);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1 -> C
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_B); // disk 2 -> B
        // Now try to put disk 3 (on top of A) onto disk 1 (on C) - illegal: bigger on smaller
        boolean legal = board.isMoveLegal(GameBoard.PEG_A, GameBoard.PEG_C);
        TestHarness.check("placing a bigger disk onto a smaller disk is illegal", !legal);
    }

    private static void testMovingSameDiskTwicePegIsRejected() {
        GameBoard board = new GameBoard(3);
        boolean legal = board.isMoveLegal(GameBoard.PEG_A, GameBoard.PEG_A);
        TestHarness.check("moving a peg onto itself is illegal", !legal);
    }

    private static void testValidMoveSucceedsAndIncrementsCounter() {
        GameBoard board = new GameBoard(3);
        boolean moveResult = board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C);
        TestHarness.check("a legal move returns true", moveResult);
        TestHarness.check("move counter increments after a legal move", board.getValidMoveCount() == 1);
        TestHarness.check("the moved disk now sits on Peg C", board.getPegContents(GameBoard.PEG_C)[0] == 1);
        TestHarness.check("Peg A lost its top disk", board.getPegContents(GameBoard.PEG_A).length == 2);
    }

    private static void testIllegalMoveDoesNotIncrementCounter() {
        GameBoard board = new GameBoard(3);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1 -> C (valid, counter = 1)
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_B); // disk 2 -> B (valid, counter = 2)

        boolean illegalMoveResult = board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C); // disk 3 onto disk 1: illegal
        TestHarness.check("an illegal move returns false", !illegalMoveResult);
        TestHarness.check("move counter is unchanged after an illegal move", board.getValidMoveCount() == 2);
        TestHarness.check("Peg A still has its disk after a rejected move", board.getPegContents(GameBoard.PEG_A).length == 1);
    }

    private static void testIsSolvedDetection() {
        GameBoard board = new GameBoard(3);
        TestHarness.check("a fresh board is not solved", !board.isSolved());

        // Classic 7-move optimal solution for 3 disks, A -> C using B as spare.
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_B);
        board.moveDisk(GameBoard.PEG_C, GameBoard.PEG_B);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C);
        board.moveDisk(GameBoard.PEG_B, GameBoard.PEG_A);
        board.moveDisk(GameBoard.PEG_B, GameBoard.PEG_C);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C);

        TestHarness.check("board is solved after the 7 optimal moves", board.isSolved());
        TestHarness.check("exactly 7 valid moves were counted", board.getValidMoveCount() == 7);
    }

    private static void testReconstructedBoardAcceptsLegalState() {
        int[] pegA = {3};
        int[] pegB = {2};
        int[] pegC = {1};
        GameBoard board = new GameBoard(3, pegA, pegB, pegC);
        TestHarness.check("a legal reconstructed state is accepted", board.getPegContents(GameBoard.PEG_A)[0] == 3);
        TestHarness.check("reconstructed board blocks an illegal move (B's disk 2 onto C's disk 1)",
                !board.isMoveLegal(GameBoard.PEG_B, GameBoard.PEG_C));
        TestHarness.check("reconstructed board allows a legal move (C's disk 1 onto B's disk 2)",
                board.isMoveLegal(GameBoard.PEG_C, GameBoard.PEG_B));
    }

    private static void testReconstructedBoardRejectsOutOfOrderPeg() {
        int[] pegA = {1, 3}; // illegal: disk 1 (smaller) below disk 3 (bigger)
        int[] pegB = {};
        int[] pegC = {2};
        boolean exceptionWasThrown = false;
        try {
            new GameBoard(3, pegA, pegB, pegC);
        } catch (IllegalArgumentException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("a peg with a smaller disk under a bigger disk is rejected", exceptionWasThrown);
    }

    private static void testReconstructedBoardRejectsMissingDisk() {
        int[] pegA = {3};
        int[] pegB = {2};
        int[] pegC = {}; // disk 1 is missing entirely
        boolean exceptionWasThrown = false;
        try {
            new GameBoard(3, pegA, pegB, pegC);
        } catch (IllegalArgumentException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("a state that is missing a disk is rejected", exceptionWasThrown);
    }

    private static void testReconstructedBoardRejectsDuplicateDisk() {
        int[] pegA = {3, 2}; // disk 2 appears here...
        int[] pegB = {2};    // ...and again here
        int[] pegC = {1};
        boolean exceptionWasThrown = false;
        try {
            new GameBoard(3, pegA, pegB, pegC);
        } catch (IllegalArgumentException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("a state with the same disk appearing twice is rejected", exceptionWasThrown);
    }

    private static void testReconstructedBoardRejectsOutOfRangeDiskSize() {
        int[] pegA = {3, 2};
        int[] pegB = {};
        int[] pegC = {7}; // disk 7 does not exist in a 3-disk game
        boolean exceptionWasThrown = false;
        try {
            new GameBoard(3, pegA, pegB, pegC);
        } catch (IllegalArgumentException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("a disk size outside 1..numberOfDisks is rejected", exceptionWasThrown);
    }

    private static void testUndoLastMoveReversesStackChangeAndCounter() {
        GameBoard board = new GameBoard(3);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1: A -> C, counter = 1

        board.undoLastMove(GameBoard.PEG_A, GameBoard.PEG_C);

        TestHarness.check("undoLastMove puts the disk back on the original peg",
                board.getPegContents(GameBoard.PEG_A).length == 3);
        TestHarness.check("undoLastMove empties the peg the disk was removed from",
                board.getPegContents(GameBoard.PEG_C).length == 0);
        TestHarness.check("undoLastMove decreases the move counter", board.getValidMoveCount() == 0);
    }

    private static void testGetDiskLocationsReflectsCurrentBoard() {
        GameBoard board = new GameBoard(3);
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_C); // disk 1 -> C
        board.moveDisk(GameBoard.PEG_A, GameBoard.PEG_B); // disk 2 -> B

        char[] diskLocations = board.getDiskLocations();

        TestHarness.check("getDiskLocations reports disk 1 on Peg C", diskLocations[1] == 'C');
        TestHarness.check("getDiskLocations reports disk 2 on Peg B", diskLocations[2] == 'B');
        TestHarness.check("getDiskLocations reports disk 3 still on Peg A", diskLocations[3] == 'A');
    }
}

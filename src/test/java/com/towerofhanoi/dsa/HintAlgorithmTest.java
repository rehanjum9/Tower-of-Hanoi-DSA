package com.towerofhanoi.dsa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Tests for HanoiSolver.findOptimalHint() - the state-aware recursive
 * hint algorithm.
 *
 * The most important test here, testHintIsOptimalForEveryLegalState(),
 * does NOT just trust the recursive algorithm by itself. For EVERY
 * single one of the 3^n legal board configurations, it also works out
 * the TRUE shortest distance to the solved state using a completely
 * independent method: Breadth-First Search (BFS) over the graph of
 * legal states. BFS is used ONLY here, in test code, as an "answer key"
 * to check against - the production Hint button still uses the simple
 * recursive algorithm in HanoiSolver, exactly as requested, because
 * recursion (not graph search) is the learning objective of this
 * assignment.
 *
 * Why 3^n legal configurations, and not more? Every disk can
 * independently be on peg A, B, or C. Once you know WHICH disks sit on
 * a given peg, there is only one legal way to stack them (biggest at
 * the bottom), so every one of the 3^n combinations corresponds to
 * exactly one legal board state, and there are no other legal states.
 */
public class HintAlgorithmTest {

    public static void runAll() {
        System.out.println("HintAlgorithmTest:");

        testHintIsNullWhenAlreadySolved();
        testHintSuggestsTheFirstTextbookMoveFromTheStart();
        testHintNeverSuggestsAnIllegalMove(3);
        testHintNeverSuggestsAnIllegalMove(4);
        testHintNeverSuggestsAnIllegalMove(5);
        testHintIsOptimalForEveryLegalState(3);
        testHintIsOptimalForEveryLegalState(4);
        testHintIsOptimalForEveryLegalState(5);
    }

    private static void testHintIsNullWhenAlreadySolved() {
        int numberOfDisks = 3;
        // index 0 is unused; disks 1, 2, and 3 are all already on Peg C.
        char[] solvedState = {' ', 'C', 'C', 'C'};
        Move hint = HanoiSolver.findOptimalHint(numberOfDisks, solvedState, GameBoard.PEG_C);
        TestHarness.check("hint is null once every disk is already on the target peg", hint == null);
    }

    private static void testHintSuggestsTheFirstTextbookMoveFromTheStart() {
        GameBoard board = new GameBoard(3);
        Move hint = HanoiSolver.findOptimalHint(3, board.getDiskLocations(), GameBoard.PEG_C);
        TestHarness.check("first hint from the starting position is Disk 1: A -> C",
                hint.getDiskSize() == 1 && hint.getFromPeg() == 'A' && hint.getToPeg() == 'C');
    }

    /**
     * Walks through EVERY legal configuration for the given number of
     * disks and confirms the hint never recommends a move that GameBoard
     * itself would reject as illegal.
     */
    private static void testHintNeverSuggestsAnIllegalMove(int numberOfDisks) {
        int totalConfigurations = (int) Math.pow(3, numberOfDisks);
        char[] diskLocations = new char[numberOfDisks + 1];
        boolean everyHintWasLegal = true;

        for (int combination = 0; combination < totalConfigurations; combination++) {
            fillDiskLocationsFromCombinationNumber(diskLocations, numberOfDisks, combination);
            GameBoard board = buildBoardFromDiskLocations(numberOfDisks, diskLocations);

            Move hint = HanoiSolver.findOptimalHint(numberOfDisks, diskLocations, GameBoard.PEG_C);
            if (hint != null && !board.isMoveLegal(hint.getFromPeg(), hint.getToPeg())) {
                everyHintWasLegal = false;
                System.out.println("  ILLEGAL HINT for configuration " + new String(diskLocations, 1, numberOfDisks)
                        + " -> suggested " + hint);
            }
        }

        TestHarness.check(numberOfDisks + "-disk hint: never suggested an illegal move, across all "
                + totalConfigurations + " legal configurations", everyHintWasLegal);
    }

    /**
     * The main correctness proof: for every legal configuration, the
     * recursive hint - followed repeatedly, one move at a time - must
     * solve the puzzle in EXACTLY as many moves as BFS proves is the true
     * minimum from that configuration.
     */
    private static void testHintIsOptimalForEveryLegalState(int numberOfDisks) {
        int totalConfigurations = (int) Math.pow(3, numberOfDisks);
        char[] diskLocations = new char[numberOfDisks + 1];
        int mismatchCount = 0;

        for (int combination = 0; combination < totalConfigurations; combination++) {
            fillDiskLocationsFromCombinationNumber(diskLocations, numberOfDisks, combination);

            int bfsOptimalDistance = bfsShortestDistanceToSolved(numberOfDisks, diskLocations);
            int recursiveHintDistance = countMovesUntilSolvedUsingRecursiveHint(numberOfDisks, diskLocations);

            if (bfsOptimalDistance != recursiveHintDistance) {
                mismatchCount++;
                System.out.println("  MISMATCH for configuration " + new String(diskLocations, 1, numberOfDisks)
                        + " -> BFS says " + bfsOptimalDistance + " moves, recursive hint took " + recursiveHintDistance);
            }
        }

        TestHarness.check(numberOfDisks + "-disk hint matches the true BFS-optimal move count for all "
                + totalConfigurations + " legal configurations (0 mismatches)", mismatchCount == 0);
    }

    // ---------------------------------------------------------------
    // Helper methods below this line exist ONLY to support these tests.
    // None of this is part of the production game code.
    // ---------------------------------------------------------------

    /**
     * Treats "combination" as a base-3 number and uses its digits to
     * decide which peg (A, B, or C) each disk sits on. This generates
     * every one of the 3^numberOfDisks possible legal arrangements,
     * one at a time, without needing recursion.
     */
    private static void fillDiskLocationsFromCombinationNumber(char[] diskLocations, int numberOfDisks, int combination) {
        char[] pegLetters = {'A', 'B', 'C'};
        int remaining = combination;
        for (int disk = 1; disk <= numberOfDisks; disk++) {
            int pegIndex = remaining % 3;
            diskLocations[disk] = pegLetters[pegIndex];
            remaining = remaining / 3;
        }
    }

    private static GameBoard buildBoardFromDiskLocations(int numberOfDisks, char[] diskLocations) {
        int[] pegAContents = extractPegContentsInOrder(diskLocations, numberOfDisks, 'A');
        int[] pegBContents = extractPegContentsInOrder(diskLocations, numberOfDisks, 'B');
        int[] pegCContents = extractPegContentsInOrder(diskLocations, numberOfDisks, 'C');
        return new GameBoard(numberOfDisks, pegAContents, pegBContents, pegCContents);
    }

    /**
     * Collects every disk assigned to the given peg, largest disk first,
     * so the result is already in correct bottom-to-top Stack order.
     */
    private static int[] extractPegContentsInOrder(char[] diskLocations, int numberOfDisks, char pegLabel) {
        int countOnThisPeg = 0;
        for (int disk = 1; disk <= numberOfDisks; disk++) {
            if (diskLocations[disk] == pegLabel) {
                countOnThisPeg++;
            }
        }

        int[] pegContents = new int[countOnThisPeg];
        int nextIndex = 0;
        for (int disk = numberOfDisks; disk >= 1; disk--) {
            if (diskLocations[disk] == pegLabel) {
                pegContents[nextIndex] = disk;
                nextIndex++;
            }
        }
        return pegContents;
    }

    /**
     * Repeatedly asks the PRODUCTION recursive hint algorithm for the
     * next move and plays it on a throwaway board, counting moves until
     * the puzzle is solved. If the hint ever recommended an illegal
     * move, moveDisk() would return false and this would loop forever -
     * a safety cap turns that into a clearly-failing move count instead.
     */
    private static int countMovesUntilSolvedUsingRecursiveHint(int numberOfDisks, char[] startingDiskLocations) {
        GameBoard board = buildBoardFromDiskLocations(numberOfDisks, startingDiskLocations);
        int movesPlayed = 0;
        int safetyLimit = 10000;

        while (!board.isSolved() && movesPlayed < safetyLimit) {
            char[] currentDiskLocations = board.getDiskLocations();
            Move hint = HanoiSolver.findOptimalHint(numberOfDisks, currentDiskLocations, GameBoard.PEG_C);
            if (hint == null) {
                break;
            }
            boolean played = board.moveDisk(hint.getFromPeg(), hint.getToPeg());
            if (!played) {
                return -1; // the hint suggested an illegal move - a clear failure signal
            }
            movesPlayed++;
        }
        return movesPlayed;
    }

    /**
     * Reference implementation used ONLY for testing: finds the true
     * shortest number of moves from startingDiskLocations to the fully
     * solved state, using Breadth-First Search over the graph of legal
     * board configurations. This is deliberately a completely different
     * technique from the production recursive hint, so it can act as an
     * independent "answer key" to check against.
     */
    private static int bfsShortestDistanceToSolved(int numberOfDisks, char[] startingDiskLocations) {
        String startKey = new String(startingDiskLocations, 1, numberOfDisks);
        String goalKey = buildGoalKey(numberOfDisks);

        if (startKey.equals(goalKey)) {
            return 0;
        }

        Queue<String> statesToVisit = new ArrayDeque<String>();
        Map<String, Integer> distanceFromStart = new HashMap<String, Integer>();
        Set<String> visited = new HashSet<String>();

        statesToVisit.add(startKey);
        visited.add(startKey);
        distanceFromStart.put(startKey, 0);

        while (!statesToVisit.isEmpty()) {
            String currentKey = statesToVisit.poll();
            int currentDistance = distanceFromStart.get(currentKey);

            for (String neighbourKey : getNeighbourKeys(currentKey, numberOfDisks)) {
                if (!visited.contains(neighbourKey)) {
                    visited.add(neighbourKey);
                    distanceFromStart.put(neighbourKey, currentDistance + 1);
                    if (neighbourKey.equals(goalKey)) {
                        return currentDistance + 1;
                    }
                    statesToVisit.add(neighbourKey);
                }
            }
        }

        throw new IllegalStateException("BFS could not reach the goal - this should never happen for a legal state.");
    }

    private static String buildGoalKey(int numberOfDisks) {
        char[] goal = new char[numberOfDisks];
        for (int i = 0; i < numberOfDisks; i++) {
            goal[i] = 'C';
        }
        return new String(goal);
    }

    /**
     * Given a state key (one character per disk, disk 1 first), returns
     * every state reachable by exactly one legal move.
     */
    private static List<String> getNeighbourKeys(String stateKey, int numberOfDisks) {
        List<String> neighbours = new ArrayList<String>();
        char[] pegLetters = {'A', 'B', 'C'};

        for (char fromPeg : pegLetters) {
            int topDiskOnFromPeg = findTopDisk(stateKey, numberOfDisks, fromPeg);
            if (topDiskOnFromPeg == 0) {
                continue; // nothing to move from an empty peg
            }
            for (char toPeg : pegLetters) {
                if (toPeg == fromPeg) {
                    continue;
                }
                int topDiskOnToPeg = findTopDisk(stateKey, numberOfDisks, toPeg);
                if (topDiskOnToPeg == 0 || topDiskOnToPeg > topDiskOnFromPeg) {
                    char[] newState = stateKey.toCharArray();
                    newState[topDiskOnFromPeg - 1] = toPeg; // disk d lives at index (d - 1)
                    neighbours.add(new String(newState));
                }
            }
        }
        return neighbours;
    }

    /**
     * The top disk of a peg is the SMALLEST disk number currently on it,
     * since smaller disks always sit above bigger ones in a legal Stack.
     * Returns 0 if the peg currently has no disks.
     */
    private static int findTopDisk(String stateKey, int numberOfDisks, char pegLabel) {
        for (int disk = 1; disk <= numberOfDisks; disk++) {
            if (stateKey.charAt(disk - 1) == pegLabel) {
                return disk;
            }
        }
        return 0;
    }
}

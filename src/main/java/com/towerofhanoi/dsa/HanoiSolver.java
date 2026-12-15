package com.towerofhanoi.dsa;

import java.util.ArrayList;
import java.util.List;

/**
 * HanoiSolver contains the classic RECURSIVE algorithm for solving the
 * Tower of Hanoi puzzle optimally, plus the formula for the minimum
 * possible number of moves.
 *
 * --- The recurrence relation ---
 * Let T(n) be the minimum number of moves needed to move n disks from
 * one peg to another. To move n disks, we must:
 *   1. Move the top (n - 1) disks out of the way, onto the spare peg: T(n-1) moves
 *   2. Move the single largest remaining disk to the target peg:        1 move
 *   3. Move the (n - 1) disks from the spare peg onto the target peg:  T(n-1) moves
 * So:  T(n) = 2 * T(n-1) + 1,  with base case T(1) = 1.
 *
 * Solving this recurrence gives the closed-form formula:  T(n) = 2^n - 1.
 *
 * --- Complexity ---
 * Time complexity:  O(2^n). Each call to generateMoves(n) makes two
 *   recursive calls to generateMoves(n-1), so the number of calls
 *   doubles every time n grows by one - this is exactly what the
 *   recurrence T(n) = 2T(n-1) + 1 describes.
 * Space complexity: O(n). Even though there are many calls overall,
 *   only ONE chain of calls is "open" on the call stack at any instant
 *   (go all the way down before coming back up), so the call stack
 *   never holds more than n frames at once.
 */
public class HanoiSolver {

    /**
     * Returns the minimum number of moves required to solve the puzzle
     * for the given number of disks, using the closed-form formula 2^n - 1.
     */
    public static int minimumMoves(int numberOfDisks) {
        return (int) Math.pow(2, numberOfDisks) - 1;
    }

    /**
     * Returns the complete, optimal, ordered list of moves that solves
     * the puzzle: moving every disk from fromPeg to toPeg, using sparePeg
     * as temporary storage along the way.
     *
     * @param numberOfDisks how many disks to solve for
     * @param fromPeg       the peg all disks start on
     * @param toPeg         the peg all disks must end on
     * @param sparePeg      the remaining, temporary peg
     * @return the ordered list of Moves; its size always equals minimumMoves(numberOfDisks)
     */
    public static List<Move> solve(int numberOfDisks, char fromPeg, char toPeg, char sparePeg) {
        List<Move> moveList = new ArrayList<>();
        generateMoves(numberOfDisks, fromPeg, toPeg, sparePeg, moveList);
        return moveList;
    }

    /**
     * The recursive worker method. It does not return anything itself;
     * instead, it appends every move it decides on, in order, to the
     * shared moveList.
     *
     * @param diskCount how many of the smallest disks are being considered
     *                  in this particular recursive call
     */
    private static void generateMoves(int diskCount, char fromPeg, char toPeg, char sparePeg, List<Move> moveList) {
        // Base case: zero disks means there is nothing left to move.
        if (diskCount == 0) {
            return;
        }

        // Step 1: move the (diskCount - 1) smaller disks out of the way,
        // from fromPeg onto sparePeg, so the big disk underneath is free.
        generateMoves(diskCount - 1, fromPeg, sparePeg, toPeg, moveList);

        // Step 2: move the single largest disk in this call directly to its target.
        moveList.add(new Move(diskCount, fromPeg, toPeg));

        // Step 3: move the (diskCount - 1) smaller disks from the spare peg
        // onto the target peg, on top of the disk we just placed.
        generateMoves(diskCount - 1, sparePeg, toPeg, fromPeg, moveList);
    }

    /**
     * Works out the single best next move toward solving the puzzle,
     * starting from whatever the board ACTUALLY looks like right now -
     * not just the original starting position. This is what powers the
     * in-game Hint button.
     *
     * --- Why this cannot just reuse solve() ---
     * solve() above always assumes every disk begins on one single peg.
     * But a real player can reach all sorts of legal arrangements: they
     * might pick a different empty peg than the textbook solution would,
     * or use Undo, or switch difficulty mid-way. findOptimalHint() must
     * give a correct, optimal answer from ANY of those legal arrangements,
     * which is why it looks at the disks' real current pegs instead of
     * replaying a fixed script.
     *
     * --- How the recursion thinks ---
     * We reason about one disk at a time, starting with the BIGGEST disk
     * still in play and working down to the smallest. For "the disk we
     * are currently thinking about" (diskNumber) and "the peg it needs to
     * end up on" (targetPeg):
     *
     *   - If this disk is ALREADY on targetPeg, it is done. The only
     *     thing left to do is get the smaller disks onto targetPeg too,
     *     so we ask the exact same question again for disk (diskNumber - 1),
     *     aiming at the SAME targetPeg.
     *
     *   - If this disk is NOT on targetPeg yet, it still needs to move
     *     there eventually - but it cannot move while any smaller disk is
     *     sitting on top of it, or sitting on targetPeg blocking the spot.
     *     Every smaller disk must first get completely out of the way,
     *     onto the one peg that is neither this disk's current peg nor
     *     targetPeg (there are only 3 pegs total, so once two are named,
     *     the third is fixed). So we first ask the smaller-disk question
     *     with THAT peg as their new target. If the smaller disks still
     *     have a pending move, that move is the answer - it must happen
     *     before this disk can move. Only once the smaller disks report
     *     "nothing left to do" do we return this disk's own move.
     *
     * Working out the "one peg that is neither X nor Y" fresh at every
     * step - instead of assuming fixed source/spare/target roles from the
     * very start - is exactly what makes this keep working correctly no
     * matter how the player actually got to the current arrangement.
     *
     * --- Complexity ---
     * Time complexity:  O(n). The recursion asks about disk n, then
     *   disk (n-1), then (n-2), and so on - at most one call per disk,
     *   never more.
     * Space complexity: O(n). The call stack goes at most n frames deep,
     *   the same reasoning as solve().
     *
     * @param numberOfDisks how many disks are in play
     * @param diskLocations which peg each disk currently sits on, indexed
     *                      by disk size (see GameBoard.getDiskLocations())
     * @param targetPeg     the peg every disk must end up on
     * @return the recommended next Move, or null if every disk is
     *         already on targetPeg (the puzzle is solved - nothing to hint)
     */
    public static Move findOptimalHint(int numberOfDisks, char[] diskLocations, char targetPeg) {
        return findNextMoveTowardTarget(numberOfDisks, diskLocations, targetPeg);
    }

    private static Move findNextMoveTowardTarget(int diskNumber, char[] diskLocations, char targetPeg) {
        // Base case: there are no disks left to check, so nothing is pending.
        if (diskNumber == 0) {
            return null;
        }

        char currentPeg = diskLocations[diskNumber];

        if (currentPeg == targetPeg) {
            // This disk is already home. Check whether a smaller disk still
            // needs to arrive on the same target peg.
            return findNextMoveTowardTarget(diskNumber - 1, diskLocations, targetPeg);
        }

        // This disk still needs to move. Every smaller disk must first be
        // cleared onto the one peg that is neither this disk's current
        // peg nor the target peg.
        char outOfTheWayPeg = findThirdPeg(currentPeg, targetPeg);
        Move pendingSmallerMove = findNextMoveTowardTarget(diskNumber - 1, diskLocations, outOfTheWayPeg);
        if (pendingSmallerMove != null) {
            return pendingSmallerMove;
        }

        // Every smaller disk is already clear, so this disk can move now.
        return new Move(diskNumber, currentPeg, targetPeg);
    }

    /**
     * Given two different peg letters, returns the one remaining peg out
     * of A, B, and C. This lets us work out the "spare" peg dynamically
     * from where disks actually are, instead of assuming a fixed role for
     * each peg ahead of time.
     */
    private static char findThirdPeg(char firstPeg, char secondPeg) {
        char[] allPegs = {GameBoard.PEG_A, GameBoard.PEG_B, GameBoard.PEG_C};
        for (char peg : allPegs) {
            if (peg != firstPeg && peg != secondPeg) {
                return peg;
            }
        }
        throw new IllegalArgumentException("Could not find a third peg for '" + firstPeg + "' and '" + secondPeg + "'.");
    }
}

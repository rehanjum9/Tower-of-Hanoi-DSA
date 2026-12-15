package com.towerofhanoi.dsa;

/**
 * GameBoard represents the whole Tower of Hanoi puzzle: three pegs,
 * each one a DiskStack, plus the rules that decide whether a move is
 * legal. This is where "Tower of Hanoi knowledge" lives - DiskStack
 * stays a generic, reusable stack with no game rules baked into it.
 *
 * The two fundamental rules enforced here are:
 *   1. Only the TOP disk of a peg can ever be moved (pure LIFO).
 *   2. A disk can only be placed on an empty peg, or on a disk that is
 *      strictly BIGGER than it (a bigger disk may never sit on a
 *      smaller one).
 *
 * The move counter only increases when a move actually happens, so
 * illegal attempts never corrupt the player's score.
 */
public class GameBoard {

    public static final char PEG_A = 'A';
    public static final char PEG_B = 'B';
    public static final char PEG_C = 'C';

    private final DiskStack pegA;
    private final DiskStack pegB;
    private final DiskStack pegC;
    private final int numberOfDisks;
    private int validMoveCount;

    /**
     * Builds a fresh board in the official starting position: every
     * disk stacked on Peg A, largest at the bottom, smallest on top.
     * Pegs B and C start empty.
     *
     * @param numberOfDisks how many disks to play with (3, 4, or 5)
     */
    public GameBoard(int numberOfDisks) {
        this.numberOfDisks = numberOfDisks;
        this.pegA = new DiskStack(numberOfDisks);
        this.pegB = new DiskStack(numberOfDisks);
        this.pegC = new DiskStack(numberOfDisks);
        this.validMoveCount = 0;

        // Push from the largest disk down to the smallest, so that disk 1
        // (the smallest) ends up on top, exactly like the real puzzle.
        for (int diskSize = numberOfDisks; diskSize >= 1; diskSize--) {
            pegA.push(diskSize);
        }
    }

    /**
     * Builds a board from an EXISTING arrangement of disks instead of the
     * default starting position, and checks that the arrangement is a
     * legal Tower of Hanoi state before accepting it.
     *
     * This matters for later phases: the browser keeps the game state
     * between requests and sends it to the Java backend, and the backend
     * must never blindly trust that data - it has to rebuild it as real
     * Stacks and validate it, because a request could be malformed or
     * tampered with.
     *
     * Each peg array must be ordered from the BOTTOM disk (index 0) to
     * the TOP disk (last index), matching DiskStack.toArray().
     *
     * @throws IllegalArgumentException if the disks given are not exactly
     *         1..numberOfDisks once, or if any peg is not in strict
     *         descending order from bottom to top
     */
    public GameBoard(int numberOfDisks, int[] pegAContents, int[] pegBContents, int[] pegCContents) {
        this.numberOfDisks = numberOfDisks;
        this.pegA = new DiskStack(numberOfDisks);
        this.pegB = new DiskStack(numberOfDisks);
        this.pegC = new DiskStack(numberOfDisks);
        this.validMoveCount = 0;

        validatePegIsOrdered(pegAContents, "A");
        validatePegIsOrdered(pegBContents, "B");
        validatePegIsOrdered(pegCContents, "C");
        validateEveryDiskAppearsExactlyOnce(pegAContents, pegBContents, pegCContents);

        for (int diskSize : pegAContents) {
            pegA.push(diskSize);
        }
        for (int diskSize : pegBContents) {
            pegB.push(diskSize);
        }
        for (int diskSize : pegCContents) {
            pegC.push(diskSize);
        }
    }

    /**
     * Checks that a peg's contents go from biggest (bottom) to smallest
     * (top), which is the only order a legal Stack of disks can ever be in.
     */
    private void validatePegIsOrdered(int[] pegContents, String pegName) {
        for (int i = 0; i < pegContents.length - 1; i++) {
            if (pegContents[i] <= pegContents[i + 1]) {
                throw new IllegalArgumentException(
                        "Peg " + pegName + " is not a legal stack: disk " + pegContents[i]
                                + " cannot be below disk " + pegContents[i + 1] + ".");
            }
        }
    }

    /**
     * Checks that every disk from 1 to numberOfDisks appears exactly once
     * across all three pegs combined - no disk missing, duplicated, or
     * out of range.
     */
    private void validateEveryDiskAppearsExactlyOnce(int[] pegAContents, int[] pegBContents, int[] pegCContents) {
        boolean[] diskSeen = new boolean[numberOfDisks + 1];
        int totalDisksGiven = pegAContents.length + pegBContents.length + pegCContents.length;

        if (totalDisksGiven != numberOfDisks) {
            throw new IllegalArgumentException(
                    "Expected exactly " + numberOfDisks + " disks across all pegs, but found " + totalDisksGiven + ".");
        }

        markDisksAsSeen(pegAContents, diskSeen);
        markDisksAsSeen(pegBContents, diskSeen);
        markDisksAsSeen(pegCContents, diskSeen);

        for (int diskSize = 1; diskSize <= numberOfDisks; diskSize++) {
            if (!diskSeen[diskSize]) {
                throw new IllegalArgumentException("Disk " + diskSize + " is missing from the board.");
            }
        }
    }

    private void markDisksAsSeen(int[] pegContents, boolean[] diskSeen) {
        for (int diskSize : pegContents) {
            if (diskSize < 1 || diskSize > numberOfDisks || diskSeen[diskSize]) {
                throw new IllegalArgumentException("Disk " + diskSize + " is invalid or duplicated.");
            }
            diskSeen[diskSize] = true;
        }
    }

    /**
     * Translates a peg letter (A, B, or C) into the matching DiskStack.
     */
    private DiskStack getPeg(char pegLabel) {
        if (pegLabel == PEG_A) {
            return pegA;
        }
        if (pegLabel == PEG_B) {
            return pegB;
        }
        if (pegLabel == PEG_C) {
            return pegC;
        }
        throw new IllegalArgumentException("Unknown peg: " + pegLabel);
    }

    /**
     * Checks whether moving the top disk from fromPeg to toPeg would be
     * legal, WITHOUT actually moving anything. The UI calls this before
     * animating a move, so it can show a clear error message instead of
     * silently failing.
     */
    public boolean isMoveLegal(char fromPeg, char toPeg) {
        if (fromPeg == toPeg) {
            return false; // moving a disk onto its own peg is not a real move
        }

        DiskStack source = getPeg(fromPeg);
        DiskStack target = getPeg(toPeg);

        if (source.isEmpty()) {
            return false; // nothing on the source peg to move
        }
        if (target.isEmpty()) {
            return true; // any disk may be placed on an empty peg
        }
        return source.peek() < target.peek(); // the moving disk must be smaller
    }

    /**
     * Attempts to move the top disk from fromPeg to toPeg.
     *
     * @return true if the move was legal and was carried out; false if the
     *         move was illegal, in which case the board and the move
     *         counter are left completely unchanged
     */
    public boolean moveDisk(char fromPeg, char toPeg) {
        if (!isMoveLegal(fromPeg, toPeg)) {
            return false;
        }
        int movingDisk = getPeg(fromPeg).pop();
        getPeg(toPeg).push(movingDisk);
        validMoveCount++;
        return true;
    }

    /**
     * @return true once every disk has been gathered onto Peg C
     */
    public boolean isSolved() {
        return pegC.size() == numberOfDisks;
    }

    public int getValidMoveCount() {
        return validMoveCount;
    }

    public int getNumberOfDisks() {
        return numberOfDisks;
    }

    /**
     * @return a bottom-to-top snapshot of the disks currently on the given peg
     */
    public int[] getPegContents(char pegLabel) {
        return getPeg(pegLabel).toArray();
    }

    /**
     * Reverses a previously completed move, for the Undo feature. The
     * disk that was moved from fromPeg to toPeg goes back to fromPeg.
     *
     * This is deliberately NOT the same as calling moveDisk(toPeg,
     * fromPeg): that would count as a brand new move and increase the
     * counter. Undo must decrease the counter instead, because the move
     * being reversed should no longer count as part of the puzzle.
     *
     * We do not re-check isMoveLegal() here: we trust the caller
     * (GameEngine) to only ever undo the single most recent real move,
     * in exact reverse order. Reversing a move that was legal is always
     * legal itself, so the extra check would not catch anything new.
     *
     * @throws IllegalStateException if toPeg unexpectedly has no disk to
     *         give back (this would mean the caller used this method
     *         incorrectly, not that the player did anything wrong)
     */
    public void undoLastMove(char fromPeg, char toPeg) {
        int diskBeingRestored = getPeg(toPeg).pop();
        getPeg(fromPeg).push(diskBeingRestored);
        validMoveCount--;
    }

    /**
     * Works out which peg each disk currently sits on.
     *
     * The returned array is indexed BY DISK SIZE: diskLocations[1] is the
     * peg holding disk 1, diskLocations[2] is the peg holding disk 2, and
     * so on. Index 0 is left unused on purpose, purely so the rest of the
     * code can say "disk 1" and mean array index 1, instead of having to
     * remember to shift every disk number down by one.
     *
     * This is used by HanoiSolver to calculate hints from the board's
     * CURRENT state, not just the very first starting position.
     *
     * Time complexity: O(n), since every disk is visited exactly once.
     */
    public char[] getDiskLocations() {
        char[] diskLocations = new char[numberOfDisks + 1];
        recordDiskLocations(pegA.toArray(), PEG_A, diskLocations);
        recordDiskLocations(pegB.toArray(), PEG_B, diskLocations);
        recordDiskLocations(pegC.toArray(), PEG_C, diskLocations);
        return diskLocations;
    }

    private void recordDiskLocations(int[] pegContents, char pegLabel, char[] diskLocations) {
        for (int diskSize : pegContents) {
            diskLocations[diskSize] = pegLabel;
        }
    }
}

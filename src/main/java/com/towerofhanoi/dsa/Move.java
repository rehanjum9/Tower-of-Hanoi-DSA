package com.towerofhanoi.dsa;

/**
 * Move is a small, read-only data holder that describes a single disk
 * movement: which disk, from which peg, to which peg.
 *
 * It does not perform any logic itself (no validation, no stack
 * operations) - it is simply a labelled container, the same way a
 * single row in a spreadsheet just holds data. This is used:
 *   - as the output of the recursive solver (a full list of Moves), and
 *   - for the on-screen move history log in the UI (later phases).
 */
public class Move {

    private final int diskSize;
    private final char fromPeg;
    private final char toPeg;

    public Move(int diskSize, char fromPeg, char toPeg) {
        this.diskSize = diskSize;
        this.fromPeg = fromPeg;
        this.toPeg = toPeg;
    }

    public int getDiskSize() {
        return diskSize;
    }

    public char getFromPeg() {
        return fromPeg;
    }

    public char getToPeg() {
        return toPeg;
    }

    /**
     * A human-readable description, e.g. "Move Disk 2 from Peg A to Peg C".
     * Matches the wording style required by the assignment's move history log.
     */
    @Override
    public String toString() {
        return "Move Disk " + diskSize + " from Peg " + fromPeg + " to Peg " + toPeg;
    }
}

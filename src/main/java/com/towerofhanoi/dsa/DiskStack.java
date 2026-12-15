package com.towerofhanoi.dsa;

/**
 * DiskStack is a custom, array-based Stack Abstract Data Type (ADT).
 * It represents ONE peg in the Tower of Hanoi game.
 *
 * This is a fixed-capacity stack: its maximum size is decided once,
 * when the stack is created, and never changes. That matches the real
 * puzzle, where a peg can never hold more disks than the total disk count.
 *
 * Important design note: this class ONLY knows how to do generic LIFO
 * stack operations (push, pop, peek). It has NO idea what "Tower of
 * Hanoi rules" are. Checking whether a move is actually legal (e.g. "a
 * bigger disk cannot go on a smaller disk") is handled separately by
 * GameBoard. This separation keeps each class focused on a single job,
 * which is good practice and also makes DiskStack reusable for any
 * problem that needs a simple stack of whole numbers.
 */
public class DiskStack {

    // The backing array that physically stores the disks.
    // We store disk SIZES as plain integers: a bigger number means a bigger disk.
    private int[] disks;

    // Index of the top element in the array. -1 means the stack is empty.
    // The disk at index 0 is always the BOTTOM of the stack (pushed first).
    private int topIndex;

    /**
     * Creates an empty stack that can hold at most "capacity" disks.
     *
     * @param capacity the maximum number of disks this peg can ever hold
     */
    public DiskStack(int capacity) {
        disks = new int[capacity];
        topIndex = -1;
    }

    /**
     * @return true if this peg currently has no disks on it
     */
    public boolean isEmpty() {
        return topIndex == -1;
    }

    /**
     * @return true if this peg is holding as many disks as it can ever hold
     */
    public boolean isFull() {
        return topIndex == disks.length - 1;
    }

    /**
     * @return how many disks are currently on this peg
     */
    public int size() {
        return topIndex + 1;
    }

    /**
     * Places a new disk on top of this peg.
     * This is a pure Stack operation: it does NOT check Tower of Hanoi
     * rules such as "is this disk smaller than the one already on top?".
     * That rule checking belongs in GameBoard, before push() is ever called.
     *
     * @param diskSize the size of the disk being placed on this peg
     * @throws IllegalStateException if the peg is already full
     */
    public void push(int diskSize) {
        if (isFull()) {
            throw new IllegalStateException("Cannot push: this peg is already full.");
        }
        topIndex = topIndex + 1;
        disks[topIndex] = diskSize;
    }

    /**
     * Removes and returns the disk currently on top of this peg.
     *
     * @return the size of the disk that was removed
     * @throws IllegalStateException if the peg has no disks to remove
     */
    public int pop() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot pop: this peg has no disks.");
        }
        int removedDisk = disks[topIndex];
        topIndex = topIndex - 1;
        return removedDisk;
    }

    /**
     * Looks at the top disk WITHOUT removing it.
     * This is how GameBoard checks "is this move legal?" before
     * committing to an actual pop().
     *
     * @return the size of the disk currently on top of this peg
     * @throws IllegalStateException if the peg has no disks
     */
    public int peek() {
        if (isEmpty()) {
            throw new IllegalStateException("Cannot peek: this peg has no disks.");
        }
        return disks[topIndex];
    }

    /**
     * Returns a copy of the current stack contents, ordered from the
     * bottom disk (index 0) to the top disk (last index). This is used
     * for sending the board state to the UI and for writing tests; it
     * never exposes the real internal array, so callers cannot corrupt
     * the stack by accident.
     *
     * @return a new array snapshot of this peg's disks, bottom to top
     */
    public int[] toArray() {
        int[] snapshot = new int[size()];
        for (int i = 0; i < snapshot.length; i++) {
            snapshot[i] = disks[i];
        }
        return snapshot;
    }
}

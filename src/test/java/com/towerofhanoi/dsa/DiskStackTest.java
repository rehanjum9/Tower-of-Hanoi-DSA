package com.towerofhanoi.dsa;

/**
 * Tests for DiskStack: the custom array-based Stack ADT.
 * These checks confirm push/pop/peek behave like a real LIFO stack,
 * and that the fixed-capacity boundaries (empty and full) are enforced.
 */
public class DiskStackTest {

    public static void runAll() {
        System.out.println("DiskStackTest:");

        testNewStackIsEmpty();
        testPushIncreasesSize();
        testPeekDoesNotRemove();
        testPushThenPopIsLifo();
        testPopOnEmptyStackThrows();
        testPeekOnEmptyStackThrows();
        testPushOnFullStackThrows();
        testToArrayReflectsBottomToTopOrder();
    }

    private static void testNewStackIsEmpty() {
        DiskStack stack = new DiskStack(3);
        TestHarness.check("a brand new stack is empty", stack.isEmpty());
        TestHarness.check("a brand new stack has size 0", stack.size() == 0);
    }

    private static void testPushIncreasesSize() {
        DiskStack stack = new DiskStack(3);
        stack.push(3);
        TestHarness.check("pushing one disk makes size 1", stack.size() == 1);
        stack.push(2);
        TestHarness.check("pushing a second disk makes size 2", stack.size() == 2);
        TestHarness.check("stack is no longer empty after pushing", !stack.isEmpty());
    }

    private static void testPeekDoesNotRemove() {
        DiskStack stack = new DiskStack(3);
        stack.push(5);
        int peeked = stack.peek();
        TestHarness.check("peek returns the disk that was pushed", peeked == 5);
        TestHarness.check("peek does not remove the disk", stack.size() == 1);
    }

    private static void testPushThenPopIsLifo() {
        DiskStack stack = new DiskStack(3);
        stack.push(3); // bottom
        stack.push(2);
        stack.push(1); // top

        TestHarness.check("pop returns the LAST disk pushed (LIFO), not the first", stack.pop() == 1);
        TestHarness.check("second pop returns the next-most-recent disk", stack.pop() == 2);
        TestHarness.check("third pop returns the first disk ever pushed", stack.pop() == 3);
        TestHarness.check("stack is empty after popping everything", stack.isEmpty());
    }

    private static void testPopOnEmptyStackThrows() {
        DiskStack stack = new DiskStack(3);
        boolean exceptionWasThrown = false;
        try {
            stack.pop();
        } catch (IllegalStateException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("popping an empty stack throws IllegalStateException", exceptionWasThrown);
    }

    private static void testPeekOnEmptyStackThrows() {
        DiskStack stack = new DiskStack(3);
        boolean exceptionWasThrown = false;
        try {
            stack.peek();
        } catch (IllegalStateException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("peeking an empty stack throws IllegalStateException", exceptionWasThrown);
    }

    private static void testPushOnFullStackThrows() {
        DiskStack stack = new DiskStack(2);
        stack.push(2);
        stack.push(1);
        TestHarness.check("stack reports full once capacity is reached", stack.isFull());

        boolean exceptionWasThrown = false;
        try {
            stack.push(99);
        } catch (IllegalStateException expected) {
            exceptionWasThrown = true;
        }
        TestHarness.check("pushing onto a full stack throws IllegalStateException", exceptionWasThrown);
    }

    private static void testToArrayReflectsBottomToTopOrder() {
        DiskStack stack = new DiskStack(3);
        stack.push(3);
        stack.push(2);
        stack.push(1);
        int[] snapshot = stack.toArray();
        TestHarness.check("toArray has the correct length", snapshot.length == 3);
        TestHarness.check("toArray index 0 is the bottom disk", snapshot[0] == 3);
        TestHarness.check("toArray last index is the top disk", snapshot[2] == 1);
    }
}

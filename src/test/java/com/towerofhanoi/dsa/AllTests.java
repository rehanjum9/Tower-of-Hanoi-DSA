package com.towerofhanoi.dsa;

/**
 * Entry point that runs every test class for Phase 1 and prints a
 * final pass/fail summary. Run with:
 *   java -cp out com.towerofhanoi.dsa.AllTests
 */
public class AllTests {
    public static void main(String[] args) {
        DiskStackTest.runAll();
        GameBoardTest.runAll();
        HanoiSolverTest.runAll();
        HintAlgorithmTest.runAll();
        GameEngineTest.runAll();
        TestHarness.printSummary();
    }
}

package com.towerofhanoi.dsa;

/**
 * TestHarness is a tiny, hand-written helper for checking our DSA
 * classes, used instead of a testing framework like JUnit.
 *
 * Reason: Phase 1 has zero external dependencies on purpose (no Maven,
 * no downloaded libraries yet), so this project can be compiled and run
 * with nothing but the JDK itself. Spring Boot (and, if wanted, JUnit)
 * will be introduced later, in Phase 3, once a build tool is in place.
 *
 * check() reports one pass/fail line per test case.
 * checkThrows() confirms that bad input correctly causes an exception.
 */
public class TestHarness {

    private static int passCount = 0;
    private static int failCount = 0;

    public static void check(String testName, boolean conditionThatShouldBeTrue) {
        if (conditionThatShouldBeTrue) {
            passCount++;
            System.out.println("  [PASS] " + testName);
        } else {
            failCount++;
            System.out.println("  [FAIL] " + testName);
        }
    }

    public static void printSummary() {
        System.out.println();
        System.out.println("===================================");
        System.out.println("TOTAL: " + (passCount + failCount) + "   PASSED: " + passCount + "   FAILED: " + failCount);
        System.out.println("===================================");
        if (failCount > 0) {
            // Non-zero exit code so a CI pipeline (added in a later phase) can detect failures.
            System.exit(1);
        }
    }
}

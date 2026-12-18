// --- about start ---
// desc: Test helper that runs pin kit checks and reads their outcome as a message, a failure or a
// name set.
// outline: messageOf, check, failedNames, expected, failureOf
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;

/** Runs pin kit checks for the pin tests. */
public final class PinRuns {

    private PinRuns() {}

    /**
     * Runs one check and returns its failure message.
     *
     * @param check the check to run
     * @return the {@link AssertionError} message, or null when the check passes
     */
    public static String messageOf(ContractCheck check) {
        try {
            check.run();
            return null;
        } catch (AssertionError failure) {
            return failure.getMessage();
        }
    }

    /**
     * Finds one check of the kit by name.
     *
     * @param kit the kit whose checks are searched
     * @param name the check name
     * @return the check with that name
     * @throws AssertionError when the kit has no check with that name
     */
    public static ContractCheck check(ErrorCodePin kit, String name) {
        for (ContractCheck check : kit.checks()) {
            if (check.name().equals(name)) {
                return check;
            }
        }
        throw new AssertionError("the kit has no check named " + name);
    }

    /**
     * Runs each check and collects the names of the failed ones.
     *
     * @param checks the checks to run, in run order
     * @return the failed names, in run order
     */
    public static Set<String> failedNames(List<ContractCheck> checks) {
        return KitCheckNames.failedNames(checks);
    }

    /**
     * Builds the failure message a kit rule is expected to report.
     *
     * @param check the rule name
     * @param detail the detail after the rule name
     * @return the expected message
     */
    static String expected(String check, String detail) {
        return "rule " + check + ": " + detail;
    }

    /**
     * Runs a check that must fail and returns its failure.
     *
     * @param check the check expected to fail
     * @return the {@link AssertionError} the check threw
     * @throws IllegalStateException when the check passes
     */
    static AssertionError failureOf(ContractCheck check) {
        try {
            check.run();
        } catch (AssertionError failure) {
            return failure;
        }
        throw new IllegalStateException("the check " + check.name() + " did not fail");
    }
}

// --- about start ---
// desc: Test helper that runs pin kit checks and reads their outcome as a message or a name set.
// outline: messageOf, check, failedNames
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;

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
}

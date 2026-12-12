// --- about start ---
// desc: Test helper that runs kit checks and collects the names of the ones whose assertion fails.
// outline: KitCheckNames
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ContractCheck;

public final class KitCheckNames {

    private KitCheckNames() {}

    /**
     * Runs each check and collects the names of those that fail with an assertion error.
     *
     * @param checks the checks to run, in run order
     * @return the names of the failed checks, in run order; never null
     */
    public static Set<String> failedNames(List<ContractCheck> checks) {
        Set<String> failed = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            try {
                check.run();
            } catch (AssertionError failure) {
                failed.add(check.name());
            }
        }
        return failed;
    }
}

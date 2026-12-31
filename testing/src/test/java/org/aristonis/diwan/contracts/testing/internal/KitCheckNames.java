// --- about start ---
// desc: Test helper that runs kit checks and collects the names of the ones whose assertion fails,
// builds a set of expected check names, takes set differences and check names, narrows names to
// a variant scope, and reads the pinned check names of a kit pin file.
// outline: KitCheckNames, failedNames, setOf, minus, namesOf, inScope, stableNames,
// pinnedWithPrefix, readPinned
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * Helpers of the kit tests that compare the checks a variant fails with the checks it must fail.
 *
 * <p>Thread safety: stateless; every call builds its own result.
 */
public final class KitCheckNames {

    private static final String COMMENT_PREFIX = "#";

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

    /**
     * Builds a mutable set of the given check names, for comparing with {@link #failedNames}.
     *
     * @param names the check names to put in the set
     * @return a new hash set holding the names; never null
     */
    public static Set<String> setOf(String... names) {
        return new HashSet<>(Arrays.asList(names));
    }

    /**
     * Collects the names of the checks, in run order, leaving out those that start with a prefix.
     *
     * @param checks the checks of a kit
     * @param skippedPrefix the prefix of the names to leave out, such as a grammar check prefix
     * @return the remaining names, in run order; never null
     */
    public static Set<String> stableNames(List<ContractCheck> checks, String skippedPrefix) {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            if (!check.name().startsWith(skippedPrefix)) {
                names.add(check.name());
            }
        }
        return names;
    }

    /**
     * Collects the names of all the checks, in run order.
     *
     * @param checks the checks of a kit
     * @return the names, in run order; never null
     */
    public static Set<String> stableNames(List<ContractCheck> checks) {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            names.add(check.name());
        }
        return names;
    }

    /**
     * Reads the pinned names that start with a prefix.
     *
     * @param resource the absolute classpath path of the pin file
     * @param prefix the prefix the returned names must start with
     * @return a new mutable set of the matching names, in file order; never null
     * @throws IOException if the pin file cannot be read
     */
    public static Set<String> pinnedWithPrefix(String resource, String prefix)
            throws IOException {
        Set<String> names = new LinkedHashSet<>();
        for (String name : readPinned(resource)) {
            if (name.startsWith(prefix)) {
                names.add(name);
            }
        }
        return names;
    }

    /**
     * Returns the names in the first set that are not in the second.
     *
     * @param left the names to keep from
     * @param right the names to remove
     * @return a new set in the order of {@code left}; never null
     */
    public static Set<String> minus(Set<String> left, Set<String> right) {
        Set<String> result = new LinkedHashSet<>(left);
        result.removeAll(right);
        return result;
    }

    /**
     * Collects the names of the given checks.
     *
     * @param checks the checks to name
     * @return a new set of the names, in check order; never null
     */
    public static Set<String> namesOf(List<ContractCheck> checks) {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            names.add(check.name());
        }
        return names;
    }

    /**
     * Keeps the names that a broken variant covers.
     *
     * @param row the variant whose scope filters the names
     * @param names the check names to filter
     * @return a new set of the covered names, in the order of {@code names}; never null
     */
    public static Set<String> inScope(BrokenCase<?> row, Set<String> names) {
        Set<String> result = new LinkedHashSet<>();
        for (String name : names) {
            if (row.covers(name)) {
                result.add(name);
            }
        }
        return result;
    }

    /**
     * Reads every pinned name of a pin file, skipping blank lines and comment lines.
     *
     * @param resource the absolute classpath path of the pin file
     * @return a new mutable set of the trimmed names, in file order; never null
     * @throws IOException if the pin file cannot be read
     * @throws AssertionError if the resource does not exist
     */
    public static Set<String> readPinned(String resource) throws IOException {
        Set<String> names = new LinkedHashSet<>();
        try (InputStream in = KitCheckNames.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new AssertionError("missing resource " + resource);
            }
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith(COMMENT_PREFIX)) {
                        names.add(trimmed);
                    }
                }
            }
        }
        return names;
    }
}

// --- about start ---
// desc: Test helper shared by the broken-encoder kit tests: row factory, exact-set assertion and
// the every-named-check-exists assertion.
// outline: BrokenKitTables, allChecks, row, assertFailsExactly, namedChecks,
// assertEveryNamedCheckExists
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.JsonEncoderContract;
import org.junit.jupiter.params.provider.Arguments;

/**
 * Shared parts of the broken-encoder tables: each row is a label, the exact set of check names
 * the broken encoder must fail, and the factory of that encoder.
 */
final class BrokenKitTables {

    private static final int EXPECTED_INDEX = 1;

    private BrokenKitTables() {}

    /**
     * Builds every check of the encoder kit for one encoder factory.
     *
     * @param factory the encoder factory the kit exercises
     * @return the kit checks, in kit order
     */
    static List<ContractCheck> allChecks(Supplier<? extends JsonEncoder> factory) {
        return new JsonEncoderContract(factory).checks();
    }

    /**
     * Builds one table row.
     *
     * @param label the row name shown in the test report
     * @param factory the broken encoder factory
     * @param failing the names of the checks the broken encoder must fail, and no others
     * @return the row as parameterized-test arguments: label, expected set, factory
     */
    static Arguments row(
            String label, Supplier<ReferenceJsonEncoder> factory, String... failing) {
        Set<String> expected = new LinkedHashSet<>();
        Collections.addAll(expected, failing);
        return Arguments.of(label, expected, factory);
    }

    /**
     * Asserts that the kit run against the encoder fails exactly the expected checks.
     *
     * @param expected the names of the checks that must fail
     * @param factory the broken encoder factory
     */
    static void assertFailsExactly(Set<String> expected, Supplier<ReferenceJsonEncoder> factory) {
        // Arrange
        List<ContractCheck> checks = allChecks(factory);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(expected, failed);
    }

    /**
     * Collects the check names that the rows expect to fail.
     *
     * @param rows the table rows built by {@link #row}
     * @return the union of the expected failing names, in first-seen order
     */
    static Set<String> namedChecks(Stream<Arguments> rows) {
        Set<String> named = new LinkedHashSet<>();
        rows.forEach(arguments -> {
            @SuppressWarnings("unchecked")
            Set<String> names = (Set<String>) arguments.get()[EXPECTED_INDEX];
            named.addAll(names);
        });
        return named;
    }

    /**
     * Asserts that every check name used by the rows exists in the kit.
     *
     * @param rows the table rows built by {@link #row}
     */
    static void assertEveryNamedCheckExists(Stream<Arguments> rows) {
        // Arrange
        Set<String> named = namedChecks(rows);

        // Act
        Set<String> existing = new LinkedHashSet<>();
        allChecks(ReferenceJsonEncoder::new).forEach(check -> existing.add(check.name()));

        // Assert
        assertTrue(existing.containsAll(named));
    }
}

// --- about start ---
// desc: Tests the JSON encoder kit against the broken-encoder tables: the shipped row counts,
// unique row names, every expected check name exists in the kit, each broken encoder fails
// exactly its expected checks, and the reference encoder passes every check.
// outline: JsonEncoderKitBrokenTest, VALUE_ROW_COUNT, FAILURE_ROW_COUNT, allCases, allChecks,
// valueTableHoldsTheShippedRowCount, failureTableHoldsTheShippedRowCount,
// rowNamesAreUniqueAcrossBothTables, everyNamedCheckExistsInTheKit,
// brokenEncoderFailsExactlyTheExpectedChecks, referenceEncoderPassesEveryCheck
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Runs the whole encoder kit, locale check included, so the class holds the locale lock.
 */
@ResourceLock(Resources.LOCALE)
class JsonEncoderKitBrokenTest {

    private static final int VALUE_ROW_COUNT = 22;
    private static final int FAILURE_ROW_COUNT = 26;

    private static List<BrokenCase<Supplier<JsonEncoder>>> allCases() {
        List<BrokenCase<Supplier<JsonEncoder>>> all = new ArrayList<>(BrokenEncoderValue.cases());
        all.addAll(BrokenEncoderFailure.cases());
        return all;
    }

    static Stream<Arguments> brokenEncoders() {
        return allCases().stream().map(row -> Arguments.of(row.name(), row));
    }

    private static List<ContractCheck> allChecks(Supplier<? extends JsonEncoder> factory) {
        return new JsonEncoderContract(factory).checks();
    }

    @Test
    void valueTableHoldsTheShippedRowCount() {
        // Act
        int rows = BrokenEncoderValue.cases().size();

        // Assert
        assertEquals(VALUE_ROW_COUNT, rows);
    }

    @Test
    void failureTableHoldsTheShippedRowCount() {
        // Act
        int rows = BrokenEncoderFailure.cases().size();

        // Assert
        assertEquals(FAILURE_ROW_COUNT, rows);
    }

    @Test
    void rowNamesAreUniqueAcrossBothTables() {
        // Arrange
        List<String> names = allCases().stream().map(BrokenCase::name)
                .collect(Collectors.toList());

        // Act
        Set<String> unique = new HashSet<>(names);

        // Assert
        assertEquals(names.size(), unique.size());
    }

    @Test
    void everyNamedCheckExistsInTheKit() {
        // Arrange
        Set<String> named = new LinkedHashSet<>();
        for (BrokenCase<?> row : allCases()) {
            named.addAll(row.expectedFailed());
        }
        Set<String> existing = new LinkedHashSet<>();
        allChecks(ReferenceJsonEncoder::new).forEach(check -> existing.add(check.name()));

        // Act
        Set<String> missing = new LinkedHashSet<>(named);
        missing.removeAll(existing);

        // Assert
        assertTrue(missing.isEmpty(), "not kit checks: " + missing);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenEncoders")
    void brokenEncoderFailsExactlyTheExpectedChecks(
            String name, BrokenCase<Supplier<JsonEncoder>> row) {
        // Arrange
        List<ContractCheck> covered = allChecks(row.factory()).stream()
                .filter(check -> row.covers(check.name()))
                .collect(Collectors.toList());

        // Act
        Set<String> failed = KitCheckNames.failedNames(covered);

        // Assert
        assertEquals(row.expectedFailed(), failed, name);
    }

    @Test
    void referenceEncoderPassesEveryCheck() {
        // Arrange
        List<ContractCheck> checks = allChecks(ReferenceJsonEncoder::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(!checks.isEmpty());
        assertEquals(Collections.emptySet(), failed);
    }
}

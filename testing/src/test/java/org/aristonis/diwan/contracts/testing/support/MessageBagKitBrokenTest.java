// --- about start ---
// desc: Runs the broken message bags of the two bag holders against the bag kit: each bag fails
// exactly its listed checks within its holder's prefixes, and a correct bag passes them all.
// outline: MessageBagKitBrokenTest, Table, tables, rows
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MessageBagKitBrokenTest {

    private static final int ADD_MERGE_READ_ROWS = 26;
    private static final int MATCHING_SAFETY_ROWS = 29;

    /** One holder: its label, its check prefixes and its rows. */
    private record Table(
            String label, List<String> prefixes, List<BrokenCase<Supplier<MessageBag>>> rows) {}

    private static List<Table> tables() {
        return List.of(
                new Table("BrokenBagAddMergeRead", BrokenBagAddMergeRead.PREFIXES,
                        BrokenBagAddMergeRead.cases()),
                new Table("BrokenBagMatchingSafety", BrokenBagMatchingSafety.PREFIXES,
                        BrokenBagMatchingSafety.cases()));
    }

    static Stream<Arguments> rows() {
        List<Arguments> all = new ArrayList<>();
        for (Table table : tables()) {
            for (BrokenCase<Supplier<MessageBag>> row : table.rows()) {
                all.add(Arguments.of(table.label() + "/" + row.name(), table, row));
            }
        }
        return all.stream();
    }

    private static boolean inPrefixes(String name, List<String> prefixes) {
        return prefixes.stream().anyMatch(name::startsWith);
    }

    private static List<ContractCheck> checksIn(
            Supplier<? extends MessageBag> factory, List<String> prefixes) {
        return new MessageBagContract(factory).checks().stream()
                .filter(check -> inPrefixes(check.name(), prefixes))
                .collect(Collectors.toList());
    }

    private static Set<String> allKitNames() {
        return checksIn(InMemoryMessageBag::new, List.of("")).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Test
    void holdersListTheShippedRowCounts() {
        // Act
        List<Table> tables = tables();

        // Assert
        assertEquals(ADD_MERGE_READ_ROWS, tables.get(0).rows().size());
        assertEquals(MATCHING_SAFETY_ROWS, tables.get(1).rows().size());
    }

    @Test
    void rowNamesAreUniqueInEachHolder() {
        for (Table table : tables()) {
            // Arrange
            Set<String> names = new LinkedHashSet<>();

            // Act
            table.rows().forEach(row -> names.add(row.name()));

            // Assert
            assertEquals(table.rows().size(), names.size(),
                    table.label() + ": two rows share a name");
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void brokenBagFailsExactlyItsListedChecks(
            String label, Table table, BrokenCase<Supplier<MessageBag>> row) {
        // Arrange
        Set<String> expected = new LinkedHashSet<>(row.expectedFailed());

        // Act
        Set<String> failed = KitCheckNames.failedNames(checksIn(row.factory(), table.prefixes()));

        // Assert
        assertEquals(expected, failed, label);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void listedChecksAreKitChecksAndNotEmpty(
            String label, Table table, BrokenCase<Supplier<MessageBag>> row) {
        // Arrange
        Set<String> known = allKitNames();

        // Act
        Set<String> unknown = new LinkedHashSet<>(row.expectedFailed());
        unknown.removeAll(known);

        // Assert
        assertFalse(row.expectedFailed().isEmpty(), label + ": no check listed");
        assertTrue(unknown.isEmpty(), label + ": no such check " + unknown);
    }

    @Test
    void addMergeReadRowsBreakEveryCheckOfTheirPrefixes() {
        // Arrange
        Set<String> union = new LinkedHashSet<>();
        BrokenBagAddMergeRead.cases().forEach(row -> union.addAll(row.expectedFailed()));
        Set<String> inPrefixes = checksIn(InMemoryMessageBag::new, BrokenBagAddMergeRead.PREFIXES)
                .stream()
                .map(ContractCheck::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Assert
        assertEquals(inPrefixes, union);
        assertEquals(BrokenBagAddMergeRead.TABLE_CHECK_COUNT, union.size());
    }

    @Test
    void correctBagPassesEveryCheckOfBothHolders() {
        for (Table table : tables()) {
            // Arrange
            List<ContractCheck> checks = checksIn(InMemoryMessageBag::new, table.prefixes());

            // Act
            Set<String> failed = KitCheckNames.failedNames(checks);

            // Assert
            assertFalse(checks.isEmpty(), table.label());
            assertTrue(failed.isEmpty(), table.label() + " failed: " + failed);
        }
    }
}

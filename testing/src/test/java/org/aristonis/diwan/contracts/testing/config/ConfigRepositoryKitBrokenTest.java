// --- about start ---
// desc: Runs every broken repository row of the repository kit: each row fails exactly the checks
// listed for it within its scope, and each failure message names its rule.
// outline: ConfigRepositoryKitBrokenTest, Group, Row
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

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
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class ConfigRepositoryKitBrokenTest {

    private static final int HAS_ROWS = 2;
    private static final int SET_ROWS = 19;
    private static final int SET_ALL_ROWS = 3;
    private static final int VIEW_ROWS = 20;
    private static final int CONCURRENCY_ROWS = 6;
    private static final int SNAPSHOT_ROWS = 1;
    private static final int DEPTH_ROWS = 7;
    private static final int LIST_ROWS = 9;

    private static final String RULE_PREFIX = "rule ";

    /** One holder with the row count its Javadoc states. */
    private record Group(String name, int expectedRows,
            List<? extends BrokenCase<? extends Supplier<? extends ConfigRepository>>> cases) {

        @Override
        public String toString() {
            return name;
        }
    }

    /** One row, labelled by its holder and its name. */
    private record Row(String label,
            BrokenCase<? extends Supplier<? extends ConfigRepository>> row) {

        @Override
        public String toString() {
            return label;
        }
    }

    static List<Group> groups() {
        return List.of(
                new Group("BrokenRepositoryHas", HAS_ROWS, BrokenRepositoryHas.cases()),
                new Group("BrokenRepositorySet", SET_ROWS, BrokenRepositorySet.cases()),
                new Group("BrokenRepositorySetAll", SET_ALL_ROWS, BrokenRepositorySetAll.cases()),
                new Group("BrokenRepositoryView", VIEW_ROWS, BrokenRepositoryView.cases()),
                new Group("BrokenRepositoryConcurrency", CONCURRENCY_ROWS,
                        BrokenRepositoryConcurrency.cases()),
                new Group("BrokenRepositorySnapshot", SNAPSHOT_ROWS,
                        BrokenRepositorySnapshot.cases()),
                new Group("BrokenRepositoryDepth", DEPTH_ROWS, BrokenRepositoryDepth.cases()),
                new Group("BrokenRepositoryList", LIST_ROWS, BrokenRepositoryList.cases()));
    }

    static Stream<Row> rows() {
        List<Row> all = new ArrayList<>();
        for (Group group : groups()) {
            for (BrokenCase<? extends Supplier<? extends ConfigRepository>> row : group.cases()) {
                all.add(new Row(group.name() + "/" + row.name(), row));
            }
        }
        return all.stream();
    }

    // Only the checks in the row's scope run: the rest are never compared, and the full kit
    // holds threaded checks that would make every row pay for the whole kit.
    private static List<ContractCheck> kitChecks(
            BrokenCase<? extends Supplier<? extends ConfigRepository>> row) {
        return new ConfigRepositoryContract(row.factory()).checks().stream()
                .filter(check -> row.covers(check.name()))
                .collect(Collectors.toList());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("groups")
    void holderListsTheRowCountItStates(Group group) {
        // Act
        int actual = group.cases().size();

        // Assert
        assertEquals(group.expectedRows(), actual, group.name() + " row count");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("groups")
    void rowNamesAreUniqueInTheirHolder(Group group) {
        // Arrange
        Set<String> names = new LinkedHashSet<>();

        // Act
        group.cases().forEach(row -> names.add(row.name()));

        // Assert
        assertEquals(group.cases().size(), names.size(), group.name() + " shares a row name");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void brokenRowFailsExactlyItsListedChecksInScope(Row entry) {
        // Arrange
        BrokenCase<? extends Supplier<? extends ConfigRepository>> row = entry.row();
        List<ContractCheck> checks = kitChecks(row);
        Set<String> scoped = KitCheckNames.inScope(row, KitCheckNames.namesOf(checks));
        Set<String> expected = new LinkedHashSet<>(row.expectedFailed());

        // Act
        Set<String> failed = KitCheckNames.inScope(row, KitCheckNames.failedNames(checks));

        // Assert
        assertFalse(scoped.isEmpty(), entry.label() + ": scope matches no kit check");
        assertFalse(expected.isEmpty(), entry.label() + ": no expected check");
        assertTrue(scoped.containsAll(expected),
                entry.label() + ": expected outside scope "
                        + KitCheckNames.minus(expected, scoped));
        assertEquals(expected, failed,
                entry.label() + ": missing " + KitCheckNames.minus(expected, failed)
                        + ", extra " + KitCheckNames.minus(failed, expected));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void failureMessageNamesTheRuleOfEachFailedCheck(Row entry) {
        // Arrange
        BrokenCase<? extends Supplier<? extends ConfigRepository>> row = entry.row();

        // Act and Assert
        for (ContractCheck check : kitChecks(row)) {
            if (!row.covers(check.name())) {
                continue;
            }
            try {
                check.run();
            } catch (AssertionError failure) {
                assertTrue(String.valueOf(failure.getMessage())
                        .startsWith(RULE_PREFIX + check.name() + ":"),
                        entry.label() + ": message of " + check.name() + " is " + failure);
            }
        }
    }

    @Test
    void correctRepositoryPassesEveryKitCheck() {
        // Arrange
        List<ContractCheck> checks =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertFalse(checks.isEmpty());
        assertTrue(failed.isEmpty(), "the correct repository fails " + failed);
    }
}

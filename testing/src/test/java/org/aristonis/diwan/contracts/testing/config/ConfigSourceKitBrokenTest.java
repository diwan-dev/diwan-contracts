// --- about start ---
// desc: Runs every broken source of the eight source holders against the source kit: each fails
// exactly the checks listed for it within its scope, and the correct source fails none.
// outline: ConfigSourceKitBrokenTest, Row, Holder
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class ConfigSourceKitBrokenTest {

    private static final int DEPTH_ROWS = 6;
    private static final int GRAMMAR_ROWS = 4;
    private static final int SHAPE_ROWS = 1;
    private static final int SNAPSHOT_ROWS = 4;
    private static final int LIST_ROWS = 5;
    private static final int READ_ROWS = 11;
    private static final int TYPED_ROWS = 20;
    private static final int SAFETY_ROWS = 8;

    private static final class Row {
        private final String holder;
        private final BrokenCase<? extends Function<Map<String, String>, ? extends ConfigSource>>
                variant;

        Row(String holder, BrokenCase<? extends Function<Map<String, String>,
                ? extends ConfigSource>> variant) {
            this.holder = holder;
            this.variant = variant;
        }

        String label() {
            return holder + "/" + variant.name();
        }
    }

    private static final class Holder {
        private final String name;
        private final int rowCount;
        private final Supplier<List<? extends BrokenCase<
                ? extends Function<Map<String, String>, ? extends ConfigSource>>>> cases;

        Holder(String name, int rowCount, Supplier<List<? extends BrokenCase<
                ? extends Function<Map<String, String>, ? extends ConfigSource>>>> cases) {
            this.name = name;
            this.rowCount = rowCount;
            this.cases = cases;
        }
    }

    private static List<Holder> holders() {
        return List.of(
                new Holder("BrokenSourceDepth", DEPTH_ROWS, BrokenSourceDepth::cases),
                new Holder("BrokenSourceGrammar", GRAMMAR_ROWS, BrokenSourceGrammar::cases),
                new Holder("BrokenSourceShape", SHAPE_ROWS, BrokenSourceShape::cases),
                new Holder("BrokenSourceSnapshot", SNAPSHOT_ROWS, BrokenSourceSnapshot::cases),
                new Holder("BrokenSourceList", LIST_ROWS, BrokenSourceList::cases),
                new Holder("BrokenSourceRead", READ_ROWS, BrokenSourceRead::cases),
                new Holder("BrokenSourceTyped", TYPED_ROWS, BrokenSourceTyped::cases),
                new Holder("BrokenSourceSafety", SAFETY_ROWS, BrokenSourceSafety::cases));
    }

    private static List<Row> allRows() {
        List<Row> rows = new ArrayList<>();
        for (Holder holder : holders()) {
            for (BrokenCase<? extends Function<Map<String, String>, ? extends ConfigSource>>
                    variant : holder.cases.get()) {
                rows.add(new Row(holder.name, variant));
            }
        }
        return rows;
    }

    static Stream<Arguments> brokenVariants() {
        return allRows().stream().map(row -> Arguments.of(row.label(), row));
    }

    private static List<ContractCheck> scoped(
            List<ContractCheck> checks, BrokenCase<?> variant) {
        return checks.stream()
                .filter(check -> variant.covers(check.name()))
                .collect(Collectors.toList());
    }

    @Test
    void everyHolderListsItsPinnedRowCount() {
        // Act and Assert
        for (Holder holder : holders()) {
            assertEquals(holder.rowCount, holder.cases.get().size(), holder.name);
        }
    }

    @Test
    void rowNamesAreUniqueInEachHolder() {
        // Act and Assert
        for (Holder holder : holders()) {
            Set<String> names = new HashSet<>();
            holder.cases.get().forEach(variant -> names.add(variant.name()));
            assertEquals(holder.rowCount, names.size(), holder.name + ": a row name repeats");
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenVariants")
    void brokenSourceFailsExactlyItsListedChecks(String label, Row row) {
        // Arrange
        BrokenCase<? extends Function<Map<String, String>, ? extends ConfigSource>> variant =
                row.variant;
        List<ContractCheck> inScope = scoped(
                new ConfigSourceContract(variant.factory()).checks(), variant);
        Set<String> scopeNames = KitCheckNames.namesOf(inScope);
        Set<String> expected = new LinkedHashSet<>(variant.expectedFailed());

        // Act
        Set<String> failed = KitCheckNames.failedNames(inScope);

        // Assert
        assertFalse(scopeNames.isEmpty(), label + ": the scope matches no check");
        assertFalse(expected.isEmpty(), label + ": no expected check is listed");
        assertTrue(scopeNames.containsAll(expected),
                label + ": expected checks outside the scope "
                        + KitCheckNames.minus(expected, scopeNames));
        assertEquals(expected, failed,
                label + ": missing " + KitCheckNames.minus(expected, failed)
                        + ", extra " + KitCheckNames.minus(failed, expected));
    }

    @Test
    void correctSourcePassesEveryCheck() {
        // Arrange
        List<ContractCheck> checks = new ConfigSourceContract(InMemoryConfigSource::new).checks();

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertFalse(checks.isEmpty());
        assertEquals(new LinkedHashSet<String>(), failed);
    }
}

// --- about start ---
// desc: Tests the depth checks of the source kit against a correct source, their order, and a
// limit outside the range; the other broken sources are rows in BrokenSourceDepth.
// outline: SourceDepthKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SourceDepthKitTest {

    private static final String GROUP = "source.depth.";
    private static final int OTHER_LIMIT = 2000;

    private static List<ContractCheck> depthChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> group = new ArrayList<>();
        for (ContractCheck check : new ConfigSourceContract(factory).checks()) {
            if (check.name().startsWith(GROUP)) {
                group.add(check);
            }
        }
        return group;
    }

    private static Set<String> allNames() {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : depthChecks(InMemoryConfigSource::new)) {
            names.add(check.name());
        }
        return names;
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 1024})
    void correctSourcePassesEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks =
                depthChecks(entries -> new InMemoryConfigSource(entries, limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(Collections.emptySet(), failed);
        assertEquals(9, checks.size());
    }

    @Test
    void depthChecksRunInOrderAfterSafetyAndBeforeShape() {
        // Arrange & Act
        List<ContractCheck> all = new ConfigSourceContract(InMemoryConfigSource::new).checks();
        int first = -1;
        int last = -1;
        for (int index = 0; index < all.size(); index++) {
            if (all.get(index).name().startsWith(GROUP)) {
                first = first < 0 ? index : first;
                last = index;
            }
        }

        // Assert
        assertTrue(all.get(first - 1).name().startsWith("source.safety."));
        assertTrue(all.get(last + 1).name().startsWith("source.shape."));
        assertEquals(GROUP + "atLimitReadable", all.get(first).name());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, OTHER_LIMIT})
    void limitOutsideTheRangeFailsEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks = depthChecks(BrokenSourceDepth.outOfRange(limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(allNames(), failed);
    }
}

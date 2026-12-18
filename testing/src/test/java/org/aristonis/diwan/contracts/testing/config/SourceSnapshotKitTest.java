// --- about start ---
// desc: Tests the snapshot checks of the source kit against a correct source: the group holds the
// listed names in order, sits after the shape group, and every check passes.
// outline: SourceSnapshotKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class SourceSnapshotKitTest {

    private static final String PREFIX = "source.snapshot.";
    private static final List<String> NAMES = Arrays.asList(
            "readsEqualParent", "errorsNameFullKey", "prefixAndNesting", "depthFollowsParent",
            "emptyPrefixIsWhole", "badPrefixRefused", "emptyBranches", "listOrder",
            "falsyChildren", "siblingPrefix", "specialNames", "keysUnmodifiable",
            "toStringHidesValues");

    private static List<ContractCheck> snapshotChecks() {
        return new ConfigSourceContract(InMemoryConfigSource::new).checks().stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    @Test
    void groupHoldsTheListedNamesInOrder() {
        // Arrange
        List<String> expected = new ArrayList<>();
        for (String name : NAMES) {
            expected.add(PREFIX + name);
        }

        // Act
        List<String> actual = snapshotChecks().stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(expected, actual);
    }

    @Test
    void correctSourcePassesEverySnapshotCheck() {
        // Arrange
        List<ContractCheck> checks = snapshotChecks();

        // Act and Assert
        assertEquals(NAMES.size(), checks.size());
        checks.forEach(ContractCheck::run);
    }

    @Test
    void groupRunsRightAfterTheShapeGroup() {
        // Arrange
        List<ContractCheck> all = new ConfigSourceContract(InMemoryConfigSource::new).checks();
        int first = -1;
        for (int index = 0; index < all.size() && first < 0; index++) {
            if (all.get(index).name().startsWith(PREFIX)) {
                first = index;
            }
        }

        // Assert
        assertEquals("source.shape.snapshotKeepsParentValue", all.get(first - 1).name());
        assertEquals(all.size() - NAMES.size(), first);
    }
}

// --- about start ---
// desc: Tests the snapshot checks of the repository kit against a correct repository: the group
// holds the listed names in order, sits after the view group, and every check passes.
// outline: RepositorySnapshotKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class RepositorySnapshotKitTest {

    private static final String PREFIX = "repository.snapshot.";
    private static final List<String> NAMES = Arrays.asList("fixedAtTheCall", "neverHalfVisible");

    private static List<ContractCheck> allChecks() {
        return new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();
    }

    private static List<ContractCheck> snapshotChecks() {
        return allChecks().stream()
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
    void correctRepositoryPassesEverySnapshotCheck() {
        // Arrange
        List<ContractCheck> checks = snapshotChecks();

        // Act and Assert
        assertEquals(NAMES.size(), checks.size());
        checks.forEach(ContractCheck::run);
    }

    private static int indexOfName(List<ContractCheck> checks, String name) {
        for (int index = 0; index < checks.size(); index++) {
            if (checks.get(index).name().equals(name)) {
                return index;
            }
        }
        throw new AssertionError("no check named " + name);
    }

    @Test
    void groupRunsRightAfterTheViewGroup() {
        // Arrange
        List<ContractCheck> all = allChecks();
        int first = indexOfName(all, PREFIX + NAMES.get(0));

        // Assert
        assertEquals("repository.view.toMapIsSnapshot",
                all.get(first - 1).name());
    }
}

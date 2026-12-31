// --- about start ---
// desc: Tests the depth checks of the repository kit against a correct repository, the order of
// the checks and a limit above the allowed range. The other broken repositories are rows in
// BrokenRepositoryDepth.
// outline: RepositoryDepthKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryDepth.GROUP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.config.BrokenRepositoryDepth.OutOfRangeRepository;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RepositoryDepthKitTest {

    private static final String SOURCE_GROUP = "source.depth.";
    private static final int CHECK_COUNT = 19;
    private static final int HIGH_LIMIT = 2000;

    private static List<ContractCheck> depthChecks(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> group = new ArrayList<>();
        for (ContractCheck check : new ConfigRepositoryContract(factory).checks()) {
            String name = check.name();
            if (name.startsWith(GROUP) || name.startsWith(SOURCE_GROUP)) {
                group.add(check);
            }
        }
        return group;
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 1024})
    void correctRepositoryPassesEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks = depthChecks(() -> new InMemoryConfigRepository(limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(Collections.emptySet(), failed);
        assertEquals(CHECK_COUNT, checks.size());
    }

    @Test
    void depthChecksRunAfterConcurrencyWithAtLimitFirst() {
        // Arrange & Act
        List<ContractCheck> all =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();
        int first = -1;
        for (int index = 0; index < all.size() && first < 0; index++) {
            first = all.get(index).name().startsWith(GROUP) ? index : first;
        }

        // Assert
        assertTrue(all.get(first - 1).name().startsWith("repository.concurrency."));
        assertEquals(GROUP + "atLimitWritable", all.get(first).name());
        assertEquals(GROUP + "malformedBeforeDepth",
                all.get(all.size() - 1).name());
    }

    @Test
    void limitAboveTheRangeFailsEveryRepositoryDepthCheck() {
        // Arrange
        Set<String> expected = new LinkedHashSet<>();
        for (ContractCheck check : depthChecks(InMemoryConfigRepository::new)) {
            if (check.name().startsWith(GROUP)) {
                expected.add(check.name());
            }
        }
        List<ContractCheck> checks = depthChecks(() -> new OutOfRangeRepository(HIGH_LIMIT));

        // Act
        Set<String> failed = new LinkedHashSet<>(KitCheckNames.failedNames(checks));
        failed.removeIf(name -> !name.startsWith(GROUP));

        // Assert
        assertEquals(10, expected.size());
        assertEquals(expected, failed);
    }
}

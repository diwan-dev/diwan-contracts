// --- about start ---
// desc: Tests the repository concurrency checks of the kit against a correct and several broken
// repositories.
// outline: RepositoryConcurrencyKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.junit.jupiter.api.Test;

class RepositoryConcurrencyKitTest {

    private static final String GROUP = "repository.concurrency.";
    private static final String PARALLEL_PUSH = GROUP + "parallelPushKeepsEveryElement";
    private static final String READS_DURING_PUSH = GROUP + "readsDuringPush";
    private static final String HALF_VISIBLE = GROUP + "setAllNeverHalfVisible";

    /** A repository that silently drops every second push. */
    private static final class DroppingRepository extends InMemoryConfigRepository {

        private final AtomicInteger pushes = new AtomicInteger();

        @Override
        public void push(String key, Object value) {
            if (pushes.incrementAndGet() % 2 == 0) {
                return;
            }
            super.push(key, value);
        }
    }

    /** A repository whose list read always returns null. */
    private static final class NullListRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            return null;
        }
    }

    /** A repository whose setAll applies only the first entry, so a half write is visible. */
    private static final class HalfSetAllRepository extends InMemoryConfigRepository {

        @Override
        public void setAll(Map<String, ?> values) {
            Map.Entry<String, ?> first = values.entrySet().iterator().next();
            set(first.getKey(), first.getValue());
        }
    }

    private static List<ContractCheck> concurrencyChecks(Supplier<ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(GROUP))
                .toList();
    }

    private static ContractCheck named(Supplier<ConfigRepository> factory, String name) {
        return concurrencyChecks(factory).stream()
                .filter(check -> check.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void correctRepositoryPassesEveryConcurrencyCheck() {
        // Arrange
        List<ContractCheck> checks = concurrencyChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        assertEquals(5, checks.size());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void repositoryThatDropsPushesFailsTheParallelWritersCheck() {
        // Arrange
        ContractCheck check = named(DroppingRepository::new, PARALLEL_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(PARALLEL_PUSH), error.getMessage());
    }

    @Test
    void repositoryThatReturnsNullListsFailsTheReadDuringWriteCheck() {
        // Arrange
        ContractCheck check = named(NullListRepository::new, READS_DURING_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(READS_DURING_PUSH), error.getMessage());
    }

    @Test
    void repositoryWhoseSetAllIsHalfAppliedFailsTheHalfVisibleCheck() {
        // Arrange
        ContractCheck check = named(HalfSetAllRepository::new, HALF_VISIBLE);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(HALF_VISIBLE), error.getMessage());
    }
}

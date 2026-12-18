// --- about start ---
// desc: Tests the view checks of the repository kit against a correct repository, and the factory
// rules; the broken repositories are rows of BrokenRepositoryView.
// outline: RepositoryViewKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class RepositoryViewKitTest {

    private static final String PREFIX = "repository.view.";

    private static List<ContractCheck> viewChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    static Stream<ContractCheck> checksOfCorrectRepository() {
        return viewChecks(InMemoryConfigRepository::new).stream();
    }

    @Test
    void correctRepositoryHasViewChecksWithUniqueNames() {
        // Act
        List<ContractCheck> checks = viewChecks(InMemoryConfigRepository::new);

        // Assert
        assertFalse(checks.isEmpty());
        Set<String> names = new HashSet<>();
        for (ContractCheck check : checks) {
            assertTrue(names.add(check.name()), "duplicate name " + check.name());
        }
    }

    @ParameterizedTest
    @MethodSource("checksOfCorrectRepository")
    void correctRepositoryPassesEveryViewCheck(ContractCheck check) {
        // Act and Assert
        check.run();
    }

    @Test
    void everyCheckBuildsItsOwnRepositoryFromTheFactory() {
        // Arrange
        AtomicInteger builds = new AtomicInteger();
        Supplier<ConfigRepository> counting = () -> {
            builds.incrementAndGet();
            return new InMemoryConfigRepository();
        };

        // Act
        List<ContractCheck> checks = viewChecks(counting);
        int before = builds.get();
        checks.forEach(ContractCheck::run);

        // Assert
        assertTrue(builds.get() - before >= checks.size());
    }

    @Test
    void factoryReturningNullFailsEveryViewCheck() {
        // Arrange
        Supplier<ConfigRepository> nullFactory = () -> null;

        // Act and Assert
        for (ContractCheck check : viewChecks(nullFactory)) {
            AssertionError failure = assertThrows(AssertionError.class, check::run);
            assertNotNull(failure.getMessage());
            assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
        }
    }
}

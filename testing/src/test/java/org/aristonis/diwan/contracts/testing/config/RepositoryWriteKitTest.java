// --- about start ---
// desc: Tests the write checks of the repository kit against a correct repository: every check
// passes and each check builds its own fresh repository. The broken repositories that must fail
// them are the rows of BrokenRepositoryHas, BrokenRepositorySet and BrokenRepositorySetAll.
// outline: RepositoryWriteKitTest, writeChecks, writeChecksExistAndPassForACorrectRepository,
// everyWriteCheckGetsItsOwnFreshRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class RepositoryWriteKitTest {

    private static final String WRITE_PREFIX = "repository.write.";

    private static List<ContractCheck> writeChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(WRITE_PREFIX))
                .collect(Collectors.toList());
    }

    @Test
    void writeChecksExistAndPassForACorrectRepository() {
        // Arrange
        List<ContractCheck> checks = writeChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void everyWriteCheckGetsItsOwnFreshRepository() {
        // Arrange
        List<InMemoryConfigRepository> built = new ArrayList<>();
        Supplier<ConfigRepository> factory = () -> {
            InMemoryConfigRepository repository = new InMemoryConfigRepository();
            built.add(repository);
            return repository;
        };
        List<ContractCheck> checks = writeChecks(factory);

        // Act
        checks.forEach(ContractCheck::run);

        // Assert
        assertTrue(built.size() >= checks.size());
    }
}

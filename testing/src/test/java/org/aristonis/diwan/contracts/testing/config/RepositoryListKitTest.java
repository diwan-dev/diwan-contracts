// --- about start ---
// desc: Tests the list-write checks of the repository kit against a correct repository, the check
// names and the failure messages. The broken repositories are rows in BrokenRepositoryList.
// outline: RepositoryListKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class RepositoryListKitTest {

    private static final String LIST_PREFIX = "repository.list.";
    private static final String UNSUPPORTED_ELEMENT = "repository.list.unsupportedElement";

    private static List<ContractCheck> listChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(LIST_PREFIX))
                .collect(Collectors.toList());
    }

    private static ContractCheck namedCheck(Supplier<? extends ConfigRepository> factory,
            String name) {
        return listChecks(factory).stream()
                .filter(check -> check.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void correctRepositoryPassesEveryListCheck() {
        // Arrange
        List<ContractCheck> checks = listChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void checkNamesAreStableAndAllInTheGroup() {
        // Arrange
        List<ContractCheck> checks = listChecks(InMemoryConfigRepository::new);

        // Act
        Set<String> names = checks.stream().map(ContractCheck::name).collect(Collectors.toSet());

        // Assert
        assertTrue(names.contains("repository.list.existingList"));
        assertTrue(names.contains("repository.list.storedNullNotAList"));
        assertTrue(names.contains("repository.list.blockedPathConflicts"));
        assertEquals(checks.size(), names.size());
    }

    @Test
    void pushOfANegativeDurationIsCaught() {
        // Arrange
        ContractCheck check = namedCheck(
                BrokenRepositoryList.AcceptsNegativeDurationOnPushRepository::new,
                UNSUPPORTED_ELEMENT);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains("push") || error.getMessage().contains("prepend"),
                error.getMessage());
    }

    @Test
    void prependOfANegativeDurationIsCaught() {
        // Arrange
        ContractCheck check = namedCheck(
                BrokenRepositoryList.AcceptsNegativeDurationOnPushRepository::new,
                UNSUPPORTED_ELEMENT);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains("prepend") || error.getMessage().contains("push"),
                error.getMessage());
    }

    @Test
    void failureMessageNamesTheRule() {
        // Arrange
        ContractCheck check = namedCheck(BrokenRepositoryList.PrependAppendsRepository::new,
                "repository.list.existingList");

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().startsWith("rule repository.list.existingList: "));
    }
}

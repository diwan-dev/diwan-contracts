// --- about start ---
// desc: Tests the list checks of the source kit: a correct source passes every one and a failing
// check reports its rule name. The broken sources are rows in BrokenSourceList.
// outline: SourceListKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class SourceListKitTest {

    private static final String LIST_PREFIX = BrokenSourceList.LIST_PREFIX;

    private static List<ContractCheck> listChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(LIST_PREFIX))
                .collect(Collectors.toList());
    }

    @Test
    void listChecksHoldAtLeastOneCheck() {
        // Act
        List<ContractCheck> checks = listChecks(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
    }

    @Test
    void everyListCheckPassesOnACorrectSource() {
        // Act and Assert
        for (ContractCheck check : listChecks(InMemoryConfigSource::new)) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void listCheckNamesAreUnique() {
        // Act
        List<String> names = listChecks(InMemoryConfigSource::new).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(names.size(), new TreeSet<>(names).size());
    }

    @Test
    void brokenSourceFailureMessageNamesTheRule() {
        // Arrange
        ContractCheck check = listChecks(BrokenSourceList.CommaSplitSource::new).stream()
                .filter(candidate -> candidate.name().equals(LIST_PREFIX + "noCommaSplit"))
                .findFirst()
                .orElseThrow();

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().startsWith("rule " + check.name() + ": "));
    }
}

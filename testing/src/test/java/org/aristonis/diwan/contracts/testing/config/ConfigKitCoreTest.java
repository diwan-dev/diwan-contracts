// --- about start ---
// desc: Tests the kit core through ConfigSourceContract: factory, check list and failures.
// outline: ConfigKitCoreTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigKitCoreTest {

    private static final String SECRET_MESSAGE = "secret-value-42";
    private static final String NAME_PREFIX = "source.";
    private static final String LOCALE_RULE = "source.typed.enumTurkishLocale";

    private static final IllegalStateException BROKEN = new IllegalStateException(SECRET_MESSAGE);

    private static final Function<Map<String, String>, ConfigSource> THROWING_FACTORY = entries -> {
        throw BROKEN;
    };

    static Stream<ContractCheck> checksOfThrowingFactory() {
        return new ConfigSourceContract(THROWING_FACTORY).checks().stream();
    }

    @Test
    void nullFactoryIsRefused() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> new ConfigSourceContract(factory));
    }

    @Test
    void checksListIsUnmodifiable() {
        // Arrange
        List<ContractCheck> checks = new ConfigSourceContract(InMemoryConfigSource::new).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.add(null));
        assertThrows(UnsupportedOperationException.class, checks::clear);
    }

    @Test
    void checksListHoldsAtLeastOneCheck() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(InMemoryConfigSource::new);

        // Act
        List<ContractCheck> checks = contract.checks();

        // Assert
        assertFalse(checks.isEmpty());
    }

    @ParameterizedTest
    @MethodSource("checksOfThrowingFactory")
    void everyCheckHasANonEmptySourceName(ContractCheck check) {
        // Act
        String name = check.name();

        // Assert
        assertNotNull(name);
        assertFalse(name.trim().isEmpty());
        assertTrue(name.startsWith(NAME_PREFIX));
    }

    @ParameterizedTest
    @MethodSource("checksOfThrowingFactory")
    void unexpectedRuntimeExceptionFailsTheCheckWithItsClassOnly(ContractCheck check) {
        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
        assertTrue(failure.getMessage().contains(IllegalStateException.class.getName()));
        assertFalse(failure.getMessage().contains(SECRET_MESSAGE));
        assertNotSame(BROKEN, rootOf(failure));
        Throwable placeholder = failure.getCause();
        assertNotNull(placeholder);
        assertEquals("threw " + IllegalStateException.class.getName(), placeholder.getMessage());
        assertArrayEquals(BROKEN.getStackTrace(), placeholder.getStackTrace());
        assertNull(placeholder.getCause());
        assertEquals(0, placeholder.getSuppressed().length);
    }

    @ParameterizedTest
    @MethodSource("checksOfThrowingFactory")
    void runnerFailureTraceHasNoImplementationMessage(ContractCheck check) {
        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET_MESSAGE);
    }

    @Test
    void verifyAllListsEveryFailedRuleByNameOnItsOwnLine() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(THROWING_FACTORY);
        List<ContractCheck> checks = contract.checks().stream()
                .filter(check -> !LOCALE_RULE.equals(check.name()))
                .collect(Collectors.toList());

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        List<String> lines = List.of(failure.getMessage().split("\n"));
        assertFalse(failure.getMessage().contains(SECRET_MESSAGE));
        assertEquals(checks.size() + 1, lines.size());
        for (ContractCheck check : checks) {
            String prefix = "rule " + check.name() + ":";
            assertTrue(lines.stream().anyMatch(line -> line.startsWith(prefix)));
        }
    }

    @Test
    void verifyAllLeavesOutTheLocaleCheckButChecksListsIt() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(THROWING_FACTORY);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        assertTrue(contract.checks().stream().anyMatch(check -> LOCALE_RULE.equals(check.name())));
        assertFalse(failure.getMessage().contains(LOCALE_RULE));
    }

    @Test
    void verifyAllPassesForACorrectSource() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(InMemoryConfigSource::new);

        // Act and Assert
        assertDoesNotThrow(contract::verifyAll);
    }

    private static Throwable rootOf(Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}

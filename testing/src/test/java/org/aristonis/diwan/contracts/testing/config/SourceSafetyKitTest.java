// --- about start ---
// desc: Tests the safety checks of the source kit against a correct source, their stable names and
// the traces of a failing source; the broken sources are rows in BrokenSourceSafety.
// outline: SourceSafetyKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class SourceSafetyKitTest {

    private static final String GROUP = "source.safety.";
    private static final String SECRET = BrokenSourceSafety.SECRET;

    private static ContractCheck named(
            Function<Map<String, String>, ? extends ConfigSource> factory, String name) {
        return safetyChecks(factory).stream()
                .filter(check -> check.name().equals(name))
                .findFirst()
                .orElseThrow(AssertionError::new);
    }

    private static List<ContractCheck> safetyChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> found = new ArrayList<>();
        for (ContractCheck check : new ConfigSourceContract(factory).checks()) {
            if (check.name().startsWith(GROUP)) {
                found.add(check);
            }
        }
        return found;
    }

    private static List<String> failedRules(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<String> failed = new ArrayList<>();
        for (ContractCheck check : safetyChecks(factory)) {
            try {
                check.run();
            } catch (AssertionError failure) {
                assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
                failed.add(check.name());
            }
        }
        return failed;
    }

    @Test
    void correctSourcePassesEverySafetyCheck() {
        // Arrange
        List<ContractCheck> checks = safetyChecks(InMemoryConfigSource::new);

        // Act
        List<String> failed = failedRules(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
        assertTrue(failed.isEmpty());
    }

    @Test
    void safetyCheckNamesAreStable() {
        // Act
        List<String> names = new ArrayList<>();
        safetyChecks(InMemoryConfigSource::new).forEach(check -> names.add(check.name()));

        // Assert
        assertEquals(List.of(
                GROUP + "neverNull",
                GROUP + "nullArgumentsRefused",
                GROUP + "malformedKeyRefused",
                GROUP + "malformedPrefixRefused",
                GROUP + "keysUnmodifiable",
                GROUP + "toStringHidesValues",
                GROUP + "concurrentReads"), names);
    }

    @Test
    void everyBrokenSafetySourceFailsWithTheRuleNamedInTheMessage() {
        // Arrange
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> rows =
                BrokenSourceSafety.cases();

        // Act and Assert
        for (BrokenCase<Function<Map<String, String>, ? extends ConfigSource>> row : rows) {
            assertFalse(failedRules(row.factory()).isEmpty(), row.name());
        }
    }

    @Test
    void failureOfAThrowingFactoryNamesTheRuleAndNotTheMessage() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = entries -> {
            throw new IllegalStateException(SECRET);
        };

        // Act
        for (ContractCheck check : safetyChecks(factory)) {
            AssertionError failure = null;
            try {
                check.run();
            } catch (AssertionError caught) {
                failure = caught;
            }

            // Assert
            assertNotNull(failure);
            assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
            assertFalse(failure.getMessage().contains(SECRET));
        }
    }

    @Test
    void configErrorCheckTraceHasNoImplementationMessage() {
        // Arrange
        ContractCheck check = named(
                BrokenSourceSafety.ThrowingGetSource::new, GROUP + "malformedKeyRefused");

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    @Test
    void unmodifiableKeysCheckTraceHasNoImplementationMessage() {
        // Arrange
        ContractCheck check = named(
                BrokenSourceSafety.LeakyKeysSource::new, GROUP + "keysUnmodifiable");

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().contains(IllegalStateException.class.getName()));
        KitFailureTrace.assertNoValue(failure, SECRET);
    }
}

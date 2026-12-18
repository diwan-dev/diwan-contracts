// --- about start ---
// desc: Tests the typed-read checks of the source kit: a correct source passes every one, a
// failing check reports its rule without quoting a value, locale checks restore the default
// locale and every check builds its own source. The broken sources are rows in BrokenSourceTyped.
// outline: SourceTypedKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class SourceTypedKitTest {

    private static final String PREFIX = "source.typed.";

    private static List<ContractCheck> typedChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    private static List<ContractCheck> allChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks();
    }

    private static ContractCheck check(
            Function<Map<String, String>, ? extends ConfigSource> factory, String rule) {
        return allChecks(factory).stream()
                .filter(check -> check.name().equals(rule))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check " + rule));
    }

    static Stream<ContractCheck> checksOfCorrectSource() {
        return typedChecks(InMemoryConfigSource::new).stream();
    }

    @Test
    void correctSourceHasTypedChecks() {
        // Act
        List<ContractCheck> checks = typedChecks(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
        Set<String> names = new HashSet<>();
        for (ContractCheck check : checks) {
            assertTrue(names.add(check.name()), "duplicate name " + check.name());
        }
    }

    @ParameterizedTest
    @MethodSource("checksOfCorrectSource")
    void correctSourcePassesEveryTypedCheck(ContractCheck check) {
        // Act and Assert
        check.run();
    }

    @Test
    void invalidValueExceptionDetailNeverQuotesTheValue() {
        // Arrange
        ContractCheck check = check(
                BrokenSourceTyped.mutant(BrokenSourceTyped.INVALID_VALUE_QUOTED),
                PREFIX + "invalidIsValueFree");

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertFalse(failure.getMessage().contains("s3cr3t"));
    }

    @Test
    void turkishLocaleCheckRestoresTheDefaultLocale() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            ContractCheck passing = check(InMemoryConfigSource::new, PREFIX + "enumTurkishLocale");
            ContractCheck failing = check(
                    BrokenSourceTyped.enumUpperCasedByLocale(),
                    PREFIX + "enumTurkishLocale");

            // Act
            passing.run();
            assertEquals(Locale.GERMANY, Locale.getDefault());
            assertThrows(AssertionError.class, failing::run);

            // Assert
            assertEquals(Locale.GERMANY, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void everyCheckBuildsItsOwnSourceFromTheFactory() {
        // Arrange
        AtomicInteger builds = new AtomicInteger();
        Function<Map<String, String>, ConfigSource> counting = entries -> {
            builds.incrementAndGet();
            return new InMemoryConfigSource(entries);
        };

        // Act
        List<ContractCheck> checks = typedChecks(counting);
        checks.forEach(ContractCheck::run);

        // Assert
        assertTrue(builds.get() >= checks.size());
    }

    @Test
    void factoryReturningNullFailsEveryCheck() {
        // Arrange
        Function<Map<String, String>, ConfigSource> nullFactory = entries -> null;

        // Act and Assert
        for (ContractCheck check : typedChecks(nullFactory)) {
            AssertionError failure = assertThrows(AssertionError.class, check::run);
            assertNotNull(failure.getMessage());
            assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
        }
    }
}

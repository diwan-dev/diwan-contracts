// --- about start ---
// desc: Tests the typed-read checks of the source kit against a correct and broken sources.
// outline: SourceTypedKitTest, Mutant, Hook
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class SourceTypedKitTest {

    private static final String PREFIX = "source.typed.";

    /** Decides one typed read; returns null to leave the read to the correct default. */
    private interface Hook {
        Optional<?> apply(String key, Class<?> type, String text);
    }

    /** A source that replaces the generic typed read for the reads its hook chooses. */
    private static final class Mutant extends InMemoryConfigSource {
        private final Hook hook;

        Mutant(Map<String, String> entries, Hook hook) {
            super(entries);
            this.hook = hook;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<T> get(String key, Class<T> type) {
            Optional<?> decided = hook.apply(key, type, get(key).orElse(null));
            return decided != null ? (Optional<T>) decided : super.get(key, type);
        }
    }

    private static Function<Map<String, String>, ConfigSource> mutant(Hook hook) {
        return entries -> new Mutant(entries, hook);
    }

    private static Optional<?> enumByName(Class<?> type, String text, boolean isFolded) {
        for (Object constant : type.getEnumConstants()) {
            String name = ((Enum<?>) constant).name();
            if (isFolded ? name.equalsIgnoreCase(text) : name.equals(text.toUpperCase())) {
                return Optional.of(constant);
            }
        }
        throw new DiwanContractsConfigValueInvalidException("app.value", type);
    }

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

    static Stream<Arguments> brokenSources() {
        return Stream.of(
                Arguments.of("source.grammar.durationForms", mutant((key, type, text) ->
                        type == Duration.class && "5s".equals(text)
                                ? Optional.of(Duration.ofSeconds(5)) : null)),
                Arguments.of("source.grammar.intForms", mutant((key, type, text) ->
                        type == int.class && text != null && text.matches("\\+[0-9]+")
                                ? Optional.of(Integer.parseInt(text)) : null)),
                Arguments.of("source.grammar.intForms", mutant((key, type, text) ->
                        type == int.class && text != null && text.trim().matches("-?[0-9]+")
                                ? Optional.of(Integer.parseInt(text.trim())) : null)),
                Arguments.of("source.typed.doubleGrammar", mutant((key, type, text) ->
                        type == double.class && "NaN".equals(text)
                                ? Optional.of(Double.NaN) : null)),
                Arguments.of("source.grammar.booleanForms", mutant((key, type, text) ->
                        type == boolean.class && "yes".equals(text)
                                ? Optional.of(Boolean.TRUE) : null)),
                Arguments.of("source.typed.storedDecimalText", mutant((key, type, text) -> {
                    if (type == double.class && text != null && text.indexOf('E') >= 0) {
                        throw new DiwanContractsConfigValueInvalidException(key, type);
                    }
                    return null;
                })),
                Arguments.of("source.typed.durationIso", mutant((key, type, text) -> {
                    if (type == Duration.class && "PT99999999999999999999S".equals(text)) {
                        throw new ArithmeticException("long overflow");
                    }
                    return null;
                })),
                Arguments.of("source.typed.durationIso", mutant((key, type, text) ->
                        type == Duration.class && "P999999999999999999D".equals(text)
                                ? Optional.of(Duration.ofSeconds(Long.MAX_VALUE)) : null)),
                Arguments.of("source.typed.enumTurkishLocale", mutant((key, type, text) ->
                        type.isEnum() && text != null ? enumByName(type, text, false) : null)),
                Arguments.of("source.typed.enumMatch", mutant((key, type, text) ->
                        type.isEnum() && text != null ? enumByName(type, text, true) : null)),
                Arguments.of("source.typed.enumMatch", mutant((key, type, text) ->
                        type.isEnum() && text != null && text.indexOf('\u212A') >= 0
                                ? enumByName(type, text, true) : null)),
                Arguments.of("source.typed.enumTurkishLocale", mutant((key, type, text) ->
                        type.isEnum() && text != null && text.indexOf('\u212A') >= 0
                                ? enumByName(type, text, true) : null)),
                Arguments.of("source.typed.booleanAsciiFold", mutant((key, type, text) ->
                        type == boolean.class && "fal\u017Fe".equals(text)
                                ? Optional.of(Boolean.FALSE) : null)),
                Arguments.of("source.typed.storedNullIsEmpty", mutant((key, type, text) -> {
                    if (text == null && type == Duration.class) {
                        throw new DiwanContractsConfigKeyMissingException(key);
                    }
                    return null;
                })),
                Arguments.of("source.typed.storedNullIsEmpty", mutant((key, type, text) ->
                        text == null && type == boolean.class
                                ? Optional.of(Boolean.FALSE) : null)),
                Arguments.of("source.typed.longGrammar", mutant((key, type, text) ->
                        type == long.class && "30\n".equals(text)
                                ? Optional.of(30L) : null)),
                Arguments.of("source.grammar.durationForms", mutant((key, type, text) ->
                        type == Duration.class && "PT1,5S".equals(text)
                                ? Optional.of(Duration.ofMillis(1500)) : null)),
                Arguments.of("source.typed.invalidIsValueFree", mutant((key, type, text) -> {
                    if (type == int.class && text != null && !text.matches("-?[0-9]+")) {
                        throw new IllegalArgumentException("bad value " + text);
                    }
                    return null;
                })),
                Arguments.of("source.typed.unsupportedType", mutant((key, type, text) ->
                        text == null && type == List.class ? Optional.empty() : null)),
                Arguments.of("source.typed.missingIsEmpty", mutant((key, type, text) -> {
                    if (text == null && type == int.class) {
                        throw new DiwanContractsConfigKeyMissingException(key);
                    }
                    return null;
                })));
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

    @ParameterizedTest
    @MethodSource("brokenSources")
    void brokenSourceFailsTheMatchingCheckByName(
            String rule, Function<Map<String, String>, ConfigSource> factory) {
        // Arrange
        ContractCheck check = check(factory, rule);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().startsWith("rule " + rule + ":"));
    }

    @Test
    void invalidValueExceptionDetailNeverQuotesTheValue() {
        // Arrange
        ContractCheck check = check(mutant((key, type, text) -> {
            if (type == int.class && text != null && !text.matches("-?[0-9]+")) {
                throw new IllegalArgumentException("bad value " + text);
            }
            return null;
        }), PREFIX + "invalidIsValueFree");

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
                    mutant((key, type, text) ->
                            type.isEnum() && text != null ? enumByName(type, text, false) : null),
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

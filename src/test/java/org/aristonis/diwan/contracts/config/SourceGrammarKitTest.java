// --- about start ---
// desc: Tests the versioned grammar checks of the source kit against a correct and broken sources.
// outline: SourceGrammarKitTest, Hook, Mutant
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class SourceGrammarKitTest {

    private static final String PREFIX = "source.grammar.";
    private static final String INT_FORMS = PREFIX + "intForms";
    private static final String STABLE_INT = "source.typed.intGrammar";
    private static final String STABLE_DURATION = "source.typed.durationIso";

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

    private static List<ContractCheck> grammarChecks(List<ContractCheck> all) {
        return all.stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    private static List<ContractCheck> sourceChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks();
    }

    static Stream<ContractCheck> checksOfCorrectSource() {
        return grammarChecks(sourceChecks(InMemoryConfigSource::new)).stream();
    }

    @ParameterizedTest
    @MethodSource("checksOfCorrectSource")
    void correctSourcePassesEveryGrammarCheck(ContractCheck check) {
        // Act and Assert
        check.run();
    }

    @Test
    void grammarCheckNamesAreTheSixRulesAndFilterByPrefix() {
        // Act
        List<String> names = grammarChecks(sourceChecks(InMemoryConfigSource::new)).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(Arrays.asList(
                PREFIX + "intForms", PREFIX + "longForms", PREFIX + "doubleForms",
                PREFIX + "booleanForms", PREFIX + "durationForms",
                PREFIX + "storedDecimalIsNotInteger"), names);
        assertEquals(names.size(), new LinkedHashSet<>(names).size());
    }

    @Test
    void sourceThatAcceptsAPlusSignFailsOnlyTheVersionedIntCheck() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = mutant((key, type, text) ->
                type == int.class && text != null && text.matches("\\+[0-9]+")
                        ? Optional.of(Integer.parseInt(text.substring(1))) : null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(sourceChecks(factory));

        // Assert
        assertEquals(Collections.singleton(INT_FORMS), failed);
    }

    @Test
    void sourceThatAcceptsOtherScriptDigitsFailsAStableCheck() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = mutant((key, type, text) ->
                type == int.class && "٣".equals(text) ? Optional.of(3) : null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(sourceChecks(factory));

        // Assert
        assertTrue(failed.contains(STABLE_INT));
        assertFalse(failed.contains(INT_FORMS));
    }

    @Test
    void sourceThatAcceptsP1DTFailsTheStableDurationCheck() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = mutant((key, type, text) ->
                type == Duration.class && "P1DT".equals(text)
                        ? Optional.of(Duration.ofDays(1)) : null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(sourceChecks(factory));

        // Assert
        assertTrue(failed.contains(STABLE_DURATION));
        assertTrue(grammarChecks(sourceChecks(factory)).stream()
                .noneMatch(check -> failed.contains(check.name())));
    }

    @Test
    void sourceThatAcceptsTheTenDigitFractionFailsTheStableDurationCheck() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = mutant((key, type, text) ->
                type == Duration.class && "PT0.1234567891S".equals(text)
                        ? Optional.of(Duration.ofNanos(123456789L)) : null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(sourceChecks(factory));

        // Assert
        assertTrue(failed.contains(STABLE_DURATION));
        assertTrue(grammarChecks(sourceChecks(factory)).stream()
                .noneMatch(check -> failed.contains(check.name())));
    }

    @Test
    void repositoryKitHoldsTheSameGrammarChecks() {
        // Arrange
        List<String> fromSource = grammarChecks(sourceChecks(InMemoryConfigSource::new)).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Act
        List<ContractCheck> fromRepository = grammarChecks(
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Assert
        assertEquals(fromSource, fromRepository.stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList()));
        fromRepository.forEach(ContractCheck::run);
    }
}

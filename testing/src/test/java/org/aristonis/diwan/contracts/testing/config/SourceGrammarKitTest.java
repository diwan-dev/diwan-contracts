// --- about start ---
// desc: Tests the versioned grammar checks of the source kit against a correct source and their
// match with the repository kit; the broken sources are rows in BrokenSourceGrammar.
// outline: SourceGrammarKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
class SourceGrammarKitTest {

    private static final String PREFIX = "source.grammar.";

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

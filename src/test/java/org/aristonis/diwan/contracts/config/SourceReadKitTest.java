// --- about start ---
// desc: Tests the read rules of the kit: a correct source passes and one broken source per rule
// fails.
// outline: SourceReadKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SourceReadKitTest {

    private static final String READ_PREFIX = "source.read.";

    private static List<ContractCheck> readChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(READ_PREFIX))
                .collect(Collectors.toList());
    }

    static Stream<ContractCheck> correctSourceChecks() {
        return readChecks(InMemoryConfigSource::new).stream();
    }

    static Stream<Arguments> brokenSources() {
        return Stream.of(
                Arguments.of("source.read.missingIsEmpty",
                        (Function<Map<String, String>, ConfigSource>) NullForMissing::new),
                Arguments.of("source.read.emptyStringIsValue",
                        (Function<Map<String, String>, ConfigSource>) EmptyAsMissing::new),
                Arguments.of("source.read.textUnchanged",
                        (Function<Map<String, String>, ConfigSource>) Trimmed::new),
                Arguments.of("source.read.keysUnmodifiable",
                        (Function<Map<String, String>, ConfigSource>) ModifiableKeys::new),
                Arguments.of("source.read.keysOneLevelInOrder",
                        (Function<Map<String, String>, ConfigSource>) ReversedKeys::new),
                Arguments.of("source.read.keysEmptyPrefix",
                        (Function<Map<String, String>, ConfigSource>) EmptyPrefixEmpty::new),
                Arguments.of("source.read.requireMissing",
                        (Function<Map<String, String>, ConfigSource>) RequireEmptyString::new),
                Arguments.of("source.read.malformedKeys",
                        (Function<Map<String, String>, ConfigSource>) NoKeyValidation::new),
                Arguments.of("source.read.keysMalformedPrefix",
                        (Function<Map<String, String>, ConfigSource>) NoPrefixValidation::new),
                Arguments.of("source.read.nullKey",
                        (Function<Map<String, String>, ConfigSource>) NullKeyIsEmpty::new));
    }

    @Test
    void readChecksAreListed() {
        // Act
        List<ContractCheck> checks = readChecks(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
    }

    @ParameterizedTest
    @MethodSource("correctSourceChecks")
    void correctSourcePassesEveryReadCheck(ContractCheck check) {
        // Act and Assert
        assertDoesNotThrow(check::run);
    }

    @Test
    void nullArgumentCheckTraceHasNoImplementationMessage() {
        // Arrange
        String secret = "secret-value-42";
        ContractCheck check = readChecks(ThrowsOnNullKey::new).stream()
                .filter(candidate -> candidate.name().equals("source.read.nullKey"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check named source.read.nullKey"));

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        KitFailureTrace.assertNoValue(failure, secret);
    }

    @ParameterizedTest
    @MethodSource("brokenSources")
    void brokenSourceFailsTheMatchingCheck(
            String rule, Function<Map<String, String>, ConfigSource> factory) {
        // Arrange
        ContractCheck check = readChecks(factory).stream()
                .filter(candidate -> candidate.name().equals(rule))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check named " + rule));

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().contains(rule));
    }

    private static class NullForMissing extends InMemoryConfigSource {
        NullForMissing(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            Optional<String> value = super.get(key);
            return value.isPresent() ? value : null;
        }
    }

    private static class EmptyAsMissing extends InMemoryConfigSource {
        EmptyAsMissing(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return super.get(key).filter(text -> !text.isEmpty());
        }
    }

    private static class Trimmed extends InMemoryConfigSource {
        Trimmed(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return super.get(key).map(String::trim);
        }
    }

    private static class ModifiableKeys extends InMemoryConfigSource {
        ModifiableKeys(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            return new TreeSet<>(super.keys(prefix));
        }
    }

    private static class ReversedKeys extends InMemoryConfigSource {
        ReversedKeys(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> reversed = new TreeSet<>(Collections.reverseOrder());
            reversed.addAll(super.keys(prefix));
            return Collections.unmodifiableSet(reversed);
        }
    }

    private static class EmptyPrefixEmpty extends InMemoryConfigSource {
        EmptyPrefixEmpty(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> names = super.keys(prefix);
            return prefix.isEmpty() ? Collections.<String>emptySet() : names;
        }
    }

    private static class RequireEmptyString extends InMemoryConfigSource {
        RequireEmptyString(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public String require(String key) {
            return get(key).orElse("");
        }
    }

    private static class NoKeyValidation extends InMemoryConfigSource {
        NoKeyValidation(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            try {
                return super.get(key);
            } catch (DiwanContractsConfigKeyMalformedException malformed) {
                return Optional.empty();
            }
        }
    }

    private static class NoPrefixValidation extends InMemoryConfigSource {
        NoPrefixValidation(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            try {
                return super.keys(prefix);
            } catch (DiwanContractsConfigKeyMalformedException malformed) {
                return Collections.emptySet();
            }
        }
    }

    private static class NullKeyIsEmpty extends InMemoryConfigSource {
        NullKeyIsEmpty(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return key == null ? Optional.empty() : super.get(key);
        }
    }

    private static class ThrowsOnNullKey extends InMemoryConfigSource {
        ThrowsOnNullKey(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            if (key == null) {
                throw new IllegalStateException("secret-value-42");
            }
            return super.get(key);
        }
    }
}

// --- about start ---
// desc: Tests the read checks of the source kit: a correct source passes every one and a failing
// check keeps secret values out of its trace. The broken sources are rows in BrokenSourceRead.
// outline: SourceReadKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

class SourceReadKitTest {

    private static final String READ_PREFIX = BrokenSourceRead.READ_PREFIX;

    private static List<ContractCheck> readChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(READ_PREFIX))
                .collect(Collectors.toList());
    }

    static Stream<ContractCheck> correctSourceChecks() {
        return readChecks(InMemoryConfigSource::new).stream();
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
        ContractCheck check = readChecks(BrokenSourceRead.ThrowsOnNullKey::new).stream()
                .filter(candidate -> candidate.name().equals(READ_PREFIX + "nullKey"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check named source.read.nullKey"));

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        KitFailureTrace.assertNoValue(failure, BrokenSourceRead.SECRET);
    }
}

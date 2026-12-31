// --- about start ---
// desc: Tests the keyed fail defaults of Failures: what reaches the two older methods and what is
//   refused before them.
// outline: FailuresDefaultsTest, badKeyedCalls, OlderFailures
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FailuresDefaultsTest {

    private static final String SECRET = "secret-value-42";
    private static final String ATTRIBUTE = "name";
    private static final String MESSAGE = "The name is too long.";
    private static final String KEY = "max.text";
    private static final Map<String, String> PARAMETERS = Collections.singletonMap("max", "3");

    @Test
    void keyedFailCallsTheOldFailOnceWithoutKeyAndParameters() {
        // Arrange
        OlderFailures failures = new OlderFailures();

        // Act
        failures.fail(MESSAGE, KEY, PARAMETERS);

        // Assert
        assertEquals(List.of(List.of(MESSAGE)), failures.calls);
    }

    @Test
    void keyedFailUnderAnAttributeCallsTheOldAttributeFailOnce() {
        // Arrange
        OlderFailures failures = new OlderFailures();

        // Act
        failures.fail(ATTRIBUTE, MESSAGE, KEY, PARAMETERS);

        // Assert
        assertEquals(List.of(List.of(ATTRIBUTE, MESSAGE)), failures.calls);
    }

    @Test
    void emptyMessageIsLeftToTheOldFail() {
        // Arrange
        OlderFailures failures = new OlderFailures();

        // Act
        failures.fail("", KEY, PARAMETERS);
        failures.fail(ATTRIBUTE, "", KEY, PARAMETERS);

        // Assert
        assertEquals(List.of(List.of(""), List.of(ATTRIBUTE, "")), failures.calls);
    }

    @ParameterizedTest
    @MethodSource("badKeyedCalls")
    void badKeyedCallThrowsAndNeverReachesTheOldFail(
            Consumer<Failures> call, Class<? extends RuntimeException> expected) {
        // Arrange
        OlderFailures failures = new OlderFailures();

        // Act
        RuntimeException thrown = assertThrows(expected, () -> call.accept(failures));

        // Assert
        assertTrue(failures.calls.isEmpty());
        assertFalse(String.valueOf(thrown.getMessage()).contains(SECRET));
    }

    static Stream<Arguments> badKeyedCalls() {
        Map<String, String> nullName = new LinkedHashMap<>();
        nullName.put("max", SECRET);
        nullName.put(null, SECRET);
        Map<String, String> nullValue = new LinkedHashMap<>();
        nullValue.put("max", SECRET);
        nullValue.put("min", null);
        Map<String, String> secret = Collections.singletonMap("max", SECRET);
        Class<NullPointerException> missing = NullPointerException.class;
        Class<IllegalArgumentException> illegal = IllegalArgumentException.class;
        return Stream.of(
                bad("null message", f -> f.fail(null, KEY, secret), missing),
                bad("null key", f -> f.fail(SECRET, null, secret), missing),
                bad("null map", f -> f.fail(SECRET, KEY, null), missing),
                bad("null name", f -> f.fail(SECRET, KEY, nullName), missing),
                bad("null value", f -> f.fail(SECRET, KEY, nullValue), missing),
                bad("empty key", f -> f.fail(SECRET, "", secret), illegal),
                bad("attribute form, null attribute",
                        f -> f.fail(null, SECRET, KEY, secret), missing),
                bad("attribute form, null message",
                        f -> f.fail(ATTRIBUTE, null, KEY, secret), missing),
                bad("attribute form, null key",
                        f -> f.fail(ATTRIBUTE, SECRET, null, secret), missing),
                bad("attribute form, null map",
                        f -> f.fail(ATTRIBUTE, SECRET, KEY, null), missing),
                bad("attribute form, null name",
                        f -> f.fail(ATTRIBUTE, SECRET, KEY, nullName), missing),
                bad("attribute form, null value",
                        f -> f.fail(ATTRIBUTE, SECRET, KEY, nullValue), missing),
                bad("attribute form, empty key",
                        f -> f.fail(ATTRIBUTE, SECRET, "", secret), illegal));
    }

    private static Arguments bad(
            String name, Consumer<Failures> call, Class<? extends RuntimeException> expected) {
        return Arguments.of(Named.of(name, call), expected);
    }

    private static final class OlderFailures implements Failures {

        private final List<List<String>> calls = new ArrayList<>();

        @Override
        public void fail(String message) {
            calls.add(List.of(message));
        }

        @Override
        public void fail(String attribute, String message) {
            calls.add(List.of(attribute, message));
        }
    }
}

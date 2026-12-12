// --- about start ---
// desc: Tests that every named typed read causes exactly one call of the generic typed read.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CountingSourceTest {

    private enum Mode {
        ON
    }

    /** Records the class of each generic typed read, then delegates to the default conversion. */
    private static final class CountingSource extends InMemoryConfigSource {
        private final List<Class<?>> types = new ArrayList<>();

        CountingSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            types.add(type);
            return super.get(key, type);
        }
    }

    private static CountingSource counting() {
        Map<String, String> entries = new HashMap<>();
        entries.put("s", "x");
        entries.put("i", "1");
        entries.put("l", "2");
        entries.put("d", "1.5");
        entries.put("b", "true");
        entries.put("t", "PT1S");
        entries.put("e", "on");
        return new CountingSource(entries);
    }

    private static void assertOneCall(CountingSource source, Class<?> expected) {
        assertEquals(List.of(expected), source.types);
    }

    @Test
    void getStringCallsTheGenericReadOnceWithString() {
        // Arrange
        CountingSource source = counting();

        // Act
        source.getString("s");

        // Assert
        assertOneCall(source, String.class);
    }

    @Test
    void getIntCallsTheGenericReadOnceWithPrimitiveInt() {
        // Arrange
        CountingSource source = counting();

        // Act
        source.getInt("i");

        // Assert
        assertOneCall(source, int.class);
    }

    @Test
    void getLongCallsTheGenericReadOnceWithPrimitiveLong() {
        // Arrange
        CountingSource source = counting();

        // Act
        source.getLong("l");

        // Assert
        assertOneCall(source, long.class);
    }

    @Test
    void getDoubleCallsTheGenericReadOnceWithPrimitiveDouble() {
        // Arrange
        CountingSource source = counting();

        // Act
        source.getDouble("d");

        // Assert
        assertOneCall(source, double.class);
    }

    @Test
    void getBooleanCallsTheGenericReadOnceWithPrimitiveBoolean() {
        // Arrange
        CountingSource source = counting();

        // Act
        source.getBoolean("b");

        // Assert
        assertOneCall(source, boolean.class);
    }

    @Test
    void getDurationCallsTheGenericReadOnceWithDuration() {
        // Arrange
        CountingSource source = counting();

        // Act
        Optional<Duration> value = source.getDuration("t");

        // Assert
        assertOneCall(source, Duration.class);
        assertEquals(Optional.of(Duration.ofSeconds(1)), value);
    }

    @Test
    void getEnumCallsTheGenericReadOnceWithTheEnumClass() {
        // Arrange
        CountingSource source = counting();

        // Act
        Optional<Mode> value = source.getEnum("e", Mode.class);

        // Assert
        assertOneCall(source, Mode.class);
        assertEquals(Optional.of(Mode.ON), value);
    }

    @Test
    void aMissingKeyGivesEmptyWithOneCallAndNoError() {
        // Arrange
        CountingSource source = counting();

        // Act
        Optional<Integer> value = source.getInt("missing");

        // Assert
        assertEquals(Optional.empty(), value);
        assertOneCall(source, int.class);
    }
}

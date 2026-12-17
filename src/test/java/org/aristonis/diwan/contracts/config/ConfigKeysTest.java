// --- about start ---
// desc: Tests ConfigKeys: key and prefix checks, segment splitting and the list-shape test.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigKeysTest {

    private static final int LARGE_LIST_SIZE = 11;

    private static Set<String> names(String... values) {
        return new TreeSet<>(List.of(values));
    }

    private static void assertMalformed(
            DiwanContractsConfigKeyMalformedException error, String key) {
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(key, error.context().get("key"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "a.b.c", "cache.ttl", "a.0"})
    void requireKeyReturnsTheSameKeyWhenWellFormed(String key) {
        // Arrange and Act
        String result = ConfigKeys.requireKey(key);

        // Assert
        assertSame(key, result);
    }

    @Test
    void requireKeyRejectsNullWithNullPointerException() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigKeys.requireKey(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a..b", ".a", "a.", ".", "..", "a.b.", "a...b"})
    void requireKeyRejectsAnEmptyKeyOrSegmentAsMalformed(String key) {
        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requireKey(key));

        // Assert
        assertMalformed(error, key);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a", "a.b", "a.b.c"})
    void requirePrefixReturnsTheSamePrefixWhenEmptyOrWellFormed(String prefix) {
        // Arrange and Act
        String result = ConfigKeys.requirePrefix(prefix);

        // Assert
        assertSame(prefix, result);
    }

    @Test
    void requirePrefixRejectsNullWithNullPointerException() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigKeys.requirePrefix(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.", "a..b", ".a", ".", "a.b."})
    void requirePrefixRejectsAnEmptySegmentAsMalformedWithThePrefixInTheKeySlot(String prefix) {
        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requirePrefix(prefix));

        // Assert
        assertMalformed(error, prefix);
    }

    @Test
    void segmentsSplitsAKeyOnDots() {
        // Act
        List<String> result = ConfigKeys.segments("a.b.c");

        // Assert
        assertEquals(List.of("a", "b", "c"), result);
    }

    @Test
    void segmentsOfASingleSegmentKeyHoldThatSegment() {
        // Act
        List<String> result = ConfigKeys.segments("a");

        // Assert
        assertEquals(List.of("a"), result);
    }

    @Test
    void segmentsReturnsAnUnmodifiableList() {
        // Arrange
        List<String> result = ConfigKeys.segments("a.b.c");

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> result.add("d"));
        assertThrows(UnsupportedOperationException.class, () -> result.set(0, "x"));
        assertThrows(UnsupportedOperationException.class, () -> result.remove(0));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"a..b", ".a", "a.", "."})
    void segmentsRejectsANullOrMalformedKey(String key) {
        // Act and Assert
        if (key == null) {
            assertThrows(NullPointerException.class, () -> ConfigKeys.segments(key));
            return;
        }
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.segments(key));
        assertMalformed(error, key);
    }

    @Test
    void listSizeOfAnEmptySetIsZero() {
        // Act
        OptionalInt result = ConfigKeys.listSize(names());

        // Assert
        assertEquals(OptionalInt.of(0), result);
    }

    @Test
    void listSizeOfThreeCanonicalIndexesIsThree() {
        // Act
        OptionalInt result = ConfigKeys.listSize(names("0", "1", "2"));

        // Assert
        assertEquals(OptionalInt.of(3), result);
    }

    @Test
    void listSizeOfElevenCanonicalIndexesIsElevenInAnyOrder() {
        // Arrange
        List<String> indexes = new ArrayList<>();
        for (int index = 0; index < LARGE_LIST_SIZE; index++) {
            indexes.add(Integer.toString(index));
        }

        // Act
        OptionalInt result = ConfigKeys.listSize(new TreeSet<>(indexes));

        // Assert
        assertEquals(OptionalInt.of(LARGE_LIST_SIZE), result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0,2", "01", "-1", "0,x", "0,1,10", "x", "1", "0,0.5",
        "٠,١", "0,١", " 0", "+0"})
    void listSizeIsEmptyWhenTheNamesAreNotCanonicalIndexes(String joined) {
        // Arrange
        Set<String> childNames = names(joined.split(","));

        // Act
        OptionalInt result = ConfigKeys.listSize(childNames);

        // Assert
        assertFalse(result.isPresent());
    }

    @Test
    void listSizeRejectsNullWithNullPointerException() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigKeys.listSize(null));
    }

    @Test
    void theClassIsFinalWithAPrivateConstructor() throws NoSuchMethodException {
        // Arrange
        Constructor<?>[] constructors = ConfigKeys.class.getDeclaredConstructors();

        // Act and Assert
        assertTrue(Modifier.isFinal(ConfigKeys.class.getModifiers()));
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
    }
}

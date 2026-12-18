// --- about start ---
// desc: Tests ConfigKeys: key and prefix checks, depth limit, segment splitting, list shape.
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
import java.util.Collections;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigKeysTest {

    private static final int LARGE_LIST_SIZE = 11;
    private static final int DEFAULT_LIMIT = ConfigSource.DEFAULT_MAX_KEY_DEPTH;
    private static final int LOWEST_LIMIT = 3;
    private static final int HIGHEST_LIMIT = 1024;

    private static String keyOf(int segments) {
        return String.join(".", Collections.nCopies(segments, "a"));
    }

    private static void assertTooDeep(
            DiwanContractsConfigKeyTooDeepException error, int depth, int limit) {
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(depth, error.context().get("depth"));
        assertEquals(limit, error.context().get("limit"));
    }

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
    void requireKeyAcceptsExactlyTheDefaultNumberOfSegments() {
        // Arrange
        String key = keyOf(DEFAULT_LIMIT);

        // Act
        String result = ConfigKeys.requireKey(key);

        // Assert
        assertSame(key, result);
    }

    @Test
    void requireKeyRefusesOneSegmentOverTheDefaultWithDepthAndLimit() {
        // Arrange
        String key = keyOf(DEFAULT_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requireKey(key));

        // Assert
        assertTooDeep(error, DEFAULT_LIMIT + 1, DEFAULT_LIMIT);
    }

    @Test
    void requirePrefixAcceptsAPrefixAtTheDefaultLimit() {
        // Arrange
        String prefix = keyOf(DEFAULT_LIMIT);

        // Act
        String result = ConfigKeys.requirePrefix(prefix);

        // Assert
        assertSame(prefix, result);
    }

    @Test
    void requirePrefixRefusesOneSegmentOverTheDefaultWithDepthAndLimit() {
        // Arrange
        String prefix = keyOf(DEFAULT_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requirePrefix(prefix));

        // Assert
        assertTooDeep(error, DEFAULT_LIMIT + 1, DEFAULT_LIMIT);
    }

    @ParameterizedTest
    @ValueSource(ints = {LOWEST_LIMIT, DEFAULT_LIMIT, HIGHEST_LIMIT})
    void theTwoArgumentFormsAcceptAKeyAndAPrefixAtTheLimit(int limit) {
        // Arrange
        String key = keyOf(limit);

        // Act and Assert
        assertSame(key, ConfigKeys.requireKey(key, limit));
        assertSame(key, ConfigKeys.requirePrefix(key, limit));
    }

    @ParameterizedTest
    @ValueSource(ints = {LOWEST_LIMIT, DEFAULT_LIMIT, HIGHEST_LIMIT})
    void theTwoArgumentFormsRefuseAKeyAndAPrefixOneOverTheLimit(int limit) {
        // Arrange
        String key = keyOf(limit + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException keyError =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requireKey(key, limit));
        DiwanContractsConfigKeyTooDeepException prefixError =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requirePrefix(key, limit));

        // Assert
        assertTooDeep(keyError, limit + 1, limit);
        assertTooDeep(prefixError, limit + 1, limit);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, LOWEST_LIMIT - 1, HIGHEST_LIMIT + 1})
    void aLimitOutsideTheAllowedRangeIsAnIllegalArgument(int limit) {
        // Act and Assert
        assertThrows(IllegalArgumentException.class, () -> ConfigKeys.requireKey("a", limit));
        assertThrows(IllegalArgumentException.class, () -> ConfigKeys.requirePrefix("a", limit));
        assertThrows(IllegalArgumentException.class, () -> ConfigKeys.requirePrefix("", limit));
    }

    @Test
    void theTwoArgumentFormsRejectNullWithNullPointerException() {
        // Act and Assert
        assertThrows(
                NullPointerException.class, () -> ConfigKeys.requireKey(null, DEFAULT_LIMIT));
        assertThrows(
                NullPointerException.class, () -> ConfigKeys.requirePrefix(null, DEFAULT_LIMIT));
    }

    @Test
    void aKeyThatIsMalformedAndTooDeepIsReportedAsMalformed() {
        // Arrange
        String key = keyOf(DEFAULT_LIMIT + 5) + "..a";

        // Act
        DiwanContractsConfigKeyMalformedException keyError =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requireKey(key));
        DiwanContractsConfigKeyMalformedException prefixError =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requirePrefix(key, LOWEST_LIMIT));

        // Assert
        assertMalformed(keyError, key);
        assertMalformed(prefixError, key);
    }

    @ParameterizedTest
    @ValueSource(ints = {LOWEST_LIMIT, DEFAULT_LIMIT, HIGHEST_LIMIT})
    void theEmptyPrefixIsValidAtEveryLimit(int limit) {
        // Act
        String result = ConfigKeys.requirePrefix("", limit);

        // Assert
        assertEquals("", result);
    }

    @Test
    void theEmptyKeyIsMalformedNotTooDeep() {
        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requireKey("", LOWEST_LIMIT));

        // Assert
        assertMalformed(error, "");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a+b", "x(1)", "$1", "a b", "\u00e9\u0661", "{x}"})
    void oddCharactersAreCountedAsPlainSegments(String odd) {
        // Arrange
        String atLimit = String.join(".", Collections.nCopies(LOWEST_LIMIT, odd));
        String overLimit = atLimit + "." + odd;

        // Act
        String result = ConfigKeys.requireKey(atLimit, LOWEST_LIMIT);
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requireKey(overLimit, LOWEST_LIMIT));

        // Assert
        assertSame(atLimit, result);
        assertTooDeep(error, LOWEST_LIMIT + 1, LOWEST_LIMIT);
    }

    @Test
    void theDepthErrorNeverCarriesTheKey() {
        // Arrange
        String key = keyOf(DEFAULT_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigKeys.requireKey(key));

        // Assert
        assertFalse(error.context().containsKey("key"));
        assertFalse(error.getMessage().contains(key));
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

    @Test
    void joinReturnsTheKeyWhenThePrefixIsEmpty() {
        // Act
        String result = ConfigKeys.join("", "a.b");

        // Assert
        assertEquals("a.b", result);
    }

    @Test
    void joinPutsADotBetweenAPrefixAndAKey() {
        // Act and Assert
        assertEquals("a.b", ConfigKeys.join("a", "b"));
        assertEquals("a.b.c.d", ConfigKeys.join("a.b", "c.d"));
    }

    @Test
    void joinWithAnEmptyKeyUnderAPrefixGivesAMalformedKey() {
        // Act
        String joined = ConfigKeys.join("a.b", "");
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigKeys.requireKey(joined));

        // Assert
        assertEquals("a.b.", joined);
        assertMalformed(error, "a.b.");
    }

    @Test
    void joinRejectsANullPrefixNamingTheParameter() {
        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> ConfigKeys.join(null, "a"));

        // Assert
        assertEquals("prefix", error.getMessage());
    }

    @Test
    void joinRejectsANullKeyNamingTheParameter() {
        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> ConfigKeys.join("a", null));

        // Assert
        assertEquals("key", error.getMessage());
    }

    @Test
    void joinPrefixReturnsTheChildWhenThePrefixIsEmpty() {
        // Act and Assert
        assertEquals("a.b", ConfigKeys.joinPrefix("", "a.b"));
    }

    @Test
    void joinPrefixReturnsThePrefixWhenTheChildIsEmpty() {
        // Act and Assert
        assertEquals("a.b", ConfigKeys.joinPrefix("a.b", ""));
        assertEquals("", ConfigKeys.joinPrefix("", ""));
    }

    @Test
    void joinPrefixPutsADotBetweenAPrefixAndAChild() {
        // Act and Assert
        assertEquals("a.b", ConfigKeys.joinPrefix("a", "b"));
        assertEquals("a.b.c.d", ConfigKeys.joinPrefix("a.b", "c.d"));
    }

    @Test
    void joinPrefixRejectsANullPrefixNamingTheParameter() {
        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> ConfigKeys.joinPrefix(null, "a"));

        // Assert
        assertEquals("prefix", error.getMessage());
    }

    @Test
    void joinPrefixRejectsANullChildNamingTheParameter() {
        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> ConfigKeys.joinPrefix("a", null));

        // Assert
        assertEquals("child", error.getMessage());
    }
}

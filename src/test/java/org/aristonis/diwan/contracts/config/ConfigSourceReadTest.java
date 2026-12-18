// --- about start ---
// desc: Tests the ConfigSource read rules through the in-memory test source.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigSourceReadTest {

    private static InMemoryConfigSource source(String... keysAndValues) {
        Map<String, String> entries = new HashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            entries.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return new InMemoryConfigSource(entries);
    }

    private static InMemoryConfigSource treeSource() {
        return source("a.b.x", "1", "a.b.y.z", "2", "a.c", "3");
    }

    private static void assertMalformed(
            DiwanContractsConfigKeyMalformedException error, String key) {
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(key, error.context().get("key"));
    }

    @Test
    void getReadsTheTextStoredUnderAKey() {
        // Arrange
        ConfigSource config = source("database.host", "db1");

        // Act
        Optional<String> host = config.get("database.host");

        // Assert
        assertEquals(Optional.of("db1"), host);
    }

    @Test
    void getGivesEmptyForAKeyWithNoValue() {
        // Arrange
        ConfigSource config = source("database.host", "db1");

        // Act
        Optional<String> port = config.get("database.port");

        // Assert
        assertEquals(Optional.empty(), port);
    }

    @Test
    void getGivesTheEmptyStringAsAValue() {
        // Arrange
        ConfigSource config = source("name", "");

        // Act
        Optional<String> name = config.get("name");

        // Assert
        assertEquals(Optional.of(""), name);
    }

    @Test
    void getGivesTheTextUnchangedWithSpacesAndCase() {
        // Arrange
        ConfigSource config = source("k", " a B ");

        // Act
        Optional<String> text = config.get("k");

        // Assert
        assertEquals(Optional.of(" a B "), text);
    }

    @Test
    void getGivesEmptyForAStoredNull() {
        // Arrange
        ConfigSource config = source("k", null);

        // Act
        Optional<String> text = config.get("k");

        // Assert
        assertEquals(Optional.empty(), text);
    }

    @Test
    void getGivesEmptyForAPureBranchKey() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        Optional<String> text = config.get("a.b");

        // Assert
        assertEquals(Optional.empty(), text);
    }

    @Test
    void getWalksADottedKeyAsSegmentsNotAsAFlatLiteral() {
        // Arrange
        ConfigSource config = source("a.b", "1");

        // Act
        Optional<String> found = config.get("a.b");
        Optional<String> wrong = config.get("a");

        // Assert
        assertEquals(Optional.of("1"), found);
        assertEquals(Optional.empty(), wrong);
        assertEquals(Set.of("b"), config.keys("a"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a..b", ".a", "a."})
    void getRejectsAMalformedKeyAsUsageError(String key) {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> config.get(key));

        // Assert
        assertMalformed(error, key);
    }

    @Test
    void getRejectsANullKeyWithNullPointerException() {
        // Arrange
        ConfigSource config = treeSource();

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.get(null));
    }

    @Test
    void keysListsTheDirectChildrenInStringOrder() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        List<String> below = new ArrayList<>(config.keys("a"));
        List<String> belowB = new ArrayList<>(config.keys("a.b"));

        // Assert
        assertEquals(List.of("b", "c"), below);
        assertEquals(List.of("x", "y"), belowB);
    }

    @Test
    void keysOfTheEmptyPrefixListsTheFirstSegments() {
        // Arrange
        ConfigSource config = source("a.b", "1", "c.d", "2");

        // Act
        List<String> top = new ArrayList<>(config.keys(""));

        // Assert
        assertEquals(List.of("a", "c"), top);
    }

    @Test
    void keysOfTheEmptyPrefixGivesOnlyAForTheTreeKeys() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        Set<String> top = config.keys("");

        // Assert
        assertEquals(Set.of("a"), top);
    }

    @Test
    void keysSortsByStringOrderSoTenComesBeforeTwo() {
        // Arrange
        ConfigSource config = source("l.2", "x", "l.10", "y", "l.1", "z");

        // Act
        List<String> names = new ArrayList<>(config.keys("l"));

        // Assert
        assertEquals(List.of("1", "10", "2"), names);
    }

    @Test
    void keysGivesAnEmptyUnmodifiableSetWhenNothingIsUnderThePrefix() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        Set<String> names = config.keys("zz");

        // Assert
        assertTrue(names.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> names.add("x"));
    }

    @Test
    void keysGivesAnUnmodifiableSetWhenNamesExist() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        Set<String> names = config.keys("a");

        // Assert
        assertThrows(UnsupportedOperationException.class, () -> names.add("x"));
        assertThrows(UnsupportedOperationException.class, () -> names.remove("b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.", "a..b", ".a"})
    void keysRejectsAMalformedPrefixAsUsageError(String prefix) {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> config.keys(prefix));

        // Assert
        assertMalformed(error, prefix);
    }

    @Test
    void keysRejectsANullPrefixWithNullPointerException() {
        // Arrange
        ConfigSource config = treeSource();

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.keys(null));
    }

    @Test
    void requireGivesTheValueWhenPresent() {
        // Arrange
        ConfigSource config = source("cache.ttl", "60");

        // Act
        String ttl = config.require("cache.ttl");

        // Assert
        assertEquals("60", ttl);
    }

    @Test
    void requireGivesTheEmptyStringWithoutError() {
        // Arrange
        ConfigSource config = source("name", "");

        // Act
        String name = config.require("name");

        // Assert
        assertEquals("", name);
    }

    @Test
    void requireOnAMissingKeyRaisesAConfigErrorThatNamesTheKey() {
        // Arrange
        ConfigSource config = source("other", "secret99");

        // Act
        DiwanContractsConfigKeyMissingException error =
                assertThrows(
                        DiwanContractsConfigKeyMissingException.class,
                        () -> config.require("cache.ttl"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MISSING, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals("cache.ttl", error.context().get("key"));
        assertTrue(error.getMessage().contains("cache.ttl"));
        assertFalse(error.getMessage().contains("secret99"));
    }

    @Test
    void requireOnABranchOnlyKeyRaisesKeyMissingWithTheKey() {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        DiwanContractsConfigKeyMissingException error =
                assertThrows(
                        DiwanContractsConfigKeyMissingException.class,
                        () -> config.require("a.b"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MISSING, error.errorCode());
        assertEquals("a.b", error.context().get("key"));
    }

    @Test
    void aSourceMayHoldAKeyAndKeysBelowIt() {
        // Arrange
        ConfigSource config = source("a", "1", "a.b", "2");

        // Act
        Optional<String> value = config.get("a");
        Set<String> children = config.keys("a");

        // Assert
        assertEquals(Optional.of("1"), value);
        assertEquals(Set.of("b"), children);
    }

    @Test
    void requireOnAStoredNullRaisesAConfigError() {
        // Arrange
        ConfigSource config = source("k", null);

        // Act
        DiwanContractsConfigKeyMissingException error =
                assertThrows(
                        DiwanContractsConfigKeyMissingException.class,
                        () -> config.require("k"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MISSING, error.errorCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a..b", ".a", "a."})
    void requireRejectsAMalformedKeyAsUsageError(String key) {
        // Arrange
        ConfigSource config = treeSource();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> config.require(key));

        // Assert
        assertMalformed(error, key);
    }

    @Test
    void requireRejectsANullKeyWithNullPointerException() {
        // Arrange
        ConfigSource config = treeSource();

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.require(null));
    }

    @Test
    void noReadGivesNull() {
        // Arrange
        ConfigSource config = source("a.b", "1", "n", null);

        // Act and Assert
        assertNotNull(config.get("a.b"));
        assertNotNull(config.get("missing"));
        assertNotNull(config.get("n"));
        assertNotNull(config.keys("a"));
        assertNotNull(config.keys("missing"));
        assertNotNull(config.keys(""));
        assertNotNull(config.require("a.b"));
    }

    @Test
    void toStringDoesNotContainAValue() {
        // Arrange
        ConfigSource config = source("password", "secret99");

        // Act
        String text = config.toString();

        // Assert
        assertFalse(text.contains("secret99"));
    }

    @Test
    void theTestSourceDeclaresOnlyTheReadsTheLimitThePrefixTheSnapshotAndToString() {
        // Arrange
        List<String> names = new ArrayList<>();

        // Act
        for (Method method : InMemoryConfigSource.class.getDeclaredMethods()) {
            if (method.isSynthetic()) {
                continue;
            }
            names.add(method.getName());
        }
        names.sort(String::compareTo);

        // Assert
        assertEquals(
                List.of("get", "keys", "maxKeyDepth", "prefix", "snapshot", "toString"), names);
    }
}

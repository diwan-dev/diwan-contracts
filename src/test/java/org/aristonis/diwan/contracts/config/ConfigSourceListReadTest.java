// --- about start ---
// desc: Tests the ConfigSource list read over indexed children through the in-memory source.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigSourceListReadTest {

    private static final String LIST_KEY = "servers";

    private static InMemoryConfigSource source(String... keysAndValues) {
        Map<String, String> entries = new HashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            entries.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return new InMemoryConfigSource(entries);
    }

    private static void assertNotAList(DiwanContractsConfigNotAListException error) {
        assertSame(DiwanContractsErrorCode.CONFIG_NOT_A_LIST, error.errorCode());
        assertEquals(LIST_KEY, error.context().get("key"));
    }

    @Test
    void getStringListDoesNotSplitIndexedChildrenOnCommas() {
        // Arrange
        ConfigSource config = source("servers.0", "a", "servers.1", "b,c");

        // Act
        List<String> list = config.getStringList(LIST_KEY);

        // Assert
        assertEquals(List.of("a", "b,c"), list);
    }

    @Test
    void getStringListReadsIndexesInNumericOrder() {
        // Arrange
        ConfigSource config =
                source(
                        "servers.10", "v10", "servers.9", "v9", "servers.8", "v8",
                        "servers.7", "v7", "servers.6", "v6", "servers.5", "v5",
                        "servers.4", "v4", "servers.3", "v3", "servers.2", "v2",
                        "servers.1", "v1", "servers.0", "v0");

        // Act
        List<String> list = config.getStringList(LIST_KEY);

        // Assert
        assertEquals(
                List.of("v0", "v1", "v2", "v3", "v4", "v5", "v6", "v7", "v8", "v9", "v10"), list);
    }

    @Test
    void getStringListGivesAnEmptyListWhenNoServersKeysExist() {
        // Arrange
        ConfigSource config = source("other.0", "x");

        // Act
        List<String> list = config.getStringList(LIST_KEY);

        // Assert
        assertTrue(list.isEmpty());
    }

    @Test
    void getStringListGivesAnEmptyListForAMissingKey() {
        // Arrange
        ConfigSource config = source();

        // Act
        List<String> list = config.getStringList("a.b.c");

        // Assert
        assertTrue(list.isEmpty());
    }

    @Test
    void getStringListGivesAnEmptyListForAStoredNull() {
        // Arrange
        ConfigSource config = source(LIST_KEY, null);

        // Act
        List<String> list = config.getStringList(LIST_KEY);

        // Assert
        assertTrue(list.isEmpty());
    }

    @Test
    void getStringListRefusesAKeyHoldingASingleValue() {
        // Arrange
        ConfigSource config = source(LIST_KEY, "a,b");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesAnEmptyStringValueAsASingleValue() {
        // Arrange
        ConfigSource config = source(LIST_KEY, "");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesAGapInTheIndexes() {
        // Arrange
        ConfigSource config = source("servers.0", "a", "servers.2", "c");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesAnIndexWithALeadingZero() {
        // Arrange
        ConfigSource config = source("servers.01", "a");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesANegativeIndex() {
        // Arrange
        ConfigSource config = source("servers.-1", "a");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesANonNumericSiblingBesideAnIndex() {
        // Arrange
        ConfigSource config = source("servers.0", "a", "servers.x", "b");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesAChildThatIsABranch() {
        // Arrange
        ConfigSource config = source("servers.0.x", "a");

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListRefusesAChildHoldingAStoredNull() {
        // Arrange
        ConfigSource config = source("servers.0", "a", "servers.1", null);

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.getStringList(LIST_KEY));

        // Assert
        assertNotAList(error);
    }

    @Test
    void getStringListKeepsAnEmptyStringElement() {
        // Arrange
        ConfigSource config = source("servers.0", "", "servers.1", "b");

        // Act
        List<String> list = config.getStringList(LIST_KEY);

        // Assert
        assertEquals(List.of("", "b"), list);
    }

    @Test
    void getStringListResultIsUnmodifiable() {
        // Arrange
        ConfigSource config = source("servers.0", "a");
        List<String> list = config.getStringList(LIST_KEY);

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> list.add("b"));
    }

    @Test
    void getStringListEmptyResultIsUnmodifiable() {
        // Arrange
        ConfigSource config = source();
        List<String> list = config.getStringList(LIST_KEY);

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> list.add("b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ".a", "a.", "a..b", "."})
    void getStringListRejectsAMalformedKeyAsUsage(String key) {
        // Arrange
        ConfigSource config = source("servers.0", "a");

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> config.getStringList(key));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
    }

    @Test
    void getStringListRejectsANullKey() {
        // Arrange
        ConfigSource config = source("servers.0", "a");

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.getStringList(null));
    }
}

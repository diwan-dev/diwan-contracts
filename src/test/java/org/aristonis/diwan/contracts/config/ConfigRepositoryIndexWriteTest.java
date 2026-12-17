// --- about start ---
// desc: Tests the index write, created-node shape, write-order, list-keys and list-never-holds-
// a-map rules of set, setAll, push and prepend in the in-memory repository.
// outline: ConfigRepositoryIndexWriteTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class ConfigRepositoryIndexWriteTest {

    private static void assertCode(
            DiwanContractsErrorCode code, ErrorKind kind, DiwanContractsConfigException e) {
        assertSame(code, e.errorCode());
        assertSame(kind, e.errorCode().kind());
    }

    private static Map<String, Object> ordered(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static InMemoryConfigRepository listOfTwo() {
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s", List.of("a", "b"));
        return config;
    }

    private static List<String> keyOrder(Object map) {
        return new ArrayList<>(((Map<?, ?>) map).keySet().stream().map(Object::toString).toList());
    }

    private static void assertRefusedBelowAListIndex(
            InMemoryConfigRepository config, Runnable write) {
        Map<String, Object> before = config.toMap();

        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(DiwanContractsConfigUnsupportedValueException.class, write::run);

        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
        assertEquals(before, config.toMap());
    }

    @Test
    void indexWriteReplacesTheFirstAndLastElementAndAppendsAtSize() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();

        // Act
        config.set("s.0", "A");
        config.set("s.1", "B");
        config.set("s.2", "C");

        // Assert
        assertEquals(List.of("A", "B", "C"), config.toMap().get("s"));
    }

    @Test
    void indexWriteWithABadIndexIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> before = config.toMap();
        List<String> bad =
                List.of(
                        "s.3",
                        "s.-1",
                        "s.x",
                        "s.01",
                        "s.+1",
                        "s.99999999999999999999",
                        "s.١");

        for (String key : bad) {
            // Act
            DiwanContractsConfigSetConflictException error =
                    assertThrows(
                            DiwanContractsConfigSetConflictException.class,
                            () -> config.set(key, "z"),
                            key);

            // Assert
            assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
            assertEquals(before, config.toMap(), key);
        }
    }

    @Test
    void indexWriteWithAnUnsupportedValueIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> before = config.toMap();
        List<Object> bad = new ArrayList<>();
        bad.add(null);
        bad.add(List.of("n"));
        bad.add(Map.of("k", "v"));

        for (Object value : bad) {
            // Act
            DiwanContractsConfigUnsupportedValueException error =
                    assertThrows(
                            DiwanContractsConfigUnsupportedValueException.class,
                            () -> config.set("s.0", value));

            // Assert
            assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
            assertEquals(before, config.toMap());
        }
    }

    @Test
    void indexWriteStoresFalsyValues() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s", List.of("a", "b", "c"));

        // Act
        config.set("s.0", "");
        config.set("s.1", 0);
        config.set("s.2", false);

        // Assert
        assertEquals(List.of("", 0, false), config.toMap().get("s"));
    }

    @Test
    void toMapTakenBeforeAnIndexWriteStaysEqualToItsDeepCopy() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> snapshot = config.toMap();
        Map<String, Object> copy = Map.of("s", new ArrayList<>((List<?>) snapshot.get("s")));

        // Act
        config.set("s.0", "changed");
        config.set("s.2", "appended");

        // Assert
        assertEquals(copy, snapshot);
        assertEquals(List.of("changed", "b", "appended"), config.toMap().get("s"));
    }

    @Test
    void keysWrittenAsZeroThenOneCreateAList() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("s.0", "a");
        config.set("s.1", "b");

        // Assert
        assertEquals(List.of("a", "b"), config.toMap().get("s"));
    }

    @Test
    void keysWrittenAsOneThenZeroCreateAMapInWriteOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("s.1", "b");
        config.set("s.0", "a");

        // Assert
        Object node = config.toMap().get("s");
        assertTrue(node instanceof Map);
        assertEquals(List.of("1", "0"), keyOrder(node));
    }

    @Test
    void setAllWithOrderedIndexKeysCreatesAList() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.setAll(ordered("s.0", "a", "s.1", "b", "s.2", "c"));

        // Assert
        assertEquals(List.of("a", "b", "c"), config.toMap().get("s"));
    }

    @Test
    void setAllWithAGapInTheIndexKeysIsAConflictAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.setAll(ordered("w.0", "a", "w.2", "c")));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
        assertFalse(config.has("w"));
    }

    @Test
    void setAllWithKeyOneThenZeroCreatesAMapInThatOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.setAll(ordered("w.1", "b", "w.0", "a"));

        // Assert
        Object node = config.toMap().get("w");
        assertTrue(node instanceof Map);
        assertEquals(List.of("1", "0"), keyOrder(node));
    }

    @Test
    void setAllWithIndexKeysAtAndAfterTheSizeAppendsToAStoredList() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("k", List.of("a", "b"));

        // Act
        config.setAll(ordered("k.2", "x", "k.3", "y"));

        // Assert
        assertEquals(List.of("a", "b", "x", "y"), config.toMap().get("k"));
    }

    @Test
    void setAllWithIndexKeysInReverseOrderOnAStoredListIsAConflictAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("k", List.of("a", "b"));
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.setAll(ordered("k.3", "y", "k.2", "x")));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
        assertEquals(List.of("a", "b"), config.getStringList("k"));
    }

    @Test
    void setAllWithAValidIndexEntryThenABadOneAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.setAll(ordered("s.0", "A", "s.5", "z")));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
        assertEquals(List.of("a", "b"), config.getStringList("s"));
    }

    @Test
    void setAllWithABadIndexWriteAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.setAll(ordered("other", 1, "s.5", "z")));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
        assertFalse(config.has("other"));
    }

    @Test
    void toMapKeepsTheWriteOrderOfEveryMap() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("c", 1);
        config.set("a", 2);
        config.set("b", 3);
        config.set("n.c", 1);
        config.set("n.a", 2);
        config.set("n.b", 3);

        // Act
        Map<String, Object> map = config.toMap();

        // Assert
        assertEquals(List.of("c", "a", "b", "n"), keyOrder(map));
        assertEquals(List.of("c", "a", "b"), keyOrder(map.get("n")));
    }

    @Test
    void keysOfAPrefixStayInNaturalOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("n.c", 1);
        config.set("n.a", 2);
        config.set("n.b", 3);

        // Act
        List<String> names = new ArrayList<>(config.keys("n"));

        // Assert
        assertEquals(List.of("a", "b", "c"), names);
    }

    @Test
    void keysOfAStoredListOfElevenElementsAreInStringOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s", List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"));

        // Act
        List<String> names = new ArrayList<>(config.keys("s"));

        // Assert
        assertEquals(
                List.of("0", "1", "10", "2", "3", "4", "5", "6", "7", "8", "9"), names);
    }

    @Test
    void pushOntoAMapWithKeysOneAndZeroStoresAListInIndexOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s.1", "b");
        config.set("s.0", "a");

        // Act
        config.push("s", "c");

        // Assert
        assertEquals(List.of("a", "b", "c"), config.toMap().get("s"));
    }

    @Test
    void prependOntoAMapWithKeysOneAndZeroStoresAListInIndexOrder() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s.1", "b");
        config.set("s.0", "a");

        // Act
        config.prepend("s", "x");

        // Assert
        assertEquals(List.of("x", "a", "b"), config.toMap().get("s"));
    }

    @Test
    void pushOntoAMapWithNamedKeysIsRefusedAsNotAList() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s.a", "x");
        config.set("s.b", "y");
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.push("s", "z"));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_NOT_A_LIST, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
    }

    @Test
    void setBelowAnIndexOfAStoredListIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.set("s.0.a", "z"));
        assertRefusedBelowAListIndex(config, () -> config.set("s.2.a", "z"));
        assertRefusedBelowAListIndex(config, () -> config.set("s.5.a", "z"));
    }

    @Test
    void setBelowANonIndexSegmentOfAStoredListIsAConflictAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();
        Map<String, Object> before = config.toMap();

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.set("s.x.a", "z"));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(before, config.toMap());
    }

    @Test
    void setAtIndexZeroBelowAMissingKeyWithAKeyAfterItIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.set("redis.0.host", "h"));
        assertFalse(config.has("redis"));
    }

    @Test
    void setAllBelowAnIndexZeroOfAMissingKeyIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act and Assert
        assertRefusedBelowAListIndex(
                config, () -> config.setAll(ordered("redis.0.host", "h")));
        assertFalse(config.has("redis"));
    }

    @Test
    void pushAndPrependOnAnIndexOfAStoredListAreRefusedAndChangeNothing() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.push("s.2", "x"));
        assertRefusedBelowAListIndex(config, () -> config.prepend("s.2", "x"));
    }

    @Test
    void indexWriteOfAnUnsupportedValuePastTheEndIsRefusedAsUnsupportedValue() {
        // Arrange
        InMemoryConfigRepository config = listOfTwo();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.set("s.9", null));
        assertRefusedBelowAListIndex(config, () -> config.set("s.9", Map.of("k", "v")));
    }

    @Test
    void pushAndPrependBelowAnIndexZeroOfAMissingKeyAreRefusedAndChangeNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.push("redis.0.host", "x"));
        assertRefusedBelowAListIndex(config, () -> config.prepend("redis.0.host", "x"));
        assertFalse(config.has("redis"));
    }

    @Test
    void setBelowIndexOneOfAMissingKeyCreatesAMap() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("redis.1.host", "h");

        // Assert
        assertTrue(config.toMap().get("redis") instanceof Map);
        assertEquals(Optional.of("h"), config.get("redis.1.host"));
    }

    @Test
    void setNullOrAListAtIndexZeroOfAMissingKeyIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act and Assert
        assertRefusedBelowAListIndex(config, () -> config.set("s.0", null));
        assertRefusedBelowAListIndex(config, () -> config.set("s.0", List.of("x")));
        assertFalse(config.has("s"));
    }
}

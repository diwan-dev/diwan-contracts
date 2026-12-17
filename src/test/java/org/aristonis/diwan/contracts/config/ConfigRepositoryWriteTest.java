// --- about start ---
// desc: Tests the has, set, setAll, push and prepend rules of the in-memory repository, stored
// nulls included; index writes and created-node shapes are in ConfigRepositoryIndexWriteTest.
// outline: ConfigRepositoryWriteTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class ConfigRepositoryWriteTest {

    private enum Mode {
        FAST,
        SLOW
    }

    private static final class Custom {}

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

    @Test
    void hasIsTrueForValueAndStoredNullAndFalseForMissingKey() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a", 1);
        config.set("b", null);

        // Act
        boolean hasA = config.has("a");
        boolean hasB = config.has("b");
        boolean hasC = config.has("c");

        // Assert
        assertTrue(hasA);
        assertTrue(hasB);
        assertFalse(hasC);
    }

    @Test
    void hasIsTrueForABranch() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a.b", 1);

        // Act and Assert
        assertTrue(config.has("a"));
    }

    @Test
    void storedNullReadsAsEmptyInEveryTypedReadAndStaysPresent() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("b", null);

        // Act and Assert
        assertEquals(Optional.empty(), config.get("b"));
        assertEquals(Optional.empty(), config.getString("b"));
        assertEquals(Optional.empty(), config.getInt("b"));
        assertEquals(Optional.empty(), config.getLong("b"));
        assertEquals(Optional.empty(), config.getDouble("b"));
        assertEquals(Optional.empty(), config.getBoolean("b"));
        assertEquals(Optional.empty(), config.getEnum("b", Mode.class));
        assertEquals(Optional.empty(), config.getDuration("b"));
        assertEquals(List.of(), config.getStringList("b"));
        assertTrue(config.has("b"));
    }

    @Test
    void storedNullAppearsInToMapWithNullValue() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("b", null);

        // Act
        Map<String, Object> snapshot = config.toMap();

        // Assert
        assertTrue(snapshot.containsKey("b"));
        assertNull(snapshot.get("b"));
    }

    @Test
    void setStoresValueAtANestedPathAndReplacesIt() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("a.b.c", 5);
        Optional<String> first = config.get("a.b.c");
        config.set("a.b.c", 6);

        // Assert
        assertEquals(Optional.of("5"), first);
        assertEquals(Optional.of("6"), config.get("a.b.c"));
    }

    @Test
    void setStoresNativeValuesThatReadThroughTheTypedViews() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("n", 30);
        config.set("flag", true);
        config.set("mode", Mode.SLOW);
        config.set("wait", Duration.ofSeconds(5));

        // Assert
        assertEquals(Optional.of(30), config.getInt("n"));
        assertEquals(Optional.of(30L), config.getLong("n"));
        assertEquals(Optional.of(true), config.getBoolean("flag"));
        assertEquals(Optional.of(Mode.SLOW), config.getEnum("mode", Mode.class));
        assertEquals(Optional.of(Duration.ofSeconds(5)), config.getDuration("wait"));
    }

    @Test
    void setBelowASingleValueFailsAndLeavesTheValue() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a", 1);

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.set("a.b", 2));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertEquals(Optional.of("1"), config.get("a"));
        assertFalse(config.has("a.b"));
    }

    @Test
    void setOnAKeyWithMapChildrenReplacesTheWholeBranch() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a.b", 1);

        // Act
        config.set("a", 2);

        // Assert
        assertEquals(Optional.of("2"), config.get("a"));
        assertFalse(config.has("a.b"));
        assertEquals(Set.of(), config.keys("a"));
    }

    @Test
    void setOnAKeyWithListChildrenReplacesTheWholeBranch() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a", List.of("x", "y"));

        // Act
        config.set("a", 2);

        // Assert
        assertEquals(Optional.of("2"), config.get("a"));
        assertFalse(config.has("a.0"));
    }

    @Test
    void setBelowAStoredNullFailsAndLeavesTheNull() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("b", null);

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.set("b.c", 1));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertTrue(config.has("b"));
        assertFalse(config.has("b.c"));
    }

    @Test
    void setBelowAStoredListAtAnIndexWritesThatElement() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("servers", List.of("x", "y"));

        // Act
        config.set("servers.0", "z");

        // Assert
        assertEquals(List.of("z", "y"), config.getStringList("servers"));
    }

    @Test
    void setReplacesAStoredListWithAnotherValue() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("servers", List.of("x", "y"));

        // Act
        config.set("servers", "z");

        // Assert
        assertEquals(Optional.of("z"), config.get("servers"));
    }

    @Test
    void setRefusesAMapAsValueAndStoresNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.set("a", Map.of("x", 1)));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
        assertFalse(config.has("a"));
    }

    @Test
    void setRefusesACustomObjectAndNamesItsClass() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.set("a", new Custom()));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
        assertEquals(Custom.class.getName(), error.context().get("type"));
    }

    @Test
    void setReportsTheTypeNullForANullListElement() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        List<Object> withNull = new ArrayList<>();
        withNull.add("x");
        withNull.add(null);

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.set("a", withNull));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
        assertEquals("null", error.context().get("type"));
        assertFalse(config.has("a"));
    }

    @Test
    void setRefusesANestedListAndANonFiniteDouble() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        DiwanContractsConfigUnsupportedValueException nested =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.set("a", List.of(List.of("x"))));
        DiwanContractsConfigUnsupportedValueException notFinite =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.set("b", Double.NaN));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, nested);
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, notFinite);
    }

    @Test
    void changingTheCallersListAfterSetLeavesTheRepositoryUnchanged() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        List<String> callers = new ArrayList<>(List.of("a", "b"));
        config.set("servers", callers);
        Map<String, Object> before = config.toMap();

        // Act
        callers.add("c");

        // Assert
        assertEquals(List.of("a", "b"), config.getStringList("servers"));
        assertEquals(List.of("a", "b"), before.get("servers"));
        assertEquals(List.of("a", "b"), config.toMap().get("servers"));
    }

    @Test
    void aStoredListReadsAsIndexedChildren() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("servers", List.of("a", "b"));

        // Act and Assert
        assertEquals(Optional.of("b"), config.get("servers.1"));
        assertEquals(Set.of("0", "1"), config.keys("servers"));
        assertEquals(Optional.empty(), config.get("servers"));
        assertTrue(config.has("servers.0"));
    }

    @Test
    void aDottedKeyIsOnlyAPathAndNoFlatKeyExists() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.set("a.b", 1);

        // Assert
        assertEquals(Optional.of("1"), config.get("a.b"));
        assertEquals(Set.of("a"), config.keys(""));
        assertEquals(Set.of("b"), config.keys("a"));
        assertTrue(config.toMap().get("a") instanceof Map);
        assertFalse(config.toMap().containsKey("a.b"));
    }

    @Test
    void keysOfAStoredNullChildAreListed() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a.x", null);
        config.set("a.y", 1);

        // Act
        Set<String> names = config.keys("a");

        // Assert
        assertEquals(Set.of("x", "y"), names);
    }

    @Test
    void setAllStoresEveryEntryAndLeavesTheArgumentUnchanged() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("a.x", 1);
        values.put("a.y", 2);
        Map<String, Object> expected = new LinkedHashMap<>(values);

        // Act
        config.setAll(values);

        // Assert
        assertEquals(Optional.of("1"), config.get("a.x"));
        assertEquals(Optional.of("2"), config.get("a.y"));
        assertEquals(expected, values);
    }

    @Test
    void setAllStoresANullValueAsAStoredNull() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("n", null);

        // Act
        config.setAll(values);

        // Assert
        assertTrue(config.has("n"));
        assertEquals(Optional.empty(), config.get("n"));
    }

    @Test
    void setAllWritesIndexedKeysAsAListThatReadsBack() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();

        // Act
        config.setAll(ordered("servers.0", "a", "servers.1", "b"));

        // Assert
        assertEquals(List.of("a", "b"), config.getStringList("servers"));
    }

    @Test
    void setAllWithAKeyAndItsPrefixFailsWithAClashAndAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("a", 1);
        values.put("a.b", 2);

        // Act
        DiwanContractsConfigKeysClashException error =
                assertThrows(
                        DiwanContractsConfigKeysClashException.class,
                        () -> config.setAll(values));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_KEYS_CLASH, ErrorKind.USAGE, error);
        assertFalse(config.has("a"));
        assertFalse(config.has("a.b"));
    }

    @Test
    void setAllWithADeepClashFailsWithAClash() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("a.b.c", 1);
        values.put("a.b", 2);

        // Act
        DiwanContractsConfigKeysClashException error =
                assertThrows(
                        DiwanContractsConfigKeysClashException.class,
                        () -> config.setAll(values));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_KEYS_CLASH, ErrorKind.USAGE, error);
        assertTrue(config.toMap().isEmpty());
    }

    @Test
    void setAllWithOneUnsupportedValueAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("x", 1);
        values.put("y", new Custom());

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.setAll(values));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE, error);
        assertFalse(config.has("x"));
    }

    @Test
    void setAllWithAMalformedKeyAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("x", 1);
        values.put("a..b", 2);

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> config.setAll(values));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, ErrorKind.USAGE, error);
        assertFalse(config.has("x"));
    }

    @Test
    void setAllWithOneConflictWithStoredStateAppliesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("a", 1);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("x", 1);
        values.put("a.b", 2);

        // Act
        DiwanContractsConfigSetConflictException error =
                assertThrows(
                        DiwanContractsConfigSetConflictException.class,
                        () -> config.setAll(values));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG, error);
        assertFalse(config.has("x"));
        assertEquals(Optional.of("1"), config.get("a"));
    }

    @Test
    void setAllReportsAnEntryErrorBeforeAClash() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("a", 1);
        values.put("a.b", 2);
        values.put("c", new Custom());

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> config.setAll(values));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
    }

    @Test
    void setAllReportsAClashBeforeAConflictWithStoredState() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("s", 1);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("s.t", 1);
        values.put("a", 1);
        values.put("a.b", 2);

        // Act
        DiwanContractsConfigKeysClashException error =
                assertThrows(
                        DiwanContractsConfigKeysClashException.class,
                        () -> config.setAll(values));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEYS_CLASH, error.errorCode());
    }

    @Test
    void nullKeyAndNullMapAreRefusedWithNullPointerException() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        Map<String, Object> withNullKey = new LinkedHashMap<>();
        withNullKey.put(null, 1);

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.set(null, 1));
        assertThrows(NullPointerException.class, () -> config.has(null));
        assertThrows(NullPointerException.class, () -> config.setAll(null));
        assertThrows(NullPointerException.class, () -> config.setAll(withNullKey));
    }

    @Test
    void toStringShowsTheKeyCountAndNoValue() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("secret", "hunter2");

        // Act
        String text = config.toString();

        // Assert
        assertEquals("InMemoryConfigRepository[keys=1]", text);
        assertFalse(text.contains("hunter2"));
    }

    @Test
    void pushOntoIndexedChildrenAppendsToTheList() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.setAll(ordered("servers.0", "a", "servers.1", "b"));

        // Act
        config.push("servers", "x");

        // Assert
        assertEquals(List.of("a", "b", "x"), config.getStringList("servers"));
    }

    @Test
    void prependOntoIndexedChildrenInsertsAtTheFront() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.setAll(ordered("servers.0", "a", "servers.1", "b"));

        // Act
        config.prepend("servers", "x");

        // Assert
        assertEquals(List.of("x", "a", "b"), config.getStringList("servers"));
    }

    @Test
    void pushOntoABranchThatIsNotAListIsRefusedAndChangesNothing() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.setAll(ordered("servers.name", "a", "servers.port", "b"));

        // Act
        DiwanContractsConfigNotAListException error =
                assertThrows(
                        DiwanContractsConfigNotAListException.class,
                        () -> config.push("servers", "x"));

        // Assert
        assertCode(DiwanContractsErrorCode.CONFIG_NOT_A_LIST, ErrorKind.CONFIG, error);
        assertEquals(Optional.of("a"), config.get("servers.name"));
    }

    @Test
    void setReplacesAnIndexedChildrenBranch() {
        // Arrange
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.setAll(ordered("servers.0", "a", "servers.1", "b"));

        // Act
        config.set("servers", List.of("x"));

        // Assert
        assertEquals(List.of("x"), config.getStringList("servers"));
    }
}

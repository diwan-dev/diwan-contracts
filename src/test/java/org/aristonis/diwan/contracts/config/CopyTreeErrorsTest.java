// --- about start ---
// desc: Tests the key and value checks of ConfigValues.copyTree: malformed keys, unsupported
// values, errors that never hold a value, null arguments and null leaves.
// outline: CopyTreeErrorsTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class CopyTreeErrorsTest {

    private static final String SECRET = "secret-value-4711";
    private static final String TYPE_KEY = "type";
    private static final String KEY_KEY = "key";
    private static final int RAW_KEY = 5;

    private static Map<String, Object> mapOf(String key, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, value);
        return map;
    }

    private static <E extends DiwanContractsConfigException> E failure(
            Class<E> type, Map<String, ?> tree) {
        return assertThrows(type, () -> ConfigValues.copyTree(tree));
    }

    private static void assertUnsupported(
            DiwanContractsConfigUnsupportedValueException error, String key, String type) {
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(key, error.context().get(KEY_KEY));
        assertEquals(type, error.context().get(TYPE_KEY));
    }

    private static void assertValueFree(DiwanContractsConfigUnsupportedValueException error) {
        assertFalse(error.getMessage().contains(SECRET));
        assertFalse(error.context().toString().contains(SECRET));
        assertNull(error.getCause());
    }

    @Test
    void aKeyWithADotFailsAndNamesTheFullPath() {
        // Arrange
        Map<String, Object> tree = mapOf("database", mapOf("a.b", 1));

        // Act
        DiwanContractsConfigKeyMalformedException error =
                failure(DiwanContractsConfigKeyMalformedException.class, tree);

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals("database.a.b", error.context().get(KEY_KEY));
    }

    @Test
    void anEmptyKeyAtANestedLevelFailsAndNamesThePath() {
        // Arrange
        Map<String, Object> tree = mapOf("database", mapOf("x", mapOf("", 1)));

        // Act
        DiwanContractsConfigKeyMalformedException error =
                failure(DiwanContractsConfigKeyMalformedException.class, tree);

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals("database.x.", error.context().get(KEY_KEY));
    }

    @Test
    void anEmptyKeyAtTheRootFails() {
        // Arrange
        Map<String, Object> tree = mapOf("", 1);

        // Act
        DiwanContractsConfigKeyMalformedException error =
                failure(DiwanContractsConfigKeyMalformedException.class, tree);

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
    }

    @Test
    void aFloatFailsNamingTheKeyAndType() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("f", 1.5f));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.f", Float.class.getName());
    }

    @Test
    void aNaNDoubleFailsNamingTheKeyAndType() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("d", Double.NaN));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.d", Double.class.getName());
    }

    @Test
    void aNegativeDurationFailsNamingTheKeyAndType() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("t", Duration.ofSeconds(-1)));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.t", Duration.class.getName());
    }

    @Test
    void aListHoldingNullFailsWithTheTypeTextNull() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("l", java.util.Arrays.asList(1, null)));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.l", "null");
    }

    @Test
    void aListHoldingAMapFailsNamingTheMapClass() {
        // Arrange
        Map<String, Object> inner = mapOf("k", 1);
        Map<String, Object> tree = mapOf("a", mapOf("l", List.of(inner)));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.l", inner.getClass().getName());
    }

    @Test
    void aForeignObjectFailsNamingItsClass() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("o", new StringBuilder(SECRET)));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "a.o", StringBuilder.class.getName());
    }

    @Test
    void noErrorHoldsTheBadValue() {
        // Arrange
        Map<String, Object> badLeaf = mapOf("o", new StringBuilder(SECRET));
        Map<String, Object> badList = mapOf("l", java.util.Arrays.asList(SECRET, null));

        // Act
        DiwanContractsConfigUnsupportedValueException leaf =
                failure(DiwanContractsConfigUnsupportedValueException.class, mapOf("a", badLeaf));
        DiwanContractsConfigUnsupportedValueException list =
                failure(DiwanContractsConfigUnsupportedValueException.class, mapOf("a", badList));
        DiwanContractsConfigUnsupportedValueException array =
                failure(
                        DiwanContractsConfigUnsupportedValueException.class,
                        mapOf("a", mapOf("b", new Object[] {SECRET})));

        // Assert
        assertValueFree(leaf);
        assertValueFree(list);
        assertValueFree(array);
    }

    @Test
    void aNullTreeThrowsNullPointer() {
        // Arrange, Act and assert
        assertThrows(NullPointerException.class, () -> ConfigValues.copyTree(null));
    }

    @Test
    void aNullKeyThrowsNullPointer() {
        // Arrange
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put(null, 1);

        // Act and assert
        assertThrows(NullPointerException.class, () -> ConfigValues.copyTree(tree));
    }

    @Test
    void aNonStringKeyAtTheRootFailsNamingTheKeyClass() {
        // Arrange
        Map<Object, Object> tree = new LinkedHashMap<>();
        tree.put(RAW_KEY, 1);
        @SuppressWarnings({"unchecked", "rawtypes"})
        Map<String, Object> raw = (Map) tree;

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, raw);

        // Assert
        assertUnsupported(error, "", Integer.class.getName());
    }

    @Test
    void aNonStringKeyAtANestedLevelFailsAtTheMapPath() {
        // Arrange
        Map<Object, Object> inner = new LinkedHashMap<>();
        inner.put(RAW_KEY, 1);
        Map<String, Object> tree = mapOf("database", inner);

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                failure(DiwanContractsConfigUnsupportedValueException.class, tree);

        // Assert
        assertUnsupported(error, "database", Integer.class.getName());
    }

    @Test
    void aNullLeafIsKeptAsNull() {
        // Arrange
        Map<String, Object> tree = mapOf("a", mapOf("n", null));

        // Act
        Map<String, Object> copy = ConfigValues.copyTree(tree);

        // Assert
        @SuppressWarnings("unchecked")
        Map<String, Object> inner = (Map<String, Object>) copy.get("a");
        assertTrue(inner.containsKey("n"));
        assertNull(inner.get("n"));
    }
}

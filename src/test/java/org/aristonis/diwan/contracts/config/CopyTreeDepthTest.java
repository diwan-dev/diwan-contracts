// --- about start ---
// desc: Tests the depth limit of ConfigValues.copyTree: the default, a caller limit, the smallest
// limit, a map that holds itself, and the error text.
// outline: CopyTreeDepthTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class CopyTreeDepthTest {

    private static final int SMALL_LIMIT = 3;
    private static final int BELOW_LIMIT = 2;
    private static final int LARGE_LIMIT = 64;
    private static final String SECRET = "secret-value-4711";

    /** Builds maps nested to {@code levels} levels, the root being level 1, with a secret leaf. */
    private static Map<String, Object> nested(int levels) {
        Map<String, Object> current = new LinkedHashMap<>();
        current.put("leaf", SECRET);
        for (int level = levels; level > 1; level--) {
            Map<String, Object> parent = new LinkedHashMap<>();
            parent.put("k" + level, current);
            current = parent;
        }
        return current;
    }

    @Test
    void aTreeAtTheSmallLimitPassesAndOneLevelMoreFails() {
        // Arrange
        Map<String, Object> fits = nested(SMALL_LIMIT);
        Map<String, Object> tooDeep = nested(SMALL_LIMIT + 1);

        // Act and assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits, SMALL_LIMIT));
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyTree(tooDeep, SMALL_LIMIT));
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
    }

    @Test
    void aLimitBelowTheSmallestThrowsIllegalArgument() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT);

        // Act
        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ConfigValues.copyTree(tree, BELOW_LIMIT));

        // Assert
        assertFalse(error.getMessage().contains(String.valueOf(BELOW_LIMIT)));
    }

    @Test
    void aBadLimitIsRefusedBeforeTheTreeIsRead() {
        // Arrange, Act and assert
        for (int limit : new int[] {BELOW_LIMIT, 0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> ConfigValues.copyTree(null, limit));
        }
    }

    @Test
    void theDefaultLimitPassesItsDepthAndFailsOneMore() {
        // Arrange
        Map<String, Object> fits = nested(ConfigValues.DEFAULT_MAX_TREE_DEPTH);
        Map<String, Object> tooDeep = nested(ConfigValues.DEFAULT_MAX_TREE_DEPTH + 1);

        // Act and assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits));
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyTree(tooDeep));
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
    }

    @Test
    void aCallerLimitAboveTheDefaultAllowsADeeperTree() {
        // Arrange
        Map<String, Object> deep = nested(LARGE_LIMIT + 1);

        // Act and assert
        assertThrows(
                DiwanContractsConfigUnsupportedValueException.class,
                () -> ConfigValues.copyTree(deep, LARGE_LIMIT));
        assertDoesNotThrow(() -> ConfigValues.copyTree(deep, LARGE_LIMIT + 1));
    }

    @Test
    void aMapThatHoldsItselfFailsCodedAndNeverOverflowsTheStack() {
        // Arrange
        Map<String, Object> loop = new LinkedHashMap<>();
        loop.put("self", loop);

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyTree(loop));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
    }

    @Test
    void theErrorNamesTheFullDottedKeyAndNoValue() {
        // Arrange
        Map<String, Object> tooDeep = nested(SMALL_LIMIT + 1);

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyTree(tooDeep, SMALL_LIMIT));

        // Assert
        String key = (String) error.context().get("key");
        assertEquals("k2.k3.k4", key);
        assertTrue(error.getMessage().contains(key));
        assertFalse(error.getMessage().contains(SECRET));
        assertFalse(error.context().values().toString().contains(SECRET));
    }
}

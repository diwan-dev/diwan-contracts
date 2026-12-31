// --- about start ---
// desc: Tests the depth limit of ConfigValues.copyTree: the default, caller limits from 3 to 1024,
// the level a list adds (also an empty map or list at the limit), a limit above 32, a malformed
// tree key name before depth, a map that holds itself, and the error context.
// outline: CopyTreeDepthTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class CopyTreeDepthTest {

    private static final int SMALL_LIMIT = 3;
    private static final int BELOW_LIMIT = 2;
    private static final int WIDE_LIMIT = 64;
    private static final int LARGE_LIMIT = 1024;
    private static final int ABOVE_LARGE_LIMIT = 1025;
    private static final String SECRET = "secret-value-4711";

    /** Builds maps nested to {@code levels} levels, the root being level 1, holding a leaf. */
    private static Map<String, Object> nested(int levels, Object leaf) {
        return nested(levels, "leaf", leaf);
    }

    private static Map<String, Object> nested(int levels, String leafName, Object leaf) {
        Map<String, Object> current = new LinkedHashMap<>();
        current.put(leafName, leaf);
        for (int level = levels; level > 1; level--) {
            Map<String, Object> parent = new LinkedHashMap<>();
            parent.put("k" + level, current);
            current = parent;
        }
        return current;
    }

    private static Map<String, Object> nested(int levels) {
        return nested(levels, SECRET);
    }

    private static void assertTooDeepAt(
            DiwanContractsConfigKeyTooDeepException error, int depth, int limit) {
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertEquals(depth, error.context().get("depth"));
        assertEquals(limit, error.context().get("limit"));
    }

    private static DiwanContractsConfigKeyTooDeepException refused(
            Map<String, Object> tree, int limit) {
        return assertThrows(
                DiwanContractsConfigKeyTooDeepException.class,
                () -> ConfigValues.copyTree(tree, limit));
    }

    @Test
    void theDefaultLimitAcceptsItsDepthAndRefusesOneMoreWithClassCodeAndContext() {
        // Arrange
        int limit = ConfigSource.DEFAULT_MAX_KEY_DEPTH;
        Map<String, Object> fits = nested(limit);
        Map<String, Object> tooDeep = nested(limit + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigValues.copyTree(tooDeep));

        // Assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits));
        assertEquals(32, limit);
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertEquals(33, error.context().get("depth"));
        assertEquals(32, error.context().get("limit"));
    }

    @Test
    void aCallerLimitOfThreeAcceptsThreeLevelsAndRefusesFour() {
        // Arrange
        Map<String, Object> fits = nested(SMALL_LIMIT);
        Map<String, Object> tooDeep = nested(SMALL_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tooDeep, SMALL_LIMIT);

        // Assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits, SMALL_LIMIT));
        assertEquals(SMALL_LIMIT + 1, error.context().get("depth"));
        assertEquals(SMALL_LIMIT, error.context().get("limit"));
    }

    @Test
    void aCallerLimitOf1024AcceptsItsDepthAndRefusesOneMore() {
        // Arrange
        Map<String, Object> fits = nested(LARGE_LIMIT);
        Map<String, Object> tooDeep = nested(ABOVE_LARGE_LIMIT);

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tooDeep, LARGE_LIMIT);

        // Assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits, LARGE_LIMIT));
        assertEquals(ABOVE_LARGE_LIMIT, error.context().get("depth"));
        assertEquals(LARGE_LIMIT, error.context().get("limit"));
    }

    @Test
    void aCallerLimitAbove32AcceptsItsDepthWithAScalarLeafAndRefusesOneMore() {
        // Arrange
        Map<String, Object> fits = nested(WIDE_LIMIT);
        Map<String, Object> tooDeep = nested(WIDE_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tooDeep, WIDE_LIMIT);

        // Assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(fits, WIDE_LIMIT));
        assertTooDeepAt(error, WIDE_LIMIT + 1, WIDE_LIMIT);
    }

    @Test
    void aTreeKeyNameWithADotAtTheDeepestLevelIsMalformedNotTooDeep() {
        // Arrange
        Map<String, Object> tree = nested(WIDE_LIMIT, "x.y", SECRET);

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> ConfigValues.copyTree(tree, WIDE_LIMIT));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @Test
    void anEmptyTreeKeyNameAtTheDeepestLevelIsMalformedNotTooDeep() {
        // Arrange
        Map<String, Object> tree = nested(WIDE_LIMIT, "", SECRET);

        // Act and assert
        assertThrows(
                DiwanContractsConfigKeyMalformedException.class,
                () -> ConfigValues.copyTree(tree, WIDE_LIMIT));
    }

    @Test
    void anEmptyMapHeldByAKeyAtTheLimitIsRefusedOneLevelDeeper() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT, new LinkedHashMap<String, Object>());

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tree, SMALL_LIMIT);

        // Assert
        assertTooDeepAt(error, SMALL_LIMIT + 1, SMALL_LIMIT);
    }

    @Test
    void anEmptyListHeldByAKeyAtTheLimitIsRefusedOneLevelDeeper() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT, List.of());

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tree, SMALL_LIMIT);

        // Assert
        assertTooDeepAt(error, SMALL_LIMIT + 1, SMALL_LIMIT);
    }

    @Test
    void aLimitOutsideThreeTo1024ThrowsIllegalArgument() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT);

        // Act and assert
        for (int limit : new int[] {BELOW_LIMIT, 0, -1, ABOVE_LARGE_LIMIT}) {
            assertThrows(IllegalArgumentException.class, () -> ConfigValues.copyTree(tree, limit));
        }
    }

    @Test
    void aBadLimitIsRefusedBeforeTheTreeIsRead() {
        // Arrange, Act and assert
        for (int limit : new int[] {BELOW_LIMIT, 0, -1, ABOVE_LARGE_LIMIT}) {
            assertThrows(IllegalArgumentException.class, () -> ConfigValues.copyTree(null, limit));
        }
    }

    @Test
    void aListHeldBelowTheLimitIsAccepted() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT - 1, List.of("a", "b"));

        // Act and assert
        assertDoesNotThrow(() -> ConfigValues.copyTree(tree, SMALL_LIMIT));
    }

    @Test
    void aListHeldByAMapAtTheLimitIsRefusedAtTheNextLevel() {
        // Arrange
        Map<String, Object> tree = nested(SMALL_LIMIT, List.of("a", "b"));

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tree, SMALL_LIMIT);

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertEquals(SMALL_LIMIT + 1, error.context().get("depth"));
        assertEquals(SMALL_LIMIT, error.context().get("limit"));
    }

    @Test
    void aMapThatHoldsItselfIsRefusedAsTooDeepAndNeverOverflowsTheStack() {
        // Arrange
        Map<String, Object> loop = new LinkedHashMap<>();
        loop.put("self", loop);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> ConfigValues.copyTree(loop));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
    }

    @Test
    void theErrorCarriesNoValueAndNoKey() {
        // Arrange
        Map<String, Object> tooDeep = nested(SMALL_LIMIT + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error = refused(tooDeep, SMALL_LIMIT);

        // Assert
        assertFalse(error.getMessage().contains(SECRET));
        assertFalse(error.getMessage().contains("k4"));
        assertFalse(error.context().values().toString().contains(SECRET));
    }
}

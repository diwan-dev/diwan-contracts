// --- about start ---
// desc: Proves the kit's empty env: it holds no name, rejects malformed, too deep and null keys
// and prefixes the contract way, keeps the prefix of each snapshot and its text carries no value.
// outline: EmptyConfigEnvTest, segments, getOfAMissingKeyIsEmpty, keysOfAValidPrefixAreEmpty,
// keysAreUnmodifiable, malformedKeyFailsWithKeyMalformed, malformedPrefixFailsWithKeyMalformed,
// tooDeepKeyFailsWithKeyTooDeep, tooDeepPrefixFailsWithKeyTooDeep, nullKeyIsRejected,
// nullPrefixIsRejected, rootPrefixIsEmpty, snapshotChainJoinsPrefixes,
// malformedSnapshotPrefixFailsWithKeyMalformed, keysBelowAPrefixAtTheLimitAreTooDeep,
// nullSnapshotPrefixIsRejected, keysOfASnapshotAreEmptyAndUnmodifiable,
// requireOnASnapshotNamesTheFullKey, toStringHoldsNoValue
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmptyConfigEnvTest {

    private static String segments(int count) {
        return String.join(".", Collections.nCopies(count, "a"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "app.name"})
    void getOfAMissingKeyIsEmpty(String key) {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        Optional<String> value = env.get(key);

        // Assert
        assertFalse(value.isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "app", "app.db"})
    void keysOfAValidPrefixAreEmpty(String prefix) {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        Set<String> names = env.keys(prefix);

        // Assert
        assertTrue(names.isEmpty());
    }

    @Test
    void keysAreUnmodifiable() {
        // Arrange
        Set<String> names = new EmptyConfigEnv().keys("");

        // Act and assert
        assertThrows(UnsupportedOperationException.class, () -> names.add("x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ".a", "a.", "a..b"})
    void malformedKeyFailsWithKeyMalformed(String key) {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(DiwanContractsConfigKeyMalformedException.class, () -> env.get(key));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {".a", "a.", "a..b"})
    void malformedPrefixFailsWithKeyMalformed(String prefix) {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> env.keys(prefix));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @Test
    void tooDeepKeyFailsWithKeyTooDeep() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();
        String key = segments(ConfigSource.DEFAULT_MAX_KEY_DEPTH + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(DiwanContractsConfigKeyTooDeepException.class, () -> env.get(key));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
    }

    @Test
    void tooDeepPrefixFailsWithKeyTooDeep() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();
        String prefix = segments(ConfigSource.DEFAULT_MAX_KEY_DEPTH + 1);

        // Act
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> env.keys(prefix));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
    }

    @Test
    void nullKeyIsRejected() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act and assert
        assertThrows(NullPointerException.class, () -> env.get(null));
    }

    @Test
    void nullPrefixIsRejected() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> env.keys(null));

        // Assert
        assertEquals("prefix", error.getMessage());
    }

    @Test
    void rootPrefixIsEmpty() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        String prefix = env.prefix();

        // Assert
        assertEquals("", prefix);
    }

    @Test
    void snapshotChainJoinsPrefixes() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        String prefix = env.snapshot("a").snapshot("b").prefix();

        // Assert
        assertEquals("a.b", prefix);
    }

    @ParameterizedTest
    @ValueSource(strings = {".a", "a.", "a..b"})
    void malformedSnapshotPrefixFailsWithKeyMalformed(String prefix) {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> env.snapshot(prefix));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @Test
    void keysBelowAPrefixAtTheLimitAreTooDeep() {
        // Arrange: a prefix at the depth limit is valid, so the snapshot is taken
        String prefix = segments(ConfigSource.DEFAULT_MAX_KEY_DEPTH);
        ConfigSource env = new EmptyConfigEnv().snapshot(prefix);

        // Act
        DiwanContractsConfigKeyTooDeepException getError =
                assertThrows(DiwanContractsConfigKeyTooDeepException.class, () -> env.get("x"));
        DiwanContractsConfigKeyTooDeepException keysError =
                assertThrows(DiwanContractsConfigKeyTooDeepException.class, () -> env.keys("x"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, getError.errorCode());
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, keysError.errorCode());
    }

    @Test
    void nullSnapshotPrefixIsRejected() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        NullPointerException error =
                assertThrows(NullPointerException.class, () -> env.snapshot(null));

        // Assert
        assertEquals("prefix", error.getMessage());
    }

    @Test
    void keysOfASnapshotAreEmptyAndUnmodifiable() {
        // Arrange
        Set<String> names = new EmptyConfigEnv().snapshot("a").keys("");

        // Act and assert
        assertTrue(names.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> names.add("x"));
    }

    @Test
    void requireOnASnapshotNamesTheFullKey() {
        // Arrange
        ConfigSource branch = new EmptyConfigEnv().snapshot("a.b");

        // Act
        DiwanContractsConfigKeyMissingException error =
                assertThrows(
                        DiwanContractsConfigKeyMissingException.class, () -> branch.require("c"));

        // Assert
        assertEquals("a.b.c", error.context().get("key"));
    }

    @Test
    void toStringHoldsNoValue() {
        // Arrange
        EmptyConfigEnv env = new EmptyConfigEnv();

        // Act
        String text = env.toString();

        // Assert
        assertEquals("EmptyConfigEnv", text);
    }
}

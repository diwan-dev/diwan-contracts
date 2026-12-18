// --- about start ---
// desc: Proves the kit's empty env: it holds no name, rejects malformed and null keys and
// prefixes the contract way, and its text carries no value.
// outline: EmptyConfigEnvTest, getOfAMissingKeyIsEmpty, keysOfAValidPrefixAreEmpty,
// keysAreUnmodifiable, malformedKeyFailsWithKeyMalformed, malformedPrefixFailsWithKeyMalformed,
// nullKeyIsRejected, nullPrefixIsRejected, toStringHoldsNoValue
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmptyConfigEnvTest {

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

        // Act and assert
        assertThrows(NullPointerException.class, () -> env.keys(null));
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

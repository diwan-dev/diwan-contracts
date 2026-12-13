// --- about start ---
// desc: Tests the context helpers of DiwanContractsException and that ConfigException keeps its
// code, kind and context through them.
// outline: SampleContractsException
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.ConfigException;
import org.junit.jupiter.api.Test;

class DiwanContractsExceptionContextTest {

    private static final String SECRET = "secret-value-42";

    private static final class SampleContractsException extends DiwanContractsException {

        private static final long serialVersionUID = 1L;

        SampleContractsException(ErrorCode code, String message, Map<String, Object> context) {
            super(code, message, context);
        }

        static Map<String, Object> one(String key, Object value) {
            return context(key, value);
        }

        static Map<String, Object> two(String k1, Object v1, String k2, Object v2) {
            return context(k1, v1, k2, v2);
        }
    }

    @Test
    void oneKeyHelperReturnsTheEntry() {
        // Arrange
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("key", SECRET);

        // Act
        Map<String, Object> actual = SampleContractsException.one("key", SECRET);

        // Assert
        assertEquals(expected, actual);
    }

    @Test
    void oneKeyHelperReturnsAFreshMapEachCall() {
        // Arrange
        Map<String, Object> first = SampleContractsException.one("key", SECRET);

        // Act
        first.put("extra", "x");
        Map<String, Object> second = SampleContractsException.one("key", SECRET);

        // Assert
        assertNotSame(first, second);
        assertEquals(1, second.size());
    }

    @Test
    void twoKeyHelperKeepsCallOrder() {
        // Arrange
        String firstKey = "zeta";
        String secondKey = "alpha";

        // Act
        Map<String, Object> actual = SampleContractsException.two(firstKey, "1", secondKey, "2");

        // Assert
        assertEquals(List.of(firstKey, secondKey), new ArrayList<>(actual.keySet()));
        assertEquals("1", actual.get(firstKey));
        assertEquals("2", actual.get(secondKey));
    }

    @Test
    void twoKeyHelperReturnsAFreshMapEachCall() {
        // Arrange
        Map<String, Object> first = SampleContractsException.two("a", "1", "b", "2");

        // Act
        first.clear();
        Map<String, Object> second = SampleContractsException.two("a", "1", "b", "2");

        // Assert
        assertNotSame(first, second);
        assertEquals(2, second.size());
    }

    @Test
    void configExceptionKeyFactoryKeepsCodeKindAndContext() {
        // Arrange
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("key", "cache.ttl");

        // Act
        ConfigException error = ConfigException.keyMissing("cache.ttl");

        // Assert
        assertEquals(DiwanContractsErrorCode.CONFIG_KEY_MISSING, error.errorCode());
        assertEquals(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(expected, error.context());
    }

    @Test
    void configExceptionTwoKeyFactoryKeepsCodeKindAndContextOrder() {
        // Arrange
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("key", "a");
        expected.put("otherKey", "a.b");

        // Act
        ConfigException error = ConfigException.keysClash("a", "a.b");

        // Assert
        assertEquals(DiwanContractsErrorCode.CONFIG_KEYS_CLASH, error.errorCode());
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(expected, error.context());
        assertEquals(List.of("key", "otherKey"), new ArrayList<>(error.context().keySet()));
    }

    @Test
    void configExceptionTypeFactoryKeepsTypeNameContext() {
        // Arrange
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("key", "cache.ttl");
        expected.put("type", "int");

        // Act
        ConfigException error = ConfigException.valueInvalid("cache.ttl", int.class);

        // Assert
        assertEquals(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertEquals(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(expected, error.context());
    }
}

// --- about start ---
// desc: Tests DiwanException construction, context checks, message and type shape.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DiwanExceptionTest {

    private static final String SECRET_VALUE = "secret-row-value-42";

    private enum NullKeysCode implements ErrorCode {
        BROKEN;

        @Override
        public String namespace() {
            return "diwan.test";
        }

        @Override
        public String caseName() {
            return name();
        }

        @Override
        public ErrorKind kind() {
            return ErrorKind.INTERNAL;
        }

        @Override
        public Set<String> contextKeys() {
            return null;
        }
    }

    @Test
    void nullCodeIsRejected() {
        // Arrange
        Map<String, Object> context = new HashMap<>();

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(null, "msg", context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void nullMessageIsRejected() {
        // Arrange
        Map<String, Object> context = new HashMap<>();

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(TestErrorCode.PLAIN, null, context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void nullContextIsRejected() {
        // Arrange
        Map<String, Object> context = null;

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(TestErrorCode.PLAIN, "msg", context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void missingContextKeyIsRejectedWithoutLeakingValues() {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        context.put("table", SECRET_VALUE);

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> new TestPackageException(TestErrorCode.WITH_KEYS, "msg", context));

        // Assert
        assertTrue(thrown.getMessage().contains("column"));
        assertFalse(thrown.getMessage().contains(SECRET_VALUE));
    }

    @Test
    void undeclaredContextKeyIsRejectedByName() {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        context.put("extra", "value");

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> new TestPackageException(TestErrorCode.PLAIN, "msg", context));

        // Assert
        assertTrue(thrown.getMessage().contains("extra"));
    }

    @Test
    void nullContextKeyIsRejected() {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        context.put(null, "value");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(TestErrorCode.PLAIN, "msg", context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void nullContextValueIsRejected() {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        context.put("table", null);
        context.put("column", "c");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(TestErrorCode.WITH_KEYS, "msg", context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void callerChangesToItsMapDoNotReachTheException() {
        // Arrange
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("table", "users");
        source.put("column", "email");
        TestPackageException exception = new TestPackageException(TestErrorCode.WITH_KEYS, "msg", source);

        // Act
        source.put("table", "changed");
        source.put("extra", "added");
        source.remove("column");

        // Assert
        assertEquals(2, exception.context().size());
        assertEquals("users", exception.context().get("table"));
        assertEquals("email", exception.context().get("column"));
    }

    @Test
    void contextViewIsUnmodifiable() {
        // Arrange
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("table", "users");
        source.put("column", "email");
        TestPackageException exception = new TestPackageException(TestErrorCode.WITH_KEYS, "msg", source);

        // Act
        Map<String, Object> view = exception.context();

        // Assert
        assertThrows(UnsupportedOperationException.class, () -> view.put("table", "x"));
        assertThrows(UnsupportedOperationException.class, () -> view.remove("table"));
        assertThrows(UnsupportedOperationException.class, view::clear);
    }

    @Test
    void contextKeepsInsertionOrder() {
        // Arrange
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("table", "users");
        source.put("column", "email");
        TestPackageException exception = new TestPackageException(TestErrorCode.WITH_KEYS, "msg", source);

        // Act
        List<String> keys = new ArrayList<>(exception.context().keySet());

        // Assert
        assertEquals(List.of("table", "column"), keys);
    }

    @Test
    void codeWithNullContextKeysIsRejected() {
        // Arrange
        Map<String, Object> context = new HashMap<>();

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> new TestPackageException(NullKeysCode.BROKEN, "msg", context));

        // Assert
        assertNotNull(thrown);
    }

    @Test
    void messageIsCodePlusMessageAndNeverHoldsTheCauseText() {
        // Arrange
        Map<String, Object> context = Map.of("causeType", "java.io.IOException");
        IOException cause = new IOException("raw driver text");

        // Act
        TestPackageException exception =
                new TestPackageException(DiwanCoreErrorCode.UNKNOWN, "boom", context, cause);

        // Assert
        assertEquals("diwan.core.UNKNOWN: boom", exception.getMessage());
        assertFalse(exception.getMessage().contains("raw driver text"));
        assertSame(DiwanCoreErrorCode.UNKNOWN, exception.errorCode());
    }

    @Test
    void fourArgumentConstructorKeepsTheCause() {
        // Arrange
        IOException cause = new IOException("io");

        // Act
        TestPackageException exception =
                new TestPackageException(TestErrorCode.PLAIN, "msg", new HashMap<>(), cause);

        // Assert
        assertSame(cause, exception.getCause());
    }

    @Test
    void threeArgumentConstructorHasNoCause() {
        // Arrange
        Map<String, Object> context = new HashMap<>();

        // Act
        TestPackageException exception = new TestPackageException(TestErrorCode.PLAIN, "msg", context);

        // Assert
        assertNull(exception.getCause());
    }

    @Test
    void baseTypeCatchesAThrownPackageException() {
        // Arrange
        Map<String, Object> context = new HashMap<>();
        boolean caught = false;

        // Act
        try {
            throw new TestPackageException(TestErrorCode.PLAIN, "msg", context);
        } catch (DiwanException e) {
            caught = true;
        }

        // Assert
        assertTrue(caught);
    }

    @Test
    void baseTypeIsAbstractRuntimeExceptionWithOnlyProtectedConstructors() {
        // Arrange
        Class<DiwanException> type = DiwanException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isAbstract(type.getModifiers()));
        assertTrue(RuntimeException.class.isAssignableFrom(type));
        assertEquals(RuntimeException.class, type.getSuperclass());
        assertFalse(constructors.length == 0);
        for (Constructor<?> constructor : constructors) {
            assertTrue(Modifier.isProtected(constructor.getModifiers()), constructor.toString());
        }
    }
}

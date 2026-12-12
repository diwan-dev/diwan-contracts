// --- about start ---
// desc: Tests the shape of DiwanContractsException: abstract, protected constructors, kept code
// and context.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DiwanContractsExceptionShapeTest {

    private static final class SampleContractsException extends DiwanContractsException {

        private static final long serialVersionUID = 1L;

        SampleContractsException(ErrorCode code, String message, Map<String, Object> context) {
            super(code, message, context);
        }

        SampleContractsException(
                ErrorCode code, String message, Map<String, Object> context, Throwable cause) {
            super(code, message, context, cause);
        }
    }

    @Test
    void typeIsPublicAbstractAndExtendsDiwanException() {
        // Arrange
        Class<?> type = DiwanContractsException.class;

        // Act
        int modifiers = type.getModifiers();

        // Assert
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isAbstract(modifiers));
        assertSame(DiwanException.class, type.getSuperclass());
    }

    @Test
    void bothConstructorsAreProtected() {
        // Arrange
        Constructor<?>[] constructors = DiwanContractsException.class.getDeclaredConstructors();

        // Act
        int count = constructors.length;

        // Assert
        assertEquals(2, count);
        for (Constructor<?> constructor : constructors) {
            assertTrue(Modifier.isProtected(constructor.getModifiers()), constructor.toString());
        }
    }

    @Test
    void subclassKeepsCodeAndContext() {
        // Arrange
        Map<String, Object> context = Map.of("table", "users", "column", "id");

        // Act
        SampleContractsException thrown =
                new SampleContractsException(TestErrorCode.WITH_KEYS, "boom", context);

        // Assert
        assertSame(TestErrorCode.WITH_KEYS, thrown.errorCode());
        assertEquals(context, thrown.context());
    }

    @Test
    void subclassKeepsTheCause() {
        // Arrange
        IllegalStateException cause = new IllegalStateException("root");

        // Act
        SampleContractsException thrown =
                new SampleContractsException(TestErrorCode.PLAIN, "boom", Map.of(), cause);

        // Assert
        assertSame(cause, thrown.getCause());
    }
}

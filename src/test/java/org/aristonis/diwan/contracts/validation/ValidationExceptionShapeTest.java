// --- about start ---
// desc: Tests the shape of ValidationException: final, private constructors, four public
//   factories and one public errors accessor.
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.junit.jupiter.api.Test;

class ValidationExceptionShapeTest {

    @Test
    void typeIsPublicAndFinal() {
        // Arrange
        Class<?> type = ValidationException.class;

        // Act
        int modifiers = type.getModifiers();

        // Assert
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isFinal(modifiers));
    }

    @Test
    void typeExtendsDiwanContractsException() {
        // Arrange
        Class<?> type = ValidationException.class;

        // Act
        Class<?> parent = type.getSuperclass();

        // Assert
        assertSame(DiwanContractsException.class, parent);
    }

    @Test
    void everyConstructorIsPrivate() {
        // Arrange
        Constructor<?>[] constructors = ValidationException.class.getDeclaredConstructors();

        // Act
        int count = constructors.length;

        // Assert
        assertTrue(count > 0);
        for (Constructor<?> constructor : constructors) {
            assertTrue(Modifier.isPrivate(constructor.getModifiers()), constructor.toString());
        }
    }

    @Test
    void exactlyFourPublicStaticFactoriesExist() {
        // Arrange
        Set<String> names = new TreeSet<>();

        // Act
        for (Method method : ValidationException.class.getDeclaredMethods()) {
            int modifiers = method.getModifiers();
            if (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers)) {
                names.add(method.getName());
                assertSame(ValidationException.class, method.getReturnType(), method.toString());
            }
        }

        // Assert
        Set<String> expected = new TreeSet<>();
        expected.add("failed");
        expected.add("alreadyRun");
        expected.add("verifierUnavailable");
        expected.add("runInProgress");
        assertEquals(expected, names);
    }

    @Test
    void errorsIsAPublicInstanceMethodReturningValidationErrors() throws Exception {
        // Arrange
        Method method = ValidationException.class.getDeclaredMethod("errors");

        // Act
        int modifiers = method.getModifiers();

        // Assert
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(!Modifier.isStatic(modifiers));
        assertSame(ValidationErrors.class, method.getReturnType());
    }
}

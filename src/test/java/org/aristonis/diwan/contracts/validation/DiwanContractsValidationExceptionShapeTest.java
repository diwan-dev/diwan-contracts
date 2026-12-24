// --- about start ---
// desc: Tests the shape of the validation exceptions: an abstract base with only protected
//   constructors and the final cases that extend it.
// outline: DiwanContractsValidationExceptionShapeTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;
import org.junit.jupiter.api.Test;

class DiwanContractsValidationExceptionShapeTest {

    private static final List<Class<?>> CASES = Arrays.<Class<?>>asList(
            DiwanContractsValidationFailedException.class,
            DiwanContractsValidationAlreadyRunException.class,
            DiwanContractsValidationVerifierUnavailableException.class,
            DiwanContractsValidationRunInProgressException.class,
            DiwanContractsValidationTypeRuleDuplicateException.class,
            DiwanContractsValidationRuleMisplacedException.class);

    @Test
    void baseIsPublicAbstractAndExtendsDiwanContractsException() {
        // Arrange
        Class<?> type = DiwanContractsValidationException.class;

        // Act
        int modifiers = type.getModifiers();

        // Assert
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isAbstract(modifiers));
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }

    @Test
    void baseHasOnlyProtectedConstructors() {
        // Arrange
        Constructor<?>[] constructors =
                DiwanContractsValidationException.class.getDeclaredConstructors();

        // Act
        int count = constructors.length;

        // Assert
        assertTrue(count > 0);
        for (Constructor<?> constructor : constructors) {
            int modifiers = constructor.getModifiers();
            assertFalse(Modifier.isPublic(modifiers), constructor.toString());
            assertTrue(Modifier.isProtected(modifiers), constructor.toString());
            assertFalse(Modifier.isPrivate(modifiers), constructor.toString());
        }
    }

    @Test
    void baseDeclaresNoFieldAndNoMethod() {
        // Arrange
        Class<?> type = DiwanContractsValidationException.class;

        // Act
        int fields = 0;
        for (java.lang.reflect.Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                fields++;
            }
        }

        // Assert
        assertEquals(0, fields);
        assertEquals(0, Arrays.stream(type.getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .count());
    }

    @Test
    void everyCaseIsPublicFinalAndExtendsTheBase() {
        // Arrange and Act and Assert
        for (Class<?> type : CASES) {
            assertTrue(Modifier.isPublic(type.getModifiers()), type.getName());
            assertTrue(Modifier.isFinal(type.getModifiers()), type.getName());
            assertSame(DiwanContractsValidationException.class, type.getSuperclass());
        }
    }

    @Test
    void everyCaseHasExactlyOnePublicConstructor() {
        // Arrange and Act and Assert
        for (Class<?> type : CASES) {
            int publicCount = 0;
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                if (Modifier.isPublic(constructor.getModifiers())) {
                    publicCount++;
                }
            }
            assertEquals(1, publicCount, type.getName());
        }
    }

    @Test
    void failedConstructorTakesValidationErrors() throws Exception {
        // Arrange
        Constructor<?> constructor =
                DiwanContractsValidationFailedException.class
                        .getConstructor(ValidationErrors.class);

        // Act
        int count = constructor.getParameterCount();

        // Assert
        assertEquals(1, count);
    }

    @Test
    void errorsIsAPublicInstanceMethodOfTheFailedCaseOnly() throws Exception {
        // Arrange
        Method method = DiwanContractsValidationFailedException.class.getDeclaredMethod("errors");

        // Act
        int modifiers = method.getModifiers();

        // Assert
        assertTrue(Modifier.isPublic(modifiers));
        assertFalse(Modifier.isStatic(modifiers));
        assertSame(ValidationErrors.class, method.getReturnType());
        for (Class<?> type : CASES.subList(1, CASES.size())) {
            for (Method other : type.getDeclaredMethods()) {
                assertFalse("errors".equals(other.getName()), type.getName());
            }
        }
    }
}

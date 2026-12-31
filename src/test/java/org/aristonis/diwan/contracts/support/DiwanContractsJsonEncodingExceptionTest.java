// --- about start ---
// desc: Tests the JSON encoding exception base: abstract, protected constructor only. The case
// classes are tested in support.exception.
// outline: DiwanContractsJsonEncodingExceptionTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.junit.jupiter.api.Test;

class DiwanContractsJsonEncodingExceptionTest {

    @Test
    void baseIsAbstractWithOnlyAProtectedConstructor() {
        // Arrange
        Class<?> type = DiwanContractsJsonEncodingException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isAbstract(type.getModifiers()));
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertEquals(1, constructors.length);
        int modifiers = constructors[0].getModifiers();
        assertFalse(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isProtected(modifiers));
        assertFalse(Modifier.isPrivate(modifiers));
        assertEquals(0, type.getConstructors().length);
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }
}

// --- about start ---
// desc: Tests the config exception base: abstract, protected constructor only. The case
// classes are tested in config.exception.
// outline: DiwanContractsConfigExceptionTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.junit.jupiter.api.Test;

class DiwanContractsConfigExceptionTest {

    @Test
    void baseIsAbstractWithOnlyAProtectedConstructor() {
        // Arrange
        Class<?> type = DiwanContractsConfigException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isAbstract(type.getModifiers()));
        assertEquals(1, constructors.length);
        assertFalse(Modifier.isPublic(constructors[0].getModifiers()));
        assertTrue(Modifier.isProtected(constructors[0].getModifiers()));
        assertEquals(0, type.getConstructors().length);
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }
}

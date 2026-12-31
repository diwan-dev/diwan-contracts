// --- about start ---
// desc: Tests the message bag exception base: abstract, protected constructors only, and a base
// catch covers the empty-message case. The case is tested in support.exception.
// outline: DiwanContractsMessageBagExceptionTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class DiwanContractsMessageBagExceptionTest {

    private static final String KEY = "email";

    @Test
    void baseClassCatchesTheEmptyMessageCase() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();

        // Act
        DiwanContractsMessageBagException error =
                assertThrows(DiwanContractsMessageBagException.class, () -> bag.add(KEY, ""));

        // Assert
        assertSame(DiwanContractsErrorCode.MESSAGE_EMPTY, error.errorCode());
    }

    @Test
    void bagBaseIsAbstractWithOnlyAProtectedConstructor() {
        // Arrange
        Class<?> base = DiwanContractsMessageBagException.class;

        // Act
        Constructor<?>[] declared = base.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isAbstract(base.getModifiers()));
        assertEquals(0, base.getConstructors().length);
        for (Constructor<?> constructor : declared) {
            int modifiers = constructor.getModifiers();
            assertFalse(Modifier.isPublic(modifiers));
            assertTrue(Modifier.isProtected(modifiers));
        }
    }
}

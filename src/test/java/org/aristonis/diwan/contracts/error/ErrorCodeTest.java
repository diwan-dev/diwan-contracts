// --- about start ---
// desc: Tests the ErrorCode contract: the joined code and the shape of the interface.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Serializable;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ErrorCodeTest {

    @Test
    void codeJoinsNamespaceAndNameWithDot() {
        // Arrange
        ErrorCode code = TestErrorCode.WITH_KEYS;

        // Act
        String value = code.code();

        // Assert
        assertEquals("diwan.test.WITH_KEYS", value);
    }

    @Test
    void codeOfPlainConstantJoinsNamespaceAndName() {
        // Arrange
        ErrorCode code = TestErrorCode.PLAIN;

        // Act
        String value = code.code();

        // Assert
        assertEquals("diwan.test.PLAIN", value);
    }

    @Test
    void errorCodeExtendsSerializable() {
        // Arrange
        Class<ErrorCode> type = ErrorCode.class;

        // Act
        boolean isInterface = type.isInterface();
        boolean extendsSerializable = Serializable.class.isAssignableFrom(type);

        // Assert
        assertTrue(isInterface);
        assertTrue(extendsSerializable);
    }

    @Test
    void namespaceNameKindAndContextKeysAreAbstract() throws NoSuchMethodException {
        // Arrange
        String[] abstractMethods = {"namespace", "caseName", "kind", "contextKeys"};

        // Act & Assert
        for (String methodName : abstractMethods) {
            Method method = ErrorCode.class.getDeclaredMethod(methodName);
            assertTrue(Modifier.isAbstract(method.getModifiers()), methodName + " must be abstract");
        }
    }

    @Test
    void interfaceDeclaresNoMethodNamedName() {
        // Arrange
        Method[] methods = ErrorCode.class.getDeclaredMethods();

        // Act
        boolean hasName = Arrays.stream(methods).anyMatch(method -> method.getName().equals("name"));

        // Assert
        assertFalse(hasName);
    }

    @Test
    void codeIsADefaultMethod() throws NoSuchMethodException {
        // Arrange
        Method method = ErrorCode.class.getDeclaredMethod("code");

        // Act
        boolean isDefault = method.isDefault();

        // Assert
        assertTrue(isDefault);
    }
}

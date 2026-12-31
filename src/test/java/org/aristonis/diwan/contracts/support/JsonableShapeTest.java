// --- about start ---
// desc: Tests the declared methods of Jsonable by reflection, on the test side only.
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class JsonableShapeTest {

    private static final int EXPECTED_METHOD_COUNT = 2;
    private static final int NO_PARAMETERS = 0;
    private static final int NO_TYPE_PARAMETERS = 0;

    @Test
    void declaresExactlyTwoMethodsNamedToJson() {
        // Arrange
        Class<?> type = Jsonable.class;

        // Act: coverage tools add a synthetic method to an interface with a default body
        Method[] declared = Arrays.stream(type.getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .toArray(Method[]::new);

        // Assert
        assertTrue(type.isInterface());
        assertEquals(EXPECTED_METHOD_COUNT, declared.length);
        assertTrue(Arrays.stream(declared).allMatch(m -> "toJson".equals(m.getName())));
    }

    @Test
    void encoderOverloadIsDefaultTakesOneEncoderAndReturnsString() throws NoSuchMethodException {
        // Arrange
        Method overload = Jsonable.class.getDeclaredMethod("toJson", JsonEncoder.class);

        // Act
        boolean isDefault = overload.isDefault();

        // Assert
        assertTrue(isDefault);
        assertEquals(String.class, overload.getReturnType());
        assertEquals(1, overload.getParameterCount());
    }

    @Test
    void encoderOverloadReturnsTheNoArgumentText() {
        // Arrange
        Jsonable jsonable = () -> "{}";
        JsonEncoder encoder = new NullEncoder();

        // Act
        String text = jsonable.toJson(encoder);

        // Assert
        assertEquals("{}", text);
    }

    @Test
    void encoderOverloadRejectsNullEncoder() {
        // Arrange
        Jsonable jsonable = () -> "{}";

        // Act and Assert
        assertThrows(NullPointerException.class, () -> jsonable.toJson(null));
    }

    @Test
    void toJsonReturnsStringAndTakesNoParameter() {
        // Arrange
        Method toJson = onlyDeclaredMethod();

        // Act
        Class<?> returnType = toJson.getReturnType();
        int parameterCount = toJson.getParameterCount();

        // Assert
        assertEquals(String.class, returnType);
        assertEquals(NO_PARAMETERS, parameterCount);
    }

    @Test
    void noArgumentToJsonIsAbstractAndNotDefault() {
        // Arrange
        Method toJson = onlyDeclaredMethod();

        // Act
        boolean isAbstract = Modifier.isAbstract(toJson.getModifiers());
        boolean isDefault = toJson.isDefault();

        // Assert
        assertTrue(isAbstract);
        assertFalse(isDefault);
    }

    @Test
    void toJsonIsNotGeneric() {
        // Arrange
        Method toJson = onlyDeclaredMethod();

        // Act
        int typeParameterCount = toJson.getTypeParameters().length;

        // Assert
        assertEquals(NO_TYPE_PARAMETERS, typeParameterCount);
    }

    @Test
    void toJsonDeclaresOnlyUncheckedExceptions() {
        // Arrange
        Method toJson = onlyDeclaredMethod();

        // Act
        Class<?>[] thrown = toJson.getExceptionTypes();

        // Assert
        assertTrue(Arrays.stream(thrown).allMatch(JsonableShapeTest::isUnchecked));
    }

    private static Method onlyDeclaredMethod() {
        try {
            return Jsonable.class.getDeclaredMethod("toJson");
        } catch (NoSuchMethodException e) {
            throw new AssertionError("Jsonable lacks toJson()", e);
        }
    }

    private static final class NullEncoder implements JsonEncoder {
        @Override
        public String encode(Object value) {
            return "null";
        }

        @Override
        public String encodePretty(Object value) {
            return "null";
        }
    }

    private static boolean isUnchecked(Class<?> thrown) {
        return RuntimeException.class.isAssignableFrom(thrown)
                || Error.class.isAssignableFrom(thrown);
    }
}

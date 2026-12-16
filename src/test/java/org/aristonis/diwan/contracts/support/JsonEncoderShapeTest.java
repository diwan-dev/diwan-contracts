// --- about start ---
// desc: Tests the declared members of JsonEncoder by reflection, on the test side only.
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class JsonEncoderShapeTest {

    private static final int EXPECTED_METHOD_COUNT = 3;
    private static final int EXPECTED_MAX_DEPTH = 512;

    @Test
    void declaresExactlyEncodeEncodePrettyAndMaxDepth() {
        // Arrange
        Class<?> type = JsonEncoder.class;

        // Act
        String[] names = Arrays.stream(type.getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .map(Method::getName)
                .sorted()
                .toArray(String[]::new);

        // Assert
        assertTrue(type.isInterface());
        assertEquals(EXPECTED_METHOD_COUNT, names.length);
        assertArrayEquals(new String[] {"encode", "encodePretty", "maxDepth"}, names);
    }

    @Test
    void encodeReturnsStringFromOneObjectParameter() {
        // Arrange
        Method encode = declaredNamed("encode");

        // Act
        Class<?> returnType = encode.getReturnType();
        Class<?>[] parameterTypes = encode.getParameterTypes();

        // Assert
        assertEquals(String.class, returnType);
        assertArrayEquals(new Class<?>[] {Object.class}, parameterTypes);
    }

    @Test
    void encodePrettyReturnsStringFromOneObjectParameter() {
        // Arrange
        Method encodePretty = declaredNamed("encodePretty");

        // Act
        Class<?> returnType = encodePretty.getReturnType();
        Class<?>[] parameterTypes = encodePretty.getParameterTypes();

        // Assert
        assertEquals(String.class, returnType);
        assertArrayEquals(new Class<?>[] {Object.class}, parameterTypes);
    }

    @Test
    void encodeAndEncodePrettyDeclareNoThrowsClause() {
        // Arrange
        Method encode = declaredNamed("encode");
        Method encodePretty = declaredNamed("encodePretty");

        // Act
        int encodeThrows = encode.getExceptionTypes().length;
        int encodePrettyThrows = encodePretty.getExceptionTypes().length;

        // Assert
        assertEquals(0, encodeThrows);
        assertEquals(0, encodePrettyThrows);
    }

    @Test
    void defaultMaxDepthIsPublicStaticFinalIntOf512() throws ReflectiveOperationException {
        // Arrange
        Field maxDepth = JsonEncoder.class.getField("DEFAULT_MAX_DEPTH");

        // Act
        int value = maxDepth.getInt(null);
        int modifiers = maxDepth.getModifiers();

        // Assert
        assertEquals(int.class, maxDepth.getType());
        assertEquals(EXPECTED_MAX_DEPTH, value);
        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isStatic(modifiers));
        assertTrue(Modifier.isFinal(modifiers));
    }

    @Test
    void noMaxDepthFieldRemains() {
        // Arrange
        Class<?> type = JsonEncoder.class;

        // Act and Assert
        assertThrows(NoSuchFieldException.class, () -> type.getField("MAX_DEPTH"));
    }

    @Test
    void maxDepthDefaultReturnsTheDefaultConstant() {
        // Arrange
        JsonEncoder encoder = new JsonEncoder() {
            @Override
            public String encode(Object value) {
                return "";
            }

            @Override
            public String encodePretty(Object value) {
                return "";
            }
        };

        // Act
        int limit = encoder.maxDepth();

        // Assert
        assertEquals(JsonEncoder.DEFAULT_MAX_DEPTH, limit);
    }

    private static Method declaredNamed(String name) {
        return Arrays.stream(JsonEncoder.class.getDeclaredMethods())
                .filter(method -> method.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("JsonEncoder declares no method " + name));
    }
}

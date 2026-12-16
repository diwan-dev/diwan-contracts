// --- about start ---
// desc: Tests JsonEncodingException: codes, kinds, contexts, messages, shape and serialization.
// The too-deep error is built with a limit other than the default.
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class JsonEncodingExceptionTest {

    private static final String TYPE_NAME = "java.lang.Thread";
    private static final int LIMIT = 40;
    private static final int DEPTH = 41;

    @Test
    void unsupportedTypeHasItsCodeKindAndTypeContext() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.unsupportedType(Thread.class);

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertEquals(Collections.singletonMap("type", TYPE_NAME), error.context());
        assertTrue(error.getMessage().contains(TYPE_NAME));
    }

    @Test
    void notFiniteHasItsCodeKindAndEmptyContext() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.notFinite();

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_NOT_FINITE, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertTrue(error.context().isEmpty());
    }

    @Test
    void keyNotStringHasItsCodeKindAndTypeContext() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.keyNotString(Thread.class);

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_KEY_NOT_STRING, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertEquals(Collections.singletonMap("type", TYPE_NAME), error.context());
        assertTrue(error.getMessage().contains(TYPE_NAME));
    }

    @Test
    void messagesNameOnlyTheTypeOrTheLimitAndNeverAValue() {
        // Arrange
        JsonEncodingException unsupported = JsonEncodingException.unsupportedType(Thread.class);
        JsonEncodingException keyType = JsonEncodingException.keyNotString(Thread.class);
        JsonEncodingException keyNull = JsonEncodingException.keyNotString();
        JsonEncodingException deep = JsonEncodingException.tooDeep(LIMIT, DEPTH);

        // Act and Assert
        assertEquals(
                "diwan.contracts.JSON_UNSUPPORTED_TYPE: "
                        + "A value of this type cannot be written as JSON: java.lang.Thread",
                unsupported.getMessage());
        assertEquals(
                "diwan.contracts.JSON_KEY_NOT_STRING: "
                        + "A map key is not a string: java.lang.Thread",
                keyType.getMessage());
        assertEquals(
                "diwan.contracts.JSON_KEY_NOT_STRING: A map key is not a string: null",
                keyNull.getMessage());
        assertEquals(
                "diwan.contracts.JSON_TOO_DEEP: "
                        + "A value is nested deeper than the limit of 40 levels",
                deep.getMessage());
    }

    @Test
    void keyNotStringWithoutTypeNamesTheTextNull() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.keyNotString();

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_KEY_NOT_STRING, code);
        assertEquals(Collections.singletonMap("type", "null"), error.context());
    }

    @Test
    void tooDeepNamesTheGivenLimitAndHasDepthAndLimitContext() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.tooDeep(LIMIT, DEPTH);

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_TOO_DEEP, code);
        assertSame(ErrorKind.USAGE, code.kind());
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("depth", DEPTH);
        expected.put("limit", LIMIT);
        assertEquals(expected, error.context());
        assertTrue(error.getMessage().contains("40"));
        assertFalse(error.getMessage().contains("512"));
    }

    @Test
    void invalidTextHasItsCodeKindAndEmptyContext() {
        // Arrange
        JsonEncodingException error = JsonEncodingException.invalidText();

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_INVALID_TEXT, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertTrue(error.context().isEmpty());
    }

    @Test
    void messagesAreFixedTextWithTheCodeName() {
        // Arrange
        JsonEncodingException notFinite = JsonEncodingException.notFinite();
        JsonEncodingException invalidText = JsonEncodingException.invalidText();

        // Act
        String first = notFinite.getMessage();
        String second = invalidText.getMessage();

        // Assert
        assertEquals(
                "diwan.contracts.JSON_NOT_FINITE: A floating-point value is NaN or infinite",
                first);
        assertEquals(
                "diwan.contracts.JSON_INVALID_TEXT: "
                        + "A string holds a lone or reversed UTF-16 surrogate",
                second);
    }

    @Test
    void noFactoryAttachesACause() {
        // Arrange
        JsonEncodingException[] errors = {
            JsonEncodingException.unsupportedType(Thread.class),
            JsonEncodingException.notFinite(),
            JsonEncodingException.keyNotString(Thread.class),
            JsonEncodingException.keyNotString(),
            JsonEncodingException.tooDeep(LIMIT, DEPTH),
            JsonEncodingException.invalidText()
        };

        // Act and Assert
        for (JsonEncodingException error : errors) {
            assertNull(error.getCause());
        }
    }

    @Test
    void classFactoriesRejectANullType() {
        // Arrange
        Class<?> type = null;

        // Act and Assert
        assertThrows(
                NullPointerException.class, () -> JsonEncodingException.unsupportedType(type));
        assertThrows(NullPointerException.class, () -> JsonEncodingException.keyNotString(type));
    }

    @Test
    void serializationRoundTripKeepsCodeMessageAndContext() throws Exception {
        // Arrange
        JsonEncodingException original = JsonEncodingException.tooDeep(LIMIT, DEPTH);

        // Act
        JsonEncodingException copy = roundTrip(original);

        // Assert
        assertSame(original.errorCode(), copy.errorCode());
        assertEquals(original.getMessage(), copy.getMessage());
        assertEquals(original.context(), copy.context());
        assertFalse(copy.context().isEmpty());
    }

    @Test
    void classIsFinalWithOnlyAPrivateConstructor() {
        // Arrange
        Class<?> type = JsonEncodingException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, type.getConstructors().length);
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }

    @Test
    void classHasSixPublicStaticFactoriesNamedForTheFiveCodes() {
        // Arrange
        Class<?> type = JsonEncodingException.class;
        Set<String> expectedNames =
                new TreeSet<>(
                        Arrays.asList(
                                "unsupportedType",
                                "notFinite",
                                "keyNotString",
                                "tooDeep",
                                "invalidText"));

        // Act
        List<Method> factories = publicStaticFactories(type);
        Set<String> names = new TreeSet<>();
        for (Method factory : factories) {
            names.add(factory.getName());
        }

        // Assert
        assertEquals(6, factories.size());
        assertEquals(expectedNames, names);
    }

    private static List<Method> publicStaticFactories(Class<?> type) {
        List<Method> factories = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            boolean isFactory =
                    Modifier.isPublic(method.getModifiers())
                            && Modifier.isStatic(method.getModifiers())
                            && method.getReturnType() == type;
            if (isFactory) {
                factories.add(method);
            }
        }
        return factories;
    }

    private static JsonEncodingException roundTrip(JsonEncodingException original)
            throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (JsonEncodingException) in.readObject();
        }
    }
}

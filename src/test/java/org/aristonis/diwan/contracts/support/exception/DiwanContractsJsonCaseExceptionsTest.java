// --- about start ---
// desc: Tests the JSON encoding case classes: one class per code, contexts and their key order,
// messages, null checks, shape and serialization. The too-deep error uses a limit other than the
// default.
// outline: DiwanContractsJsonCaseExceptionsTest
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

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
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonInvalidTextException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonKeyNotStringException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;
import org.junit.jupiter.api.Test;

class DiwanContractsJsonCaseExceptionsTest {

    private static final String TYPE_NAME = "java.lang.Thread";
    private static final int LIMIT = 40;
    private static final int DEPTH = 41;

    @Test
    void unsupportedTypeHasItsClassCodeKindAndTypeContext() {
        // Arrange
        Class<?> thrown = Thread.class;

        // Act
        DiwanContractsJsonEncodingException error =
                assertThrows(
                        DiwanContractsJsonUnsupportedTypeException.class,
                        () -> {
                            throw new DiwanContractsJsonUnsupportedTypeException(thrown);
                        });
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertEquals(Collections.singletonMap("type", TYPE_NAME), error.context());
        assertEquals(
                "diwan.contracts.JSON_UNSUPPORTED_TYPE: "
                        + "A value of this type cannot be written as JSON: java.lang.Thread",
                error.getMessage());
    }

    @Test
    void notFiniteHasItsClassCodeKindAndEmptyContext() {
        // Arrange and Act
        DiwanContractsJsonEncodingException error =
                assertThrows(
                        DiwanContractsJsonNotFiniteException.class,
                        () -> {
                            throw new DiwanContractsJsonNotFiniteException();
                        });
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_NOT_FINITE, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertTrue(error.context().isEmpty());
        assertEquals(
                "diwan.contracts.JSON_NOT_FINITE: A floating-point value is NaN or infinite",
                error.getMessage());
    }

    @Test
    void keyNotStringWithATypeHasItsClassCodeKindAndTypeContext() {
        // Arrange
        Class<?> keyType = Thread.class;

        // Act
        DiwanContractsJsonEncodingException error =
                assertThrows(
                        DiwanContractsJsonKeyNotStringException.class,
                        () -> {
                            throw new DiwanContractsJsonKeyNotStringException(keyType);
                        });
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_KEY_NOT_STRING, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertEquals(Collections.singletonMap("type", TYPE_NAME), error.context());
        assertEquals(
                "diwan.contracts.JSON_KEY_NOT_STRING: "
                        + "A map key is not a string: java.lang.Thread",
                error.getMessage());
    }

    @Test
    void keyNotStringWithoutATypeNamesTheTextNull() {
        // Arrange
        DiwanContractsJsonKeyNotStringException error =
                new DiwanContractsJsonKeyNotStringException();

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_KEY_NOT_STRING, code);
        assertEquals(Collections.singletonMap("type", "null"), error.context());
        assertEquals(
                "diwan.contracts.JSON_KEY_NOT_STRING: A map key is not a string: null",
                error.getMessage());
    }

    @Test
    void tooDeepKeepsTheGivenLimitAndDepthInContextAndMessage() {
        // Arrange and Act
        DiwanContractsJsonEncodingException error =
                assertThrows(
                        DiwanContractsJsonTooDeepException.class,
                        () -> {
                            throw new DiwanContractsJsonTooDeepException(LIMIT, DEPTH);
                        });
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_TOO_DEEP, code);
        assertSame(ErrorKind.USAGE, code.kind());
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("depth", DEPTH);
        expected.put("limit", LIMIT);
        assertEquals(expected, error.context());
        assertEquals(List.of("depth", "limit"), new ArrayList<>(error.context().keySet()));
        assertEquals(
                "diwan.contracts.JSON_TOO_DEEP: "
                        + "A value is nested deeper than the limit of 40 levels",
                error.getMessage());
        assertFalse(error.getMessage().contains("512"));
    }

    @Test
    void invalidTextHasItsClassCodeKindAndEmptyContext() {
        // Arrange and Act
        DiwanContractsJsonEncodingException error =
                assertThrows(
                        DiwanContractsJsonInvalidTextException.class,
                        () -> {
                            throw new DiwanContractsJsonInvalidTextException();
                        });
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.JSON_INVALID_TEXT, code);
        assertSame(ErrorKind.USAGE, code.kind());
        assertTrue(error.context().isEmpty());
        assertEquals(
                "diwan.contracts.JSON_INVALID_TEXT: "
                        + "A string holds a lone or reversed UTF-16 surrogate",
                error.getMessage());
    }

    @Test
    void noCaseClassAttachesACause() {
        // Arrange
        DiwanContractsJsonEncodingException[] errors = {
            new DiwanContractsJsonUnsupportedTypeException(Thread.class),
            new DiwanContractsJsonNotFiniteException(),
            new DiwanContractsJsonKeyNotStringException(Thread.class),
            new DiwanContractsJsonKeyNotStringException(),
            new DiwanContractsJsonTooDeepException(LIMIT, DEPTH),
            new DiwanContractsJsonInvalidTextException()
        };

        // Act and Assert
        for (DiwanContractsJsonEncodingException error : errors) {
            assertNull(error.getCause());
        }
    }

    @Test
    void classConstructorsRejectANullType() {
        // Arrange
        Class<?> type = null;

        // Act and Assert
        assertThrows(
                NullPointerException.class,
                () -> new DiwanContractsJsonUnsupportedTypeException(type));
        assertThrows(
                NullPointerException.class,
                () -> new DiwanContractsJsonKeyNotStringException(type));
    }

    @Test
    void serializationRoundTripKeepsClassCodeMessageAndContext() throws Exception {
        // Arrange
        DiwanContractsJsonTooDeepException original =
                new DiwanContractsJsonTooDeepException(LIMIT, DEPTH);

        // Act
        Object copy = roundTrip(original);

        // Assert
        DiwanContractsJsonTooDeepException read = (DiwanContractsJsonTooDeepException) copy;
        assertSame(original.errorCode(), read.errorCode());
        assertEquals(original.getMessage(), read.getMessage());
        assertEquals(original.context(), read.context());
        assertEquals(
                new ArrayList<>(original.context().keySet()),
                new ArrayList<>(read.context().keySet()));
        assertFalse(read.context().isEmpty());
    }

    @Test
    void caseClassesAreFinalPublicSubclassesOfTheBaseWithoutStaticFactories() {
        // Arrange
        Class<?>[] cases = {
            DiwanContractsJsonUnsupportedTypeException.class,
            DiwanContractsJsonNotFiniteException.class,
            DiwanContractsJsonKeyNotStringException.class,
            DiwanContractsJsonTooDeepException.class,
            DiwanContractsJsonInvalidTextException.class
        };

        // Act and Assert
        for (Class<?> type : cases) {
            assertTrue(Modifier.isFinal(type.getModifiers()), type.getName());
            assertSame(DiwanContractsJsonEncodingException.class, type.getSuperclass());
            assertTrue(type.getConstructors().length >= 1, type.getName());
            for (java.lang.reflect.Method method : type.getDeclaredMethods()) {
                if (method.isSynthetic()) {
                    continue;
                }
                assertFalse(Modifier.isStatic(method.getModifiers()), method.toString());
            }
        }
        assertEquals(2, DiwanContractsJsonKeyNotStringException.class.getConstructors().length);
    }

    private static Object roundTrip(Object original) throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();
        }
    }
}

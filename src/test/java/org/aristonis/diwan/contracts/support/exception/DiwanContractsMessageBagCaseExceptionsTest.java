// --- about start ---
// desc: Tests the message bag error case: the empty-message class, code, kind, context, message,
// null check, shape and serialization.
// outline: DiwanContractsMessageBagCaseExceptionsTest
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.support.DiwanContractsMessageBagException;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.junit.jupiter.api.Test;

class DiwanContractsMessageBagCaseExceptionsTest {

    private static final String KEY = "email";
    private static final String SECRET = "secret-value-42";

    @Test
    void emptyMessageRaisesTheMessageEmptyCaseWithUsageCodeAndKind() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();

        // Act
        DiwanContractsMessageEmptyException error =
                assertThrows(DiwanContractsMessageEmptyException.class, () -> bag.add(KEY, ""));

        // Assert
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();
        assertSame(DiwanContractsErrorCode.MESSAGE_EMPTY, code);
        assertSame(ErrorKind.USAGE, code.kind());
    }

    @Test
    void emptyMessageContextHoldsExactlyTheKey() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();

        // Act
        DiwanContractsMessageEmptyException error =
                assertThrows(DiwanContractsMessageEmptyException.class, () -> bag.add(KEY, ""));

        // Assert
        assertEquals(Collections.singletonMap("key", KEY), error.context());
    }

    @Test
    void emptyMessageTextIsFixedAndNeverCarriesTheKey() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();

        // Act
        DiwanContractsMessageEmptyException error =
                assertThrows(DiwanContractsMessageEmptyException.class, () -> bag.add(SECRET, ""));

        // Assert
        String text = error.getMessage();
        assertEquals(
                "diwan.contracts.MESSAGE_EMPTY: A message bag cannot hold an empty message", text);
        assertFalse(text.contains(SECRET));
    }

    @Test
    void constructorWithNullKeyFailsWithNullPointerException() {
        // Arrange
        String key = null;

        // Act and Assert
        assertThrows(
                NullPointerException.class, () -> new DiwanContractsMessageEmptyException(key));
    }

    @Test
    void serializationRoundTripKeepsCodeMessageAndContext() throws Exception {
        // Arrange
        DiwanContractsMessageEmptyException original =
                new DiwanContractsMessageEmptyException(KEY);

        // Act
        DiwanContractsMessageEmptyException copy = roundTrip(original);

        // Assert
        assertSame(original.errorCode(), copy.errorCode());
        assertEquals(original.getMessage(), copy.getMessage());
        assertEquals(original.context(), copy.context());
    }

    @Test
    void emptyMessageCaseIsFinalAndExtendsTheBagBase() {
        // Arrange
        Class<?> type = DiwanContractsMessageEmptyException.class;

        // Act
        Constructor<?>[] constructors = type.getConstructors();

        // Assert
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertEquals(1, constructors.length);
        assertSame(DiwanContractsMessageBagException.class, type.getSuperclass());
    }

    private static DiwanContractsMessageEmptyException roundTrip(
            DiwanContractsMessageEmptyException original)
            throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (DiwanContractsMessageEmptyException) in.readObject();
        }
    }
}

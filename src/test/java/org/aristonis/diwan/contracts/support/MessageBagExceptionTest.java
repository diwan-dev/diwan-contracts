// --- about start ---
// desc: Tests MessageBagException: code, kind, context, message, shape and serialization.
// --- about end ---
package org.aristonis.diwan.contracts.support;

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
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class MessageBagExceptionTest {

    private static final String KEY = "email";
    private static final String SECRET = "secret-value-42";

    @Test
    void emptyMessageHasTheUsageCodeAndKind() {
        // Arrange
        MessageBagException error = MessageBagException.emptyMessage(KEY);

        // Act
        DiwanContractsErrorCode code = (DiwanContractsErrorCode) error.errorCode();

        // Assert
        assertSame(DiwanContractsErrorCode.MESSAGE_EMPTY, code);
        assertSame(ErrorKind.USAGE, code.kind());
    }

    @Test
    void emptyMessageContextHoldsExactlyTheKey() {
        // Arrange
        MessageBagException error = MessageBagException.emptyMessage(KEY);

        // Act
        Object context = error.context();

        // Assert
        assertEquals(Collections.singletonMap("key", KEY), context);
    }

    @Test
    void emptyMessageTextIsFixedAndNeverCarriesTheKey() {
        // Arrange
        MessageBagException error = MessageBagException.emptyMessage(SECRET);

        // Act
        String text = error.getMessage();

        // Assert
        assertEquals(
                "diwan.contracts.MESSAGE_EMPTY: A message bag cannot hold an empty message", text);
        assertFalse(text.contains(SECRET));
    }

    @Test
    void emptyMessageWithNullKeyFailsWithNullPointerException() {
        // Arrange
        String key = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> MessageBagException.emptyMessage(key));
    }

    @Test
    void serializationRoundTripKeepsCodeMessageAndContext() throws Exception {
        // Arrange
        MessageBagException original = MessageBagException.emptyMessage(KEY);

        // Act
        MessageBagException copy = roundTrip(original);

        // Assert
        assertSame(original.errorCode(), copy.errorCode());
        assertEquals(original.getMessage(), copy.getMessage());
        assertEquals(original.context(), copy.context());
    }

    @Test
    void classIsFinalWithOnlyAPrivateConstructor() {
        // Arrange
        Class<?> type = MessageBagException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, type.getConstructors().length);
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }

    private static MessageBagException roundTrip(MessageBagException original)
            throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (MessageBagException) in.readObject();
        }
    }
}

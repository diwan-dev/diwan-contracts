// --- about start ---
// desc: Tests that serialization of ValidationException keeps code, message and counts, empties
//   the transient errors and rejects a broken context on read.
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class ValidationExceptionSerializationTest {

    private static final String SECRET = "secret-value-42";

    private static final class ContextSwappingInputStream extends ObjectInputStream {

        ContextSwappingInputStream(InputStream in) throws IOException {
            super(in);
            enableResolveObject(true);
        }

        @Override
        protected Object resolveObject(Object obj) throws IOException {
            if (obj instanceof LinkedHashMap<?, ?> map && map.containsKey("errorCount")) {
                LinkedHashMap<String, Object> tampered = new LinkedHashMap<>();
                tampered.put("fieldCount", Integer.valueOf(1));
                return tampered;
            }
            return super.resolveObject(obj);
        }
    }

    private static ValidationException failedException() {
        List<ValidationError> list = new ArrayList<>();
        list.add(new ReferenceError("email", SECRET, "required", new SampleRules.Required()));
        list.add(new ReferenceError("email", SECRET, "too long", new SampleRules.MaxLength()));
        list.add(new ReferenceError("name", null, "required", new SampleRules.Required()));
        return ValidationException.failed(ReferenceErrors.of(list));
    }

    private static byte[] serialize(Object value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        return bytes.toByteArray();
    }

    private static ValidationException roundTrip(ValidationException original) throws Exception {
        byte[] bytes = serialize(original);
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (ValidationException) in.readObject();
        }
    }

    @Test
    void roundTripKeepsCodeAndMessage() throws Exception {
        // Arrange
        ValidationException original = failedException();

        // Act
        ValidationException copy = roundTrip(original);

        // Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_FAILED, copy.errorCode());
        assertEquals(original.getMessage(), copy.getMessage());
    }

    @Test
    void roundTripKeepsContextCounts() throws Exception {
        // Arrange
        ValidationException original = failedException();

        // Act
        ValidationException copy = roundTrip(original);

        // Assert
        assertEquals(original.context(), copy.context());
        assertEquals(Integer.valueOf(2), copy.context().get("fieldCount"));
        assertEquals(Integer.valueOf(3), copy.context().get("errorCount"));
    }

    @Test
    void errorsAfterRoundTripAreEmptyAndNotNull() throws Exception {
        // Arrange
        ValidationException original = failedException();

        // Act
        ValidationException copy = roundTrip(original);

        // Assert
        assertNotNull(copy.errors());
        assertTrue(copy.errors().isEmpty());
        assertEquals(0, copy.errors().count());
    }

    @Test
    void errorsOfTheOriginalSurviveSerializingIt() throws Exception {
        // Arrange
        ValidationException original = failedException();

        // Act
        roundTrip(original);

        // Assert
        assertEquals(3, original.errors().count());
    }

    @Test
    void streamWithContextOfWrongKeySetIsRejected() throws Exception {
        // Arrange
        byte[] bytes = serialize(failedException());

        // Act
        ContextSwappingInputStream in = new ContextSwappingInputStream(new ByteArrayInputStream(bytes));

        // Assert
        try (in) {
            assertThrows(InvalidObjectException.class, in::readObject);
        }
    }
}

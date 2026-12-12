// --- about start ---
// desc: Tests that serialization keeps the code and context and rejects a broken
//   context on read.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DiwanExceptionSerializationTest {

    private static final class ContextSwappingInputStream extends ObjectInputStream {

        ContextSwappingInputStream(InputStream in) throws IOException {
            super(in);
            enableResolveObject(true);
        }

        @Override
        protected Object resolveObject(Object obj) throws IOException {
            if (obj instanceof LinkedHashMap<?, ?> map && map.containsKey("column")) {
                LinkedHashMap<String, Object> tampered = new LinkedHashMap<>();
                tampered.put("table", "users");
                return tampered;
            }
            return super.resolveObject(obj);
        }
    }

    private static TestPackageException validException() {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("table", "users");
        context.put("column", "email");
        return new TestPackageException(TestErrorCode.WITH_KEYS, "msg", context);
    }

    private static byte[] serialize(Object value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        return bytes.toByteArray();
    }

    @Test
    void roundTripKeepsCodeMessageAndContext() throws Exception {
        // Arrange
        TestPackageException original = validException();
        byte[] bytes = serialize(original);

        // Act
        Object restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            restored = in.readObject();
        }

        // Assert
        TestPackageException copy = (TestPackageException) restored;
        assertSame(TestErrorCode.WITH_KEYS, copy.errorCode());
        assertEquals(original.getMessage(), copy.getMessage());
        assertEquals(original.context(), copy.context());
        Map<String, Object> view = copy.context();
        assertThrows(UnsupportedOperationException.class, () -> view.put("table", "x"));
    }

    @Test
    void streamWithContextMissingADeclaredKeyIsRejected() throws Exception {
        // Arrange
        byte[] bytes = serialize(validException());

        // Act
        ContextSwappingInputStream in = new ContextSwappingInputStream(new ByteArrayInputStream(bytes));

        // Assert
        try (in) {
            assertThrows(InvalidObjectException.class, in::readObject);
        }
    }
}

// --- about start ---
// desc: Proves a user adapter that wraps a writer passes the encoder kit and is accepted where
// a JsonEncoder is taken, and that two encoders with different options write different text
// that reads back as the same value.
// outline: EncoderAdapterTest, LibraryException, LibraryFailure, LibraryEngine, LibraryAdapter,
// AdapterException, Explosive, EncoderRecorder
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonInvalidTextException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonKeyNotStringException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;
import org.junit.jupiter.api.Test;

/**
 * Covers the extension point of {@link JsonEncoder}: an adapter written by a user, and the same
 * meaning from encoders that differ in their characters.
 */
class EncoderAdapterTest {

    private static final String LIBRARY_MARKER = "library-secret-42";
    private static final String TYPE_KEY = "type";
    private static final String DEPTH_KEY = "depth";
    private static final String CAUSE_TYPE_KEY = "causeType";

    /**
     * Room for the deepest nesting of the kit. The default stack is almost full there, and how
     * much a frame takes depends on what the JVM has compiled so far.
     */
    private static final long KIT_STACK_BYTES = 8L * 1024 * 1024;

    /** The failure kinds a library reports in its own exception type. */
    private enum Problem {
        UNSUPPORTED, NOT_FINITE, KEY, DEEP, TEXT
    }

    /** The exception of the wrapped library; its message holds text that must never be copied. */
    private static final class LibraryException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final Problem problem;
        private final transient Class<?> type;
        private final int depth;

        LibraryException(Problem problem, Class<?> type, int depth) {
            super("library failed: " + LIBRARY_MARKER);
            this.problem = problem;
            this.type = type;
            this.depth = depth;
        }

        Problem problem() {
            return problem;
        }

        Class<?> type() {
            return type;
        }

        int depth() {
            return depth;
        }
    }

    /** An unexpected failure inside the library, outside every failure kind it reports. */
    private static final class LibraryFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;

        LibraryFailure() {
            super("library broke: " + LIBRARY_MARKER, new IllegalStateException(LIBRARY_MARKER));
        }
    }

    /** A value that makes the library fail in a way it has no kind for. */
    private static final class Explosive {
    }

    /** The exception an adapter raises for the shared UNKNOWN code, built from public parts. */
    private static final class AdapterException extends DiwanException {
        private static final long serialVersionUID = 1L;

        AdapterException(String causeType, Throwable cause) {
            super(DiwanCoreErrorCode.UNKNOWN, "the JSON library failed",
                    Collections.<String, Object>singletonMap(CAUSE_TYPE_KEY, causeType), cause);
        }
    }

    /** Stands in for a JSON library: it writes text and fails with its own exception type. */
    private static final class LibraryEngine extends ReferenceJsonEncoder {
        private final JsonEncoder owner;
        private final ThreadLocal<Object> lastValue = new ThreadLocal<>();
        private final ThreadLocal<Object> lastKey = new ThreadLocal<>();

        LibraryEngine(JsonEncoder owner) {
            this.owner = owner;
        }

        String write(Object value, boolean isPretty) {
            try {
                return isPretty ? encodePretty(value) : encode(value);
            } catch (DiwanContractsJsonEncodingException e) {
                throw toLibraryException(e);
            }
        }

        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            lastValue.set(value);
            if (value instanceof Explosive) {
                throw new LibraryFailure();
            }
            if (value instanceof Jsonable) {
                String text = ((Jsonable) value).toJson(owner);
                if (text == null) {
                    throw new LibraryException(Problem.UNSUPPORTED, value.getClass(), 0);
                }
                out.append(text);
                return;
            }
            super.writeValue(out, value, indent);
        }

        @Override
        protected void writeKey(StringBuilder out, Object key) {
            lastKey.set(key);
            super.writeKey(out, key);
        }

        private LibraryException toLibraryException(DiwanContractsJsonEncodingException e) {
            Object code = e.errorCode();
            if (code == DiwanContractsErrorCode.JSON_NOT_FINITE) {
                return new LibraryException(Problem.NOT_FINITE, null, 0);
            }
            if (code == DiwanContractsErrorCode.JSON_INVALID_TEXT) {
                return new LibraryException(Problem.TEXT, null, 0);
            }
            if (code == DiwanContractsErrorCode.JSON_TOO_DEEP) {
                int depth = ((Number) e.context().get(DEPTH_KEY)).intValue();
                return new LibraryException(Problem.DEEP, null, depth);
            }
            if (code == DiwanContractsErrorCode.JSON_KEY_NOT_STRING) {
                Object key = lastKey.get();
                return new LibraryException(
                        Problem.KEY, key == null ? null : key.getClass(), 0);
            }
            return new LibraryException(Problem.UNSUPPORTED, lastValue.get().getClass(), 0);
        }
    }

    /** The shape of a user adapter: it delegates to a library and maps its errors by kind. */
    private static final class LibraryAdapter implements JsonEncoder {
        private final LibraryEngine library = new LibraryEngine(this);

        @Override
        public String encode(Object value) {
            return run(value, false);
        }

        @Override
        public String encodePretty(Object value) {
            return run(value, true);
        }

        private String run(Object value, boolean isPretty) {
            try {
                return library.write(value, isPretty);
            } catch (LibraryException e) {
                throw translate(e);
            } catch (LibraryFailure e) {
                throw new AdapterException(e.getClass().getName(), e);
            }
        }

        private static DiwanContractsJsonEncodingException translate(LibraryException e) {
            switch (e.problem()) {
                case NOT_FINITE:
                    return new DiwanContractsJsonNotFiniteException();
                case KEY:
                    return e.type() == null
                            ? new DiwanContractsJsonKeyNotStringException()
                            : new DiwanContractsJsonKeyNotStringException(e.type());
                case DEEP:
                    return new DiwanContractsJsonTooDeepException(
                            JsonEncoder.DEFAULT_MAX_DEPTH, e.depth());
                case TEXT:
                    return new DiwanContractsJsonInvalidTextException();
                default:
                    return new DiwanContractsJsonUnsupportedTypeException(e.type());
            }
        }
    }

    /** A Jsonable that keeps the encoder it was given and writes a fixed text. */
    private static final class EncoderRecorder implements Jsonable {
        private JsonEncoder seen;

        @Override
        public String toJson() {
            return "0";
        }

        @Override
        public String toJson(JsonEncoder encoder) {
            seen = encoder;
            return "1";
        }
    }

    /** A Jsonable that throws one given exception, or gives null. */
    private static final class Throwing implements Jsonable {
        private final RuntimeException failure;

        Throwing(RuntimeException failure) {
            this.failure = failure;
        }

        @Override
        public String toJson() {
            if (failure != null) {
                throw failure;
            }
            return null;
        }
    }

    private static Map<String, Object> sampleMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("path", "a/b/c");
        map.put("name", "café");
        map.put("count", 42);
        map.put("price", new BigDecimal("1E+3"));
        map.put("list", Arrays.<Object>asList(1, "x", null, true));
        map.put("empty", new LinkedHashMap<String, Object>());
        return map;
    }

    private static String describe(JsonEncoder encoder, Object value) {
        return encoder.encode(value);
    }

    private static String differenceFromSample(String text) {
        return JsonValues.firstDifference(
                JsonValues.normalize(sampleMap()), JsonReader.read(text).value(), true);
    }

    @Test
    void userAdapterPassesTheKit() throws InterruptedException {
        // Arrange
        JsonEncoderContract kit = new JsonEncoderContract(LibraryAdapter::new);
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread runner = new Thread(null, () -> {
            try {
                kit.verifyAll();
            } catch (Throwable failure) {
                thrown.set(failure);
            }
        }, "encoder-kit", KIT_STACK_BYTES);

        // Act
        runner.start();
        runner.join();

        // Assert
        assertDoesNotThrow(() -> {
            if (thrown.get() != null) {
                throw thrown.get();
            }
        });
    }

    @Test
    void userAdapterIsAcceptedByCodeThatTakesAnEncoder() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();

        // Act
        String text = describe(adapter, sampleMap());

        // Assert
        assertNull(differenceFromSample(text));
    }

    @Test
    void userAdapterRaisesCodedErrorWithoutCopyingTheLibraryMessage() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();

        // Act
        DiwanContractsJsonNotFiniteException notFinite = assertThrows(
                DiwanContractsJsonNotFiniteException.class, () -> adapter.encode(Double.NaN));
        DiwanContractsJsonUnsupportedTypeException unsupported = assertThrows(
                DiwanContractsJsonUnsupportedTypeException.class,
                () -> adapter.encode(new Object()));

        // Assert
        assertEquals(DiwanContractsErrorCode.JSON_NOT_FINITE, notFinite.errorCode());
        assertEquals(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE, unsupported.errorCode());
        for (DiwanContractsJsonEncodingException error : Arrays.asList(notFinite, unsupported)) {
            assertFalse(error.getMessage().contains(LIBRARY_MARKER));
            assertNull(error.getCause());
        }
    }

    @Test
    void userAdapterErrorContextHoldsTheFactsTheLibraryKnew() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();
        Map<Object, Object> badKey = new LinkedHashMap<>();
        badKey.put(7, "v");
        Object tooDeep = new ArrayList<Object>();
        for (int i = 0; i <= JsonEncoder.DEFAULT_MAX_DEPTH; i++) {
            tooDeep = new ArrayList<Object>(Arrays.asList(tooDeep));
        }
        Object deepValue = tooDeep;

        // Act
        DiwanContractsJsonUnsupportedTypeException unsupported = assertThrows(
                DiwanContractsJsonUnsupportedTypeException.class,
                () -> adapter.encode(new Object()));
        DiwanContractsJsonKeyNotStringException key = assertThrows(
                DiwanContractsJsonKeyNotStringException.class, () -> adapter.encode(badKey));
        DiwanContractsJsonTooDeepException deep = assertThrows(
                DiwanContractsJsonTooDeepException.class, () -> adapter.encode(deepValue));

        // Assert
        assertEquals(Object.class.getName(), unsupported.context().get(TYPE_KEY));
        assertEquals(Integer.class.getName(), key.context().get(TYPE_KEY));
        assertTrue(((Integer) deep.context().get(DEPTH_KEY)) > JsonEncoder.DEFAULT_MAX_DEPTH);
    }

    @Test
    void encodersWithDifferentOptionsEachPassTheKit() {
        // Arrange
        JsonEncoderContract plain = new JsonEncoderContract(ReferenceJsonEncoder::new);
        JsonEncoderContract escaping = new JsonEncoderContract(
                () -> new ReferenceJsonEncoder(true, true, true));

        // Act and Assert
        assertDoesNotThrow(plain::verifyAll);
        assertDoesNotThrow(escaping::verifyAll);
    }

    @Test
    void encodersWithDifferentOptionsWriteDifferentCharactersForTheSameMap() {
        // Arrange
        JsonEncoder plain = new ReferenceJsonEncoder();
        JsonEncoder escaping = new ReferenceJsonEncoder(true, true, true);
        Map<String, Object> value = sampleMap();

        // Act
        String plainText = plain.encode(value);
        String escapedText = escaping.encode(value);

        // Assert
        assertNotEquals(plainText, escapedText);
    }

    @Test
    void encodersWithDifferentOptionsReadBackAsTheSameValue() {
        // Arrange
        JsonEncoder plain = new ReferenceJsonEncoder();
        JsonEncoder escaping = new ReferenceJsonEncoder(true, true, true);
        Map<String, Object> value = sampleMap();

        // Act
        String fromPlain = differenceFromSample(plain.encode(value));
        String fromEscaping = differenceFromSample(escaping.encode(value));
        String fromEscapingPretty = differenceFromSample(escaping.encodePretty(value));

        // Assert
        assertNull(fromPlain);
        assertNull(fromEscaping);
        assertNull(fromEscapingPretty);
    }

    @Test
    void unexpectedLibraryFailureBecomesTheSharedUnknownCodeAndKeepsTheLibraryExceptionAsCause() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();

        // Act
        DiwanException error = assertThrows(DiwanException.class,
                () -> adapter.encode(Arrays.<Object>asList(1, new Explosive())));

        // Assert
        assertSame(DiwanCoreErrorCode.UNKNOWN, error.errorCode());
        assertEquals(LibraryFailure.class.getName(), error.context().get(CAUSE_TYPE_KEY));
        assertSame(LibraryFailure.class, error.getCause().getClass());
        assertFalse(error.getMessage().contains(LIBRARY_MARKER));
        assertFalse(error.context().values().toString().contains(LIBRARY_MARKER));
        assertEquals(LIBRARY_MARKER, error.originalMessage().orElse(null));
    }

    @Test
    void userExceptionFromToJsonPassesThroughTheAdapterUnchanged() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();
        IllegalStateException failure = new IllegalStateException("user failure");

        // Act
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> adapter.encode(Arrays.<Object>asList(new Throwing(failure))));

        // Assert
        assertSame(failure, thrown);
    }

    @Test
    void nullFromToJsonIsUnsupportedTypeWithTheClassOfTheObject() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();

        // Act
        DiwanContractsJsonUnsupportedTypeException error = assertThrows(
                DiwanContractsJsonUnsupportedTypeException.class,
                () -> adapter.encode(Arrays.<Object>asList(new Throwing(null))));

        // Assert
        assertEquals(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE, error.errorCode());
        assertEquals(Throwing.class.getName(), error.context().get(TYPE_KEY));
    }

    @Test
    void nestedJsonableIsWrittenThroughToJsonWithTheAdapterItself() {
        // Arrange
        JsonEncoder adapter = new LibraryAdapter();
        EncoderRecorder recorder = new EncoderRecorder();

        // Act
        String text = adapter.encode(Arrays.<Object>asList(recorder));

        // Assert
        assertEquals("[1]", text);
        assertSame(adapter, recorder.seen);
    }
}

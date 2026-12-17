// --- about start ---
// desc: Tests the config case classes: class, code, kind, context, message, shape and
// serialization.
// outline: DiwanContractsConfigCaseExceptionsTest
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumAmbiguousException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumUnavailableException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedTypeException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class DiwanContractsConfigCaseExceptionsTest {

    private static final String KEY = "cache.ttl";
    private static final String OTHER_KEY = "cache.ttl.unit";

    private enum Sample {
        ONE
    }

    private static final class Case {
        private final String name;
        private final Supplier<DiwanContractsConfigException> factory;
        private final Class<? extends DiwanContractsConfigException> type;
        private final DiwanContractsErrorCode code;
        private final ErrorKind kind;
        private final Map<String, Object> context;
        private final String mentioned;

        private Case(
                String name,
                Class<? extends DiwanContractsConfigException> type,
                Supplier<DiwanContractsConfigException> factory,
                DiwanContractsErrorCode code,
                ErrorKind kind,
                Map<String, Object> context,
                String mentioned) {
            this.name = name;
            this.type = type;
            this.factory = factory;
            this.code = code;
            this.kind = kind;
            this.context = context;
            this.mentioned = mentioned;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static Map<String, Object> ctx(String... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    static Stream<Case> cases() {
        String sampleName = Sample.class.getName();
        return Stream.of(
                new Case("keyMissing",
                        DiwanContractsConfigKeyMissingException.class,
                        () -> new DiwanContractsConfigKeyMissingException(KEY),
                        DiwanContractsErrorCode.CONFIG_KEY_MISSING, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("valueInvalid",
                        DiwanContractsConfigValueInvalidException.class,
                        () -> new DiwanContractsConfigValueInvalidException(KEY, int.class),
                        DiwanContractsErrorCode.CONFIG_VALUE_INVALID, ErrorKind.CONFIG,
                        ctx("key", KEY, "type", "int"), KEY),
                new Case("notAList",
                        DiwanContractsConfigNotAListException.class,
                        () -> new DiwanContractsConfigNotAListException(KEY),
                        DiwanContractsErrorCode.CONFIG_NOT_A_LIST, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("setConflict",
                        DiwanContractsConfigSetConflictException.class,
                        () -> new DiwanContractsConfigSetConflictException(KEY),
                        DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("unsupportedType",
                        DiwanContractsConfigUnsupportedTypeException.class,
                        () -> new DiwanContractsConfigUnsupportedTypeException(List.class),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE, ErrorKind.USAGE,
                        ctx("type", "java.util.List"), "java.util.List"),
                new Case("unsupportedValue",
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> new DiwanContractsConfigUnsupportedValueException(
                                KEY, "java.util.HashMap"),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE,
                        ctx("key", KEY, "type", "java.util.HashMap"), KEY),
                new Case("unsupportedValueNullElement",
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> new DiwanContractsConfigUnsupportedValueException(KEY, "null"),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE,
                        ctx("key", KEY, "type", "null"), KEY),
                new Case("keyMalformed",
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> new DiwanContractsConfigKeyMalformedException("a..b"),
                        DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, ErrorKind.USAGE,
                        ctx("key", "a..b"), "a..b"),
                new Case("keysClash",
                        DiwanContractsConfigKeysClashException.class,
                        () -> new DiwanContractsConfigKeysClashException(KEY, OTHER_KEY),
                        DiwanContractsErrorCode.CONFIG_KEYS_CLASH, ErrorKind.USAGE,
                        ctx("key", KEY, "otherKey", OTHER_KEY), OTHER_KEY),
                new Case("enumAmbiguous",
                        DiwanContractsConfigEnumAmbiguousException.class,
                        () -> new DiwanContractsConfigEnumAmbiguousException(Sample.class),
                        DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS, ErrorKind.USAGE,
                        ctx("type", sampleName), sampleName),
                new Case("enumUnavailable",
                        DiwanContractsConfigEnumUnavailableException.class,
                        () -> new DiwanContractsConfigEnumUnavailableException(Sample.class),
                        DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE, ErrorKind.CONFIG,
                        ctx("type", sampleName), sampleName),
                new Case("keyTooDeep",
                        DiwanContractsConfigKeyTooDeepException.class,
                        () -> new DiwanContractsConfigKeyTooDeepException(32, 33),
                        DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, ErrorKind.USAGE,
                        depthContext(33, 32), "limit of 32"));
    }

    private static Map<String, Object> depthContext(int depth, int limit) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("depth", depth);
        map.put("limit", limit);
        return map;
    }

    static Stream<Supplier<DiwanContractsConfigException>> nullCalls() {
        List<Supplier<DiwanContractsConfigException>> calls = new ArrayList<>();
        calls.add(() -> new DiwanContractsConfigKeyMissingException(null));
        calls.add(() -> new DiwanContractsConfigValueInvalidException(null, int.class));
        calls.add(() -> new DiwanContractsConfigValueInvalidException(KEY, null));
        calls.add(() -> new DiwanContractsConfigNotAListException(null));
        calls.add(() -> new DiwanContractsConfigSetConflictException(null));
        calls.add(() -> new DiwanContractsConfigUnsupportedTypeException(null));
        calls.add(() -> new DiwanContractsConfigUnsupportedValueException(null, "x"));
        calls.add(() -> new DiwanContractsConfigUnsupportedValueException(KEY, null));
        calls.add(() -> new DiwanContractsConfigKeyMalformedException(null));
        calls.add(() -> new DiwanContractsConfigKeysClashException(null, OTHER_KEY));
        calls.add(() -> new DiwanContractsConfigKeysClashException(KEY, null));
        calls.add(() -> new DiwanContractsConfigEnumAmbiguousException(null));
        calls.add(() -> new DiwanContractsConfigEnumUnavailableException(null));
        return calls.stream();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void caseCarriesCodeKindAndExactContext(Case c) {
        // Arrange
        DiwanContractsConfigException error = c.factory.get();

        // Act
        Map<String, Object> context = error.context();

        // Assert
        assertSame(c.code, error.errorCode());
        assertSame(c.kind, error.errorCode().kind());
        assertEquals(c.context, context);
        assertEquals(new ArrayList<>(c.context.keySet()), new ArrayList<>(context.keySet()));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void messageStartsWithFullCodeAndNamesKeyOrType(Case c) {
        // Arrange
        DiwanContractsConfigException error = c.factory.get();

        // Act
        String message = error.getMessage();

        // Assert
        assertTrue(message.startsWith(c.code.code() + ": "), message);
        assertTrue(message.contains(c.mentioned), message);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void errorHasNoCauseAndIsCaughtAsContractsRoot(Case c) {
        // Arrange
        Supplier<DiwanContractsConfigException> factory = c.factory;

        // Act
        DiwanContractsException caught = assertThrows(DiwanContractsException.class, () -> {
            throw factory.get();
        });

        // Assert
        assertNull(caught.getCause());
        assertInstanceOf(DiwanContractsConfigException.class, caught);
        assertSame(c.type, caught.getClass());
    }

    @ParameterizedTest
    @MethodSource("cases")
    void serializationRoundTripKeepsCodeAndContext(Case c) throws Exception {
        // Arrange
        DiwanContractsConfigException original = c.factory.get();

        // Act
        DiwanContractsConfigException copy = roundTrip(original);

        // Assert
        assertSame(original.errorCode(), copy.errorCode());
        assertEquals(original.context(), copy.context());
        assertEquals(original.getMessage(), copy.getMessage());
    }

    @ParameterizedTest
    @MethodSource("nullCalls")
    void nullArgumentFailsWithNullPointerException(Supplier<DiwanContractsConfigException> call) {
        // Arrange
        Supplier<DiwanContractsConfigException> failing = call;

        // Act and Assert
        assertThrows(NullPointerException.class, failing::get);
    }

    @Test
    void messageNeverCarriesAValueWhenOnlyKeyAndTypeAreGiven() {
        // Arrange
        String secret = "secret99";

        // Act
        DiwanContractsConfigException error =
                new DiwanContractsConfigValueInvalidException("password.ttl", int.class);

        // Assert
        assertFalse(error.getMessage().contains(secret));
        assertFalse(error.context().values().toString().contains(secret));
        assertTrue(error.getMessage().contains("password.ttl"));
        assertTrue(error.getMessage().contains("int"));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void caseClassIsFinalWithAPublicConstructor(Case c) {
        // Arrange
        Class<?> type = c.type;

        // Act
        int constructors = type.getConstructors().length;

        // Assert
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertEquals(1, constructors);
        assertSame(DiwanContractsConfigException.class, type.getSuperclass());
    }

    private static DiwanContractsConfigException roundTrip(DiwanContractsConfigException original)
            throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (DiwanContractsConfigException) in.readObject();
        }
    }
}

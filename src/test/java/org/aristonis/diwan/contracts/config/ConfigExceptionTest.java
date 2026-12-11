// --- about start ---
// desc: Tests the ConfigException factories: code, kind, context, message, shape and
// serialization.
// --- about end ---
package org.aristonis.diwan.contracts.config;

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
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigExceptionTest {

    private static final String KEY = "cache.ttl";
    private static final String OTHER_KEY = "cache.ttl.unit";

    private enum Sample {
        ONE
    }

    private static final class Case {
        private final String name;
        private final Supplier<ConfigException> factory;
        private final DiwanContractsErrorCode code;
        private final ErrorKind kind;
        private final Map<String, Object> context;
        private final String mentioned;

        private Case(
                String name,
                Supplier<ConfigException> factory,
                DiwanContractsErrorCode code,
                ErrorKind kind,
                Map<String, Object> context,
                String mentioned) {
            this.name = name;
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
                new Case("keyMissing", () -> ConfigException.keyMissing(KEY),
                        DiwanContractsErrorCode.CONFIG_KEY_MISSING, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("valueInvalid", () -> ConfigException.valueInvalid(KEY, int.class),
                        DiwanContractsErrorCode.CONFIG_VALUE_INVALID, ErrorKind.CONFIG,
                        ctx("key", KEY, "type", "int"), KEY),
                new Case("notAList", () -> ConfigException.notAList(KEY),
                        DiwanContractsErrorCode.CONFIG_NOT_A_LIST, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("setConflict", () -> ConfigException.setConflict(KEY),
                        DiwanContractsErrorCode.CONFIG_SET_CONFLICT, ErrorKind.CONFIG,
                        ctx("key", KEY), KEY),
                new Case("unsupportedType", () -> ConfigException.unsupportedType(List.class),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE, ErrorKind.USAGE,
                        ctx("type", "java.util.List"), "java.util.List"),
                new Case("unsupportedValue",
                        () -> ConfigException.unsupportedValue(KEY, "java.util.HashMap"),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE,
                        ctx("key", KEY, "type", "java.util.HashMap"), KEY),
                new Case("unsupportedValueNullElement",
                        () -> ConfigException.unsupportedValue(KEY, "null"),
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, ErrorKind.USAGE,
                        ctx("key", KEY, "type", "null"), KEY),
                new Case("keyMalformed", () -> ConfigException.keyMalformed("a..b"),
                        DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, ErrorKind.USAGE,
                        ctx("key", "a..b"), "a..b"),
                new Case("keysClash", () -> ConfigException.keysClash(KEY, OTHER_KEY),
                        DiwanContractsErrorCode.CONFIG_KEYS_CLASH, ErrorKind.USAGE,
                        ctx("key", KEY, "otherKey", OTHER_KEY), OTHER_KEY),
                new Case("enumAmbiguous", () -> ConfigException.enumAmbiguous(Sample.class),
                        DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS, ErrorKind.USAGE,
                        ctx("type", sampleName), sampleName),
                new Case("enumUnavailable", () -> ConfigException.enumUnavailable(Sample.class),
                        DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE, ErrorKind.CONFIG,
                        ctx("type", sampleName), sampleName));
    }

    static Stream<Supplier<ConfigException>> nullCalls() {
        List<Supplier<ConfigException>> calls = new ArrayList<>();
        calls.add(() -> ConfigException.keyMissing(null));
        calls.add(() -> ConfigException.valueInvalid(null, int.class));
        calls.add(() -> ConfigException.valueInvalid(KEY, null));
        calls.add(() -> ConfigException.notAList(null));
        calls.add(() -> ConfigException.setConflict(null));
        calls.add(() -> ConfigException.unsupportedType(null));
        calls.add(() -> ConfigException.unsupportedValue(null, "x"));
        calls.add(() -> ConfigException.unsupportedValue(KEY, null));
        calls.add(() -> ConfigException.keyMalformed(null));
        calls.add(() -> ConfigException.keysClash(null, OTHER_KEY));
        calls.add(() -> ConfigException.keysClash(KEY, null));
        calls.add(() -> ConfigException.enumAmbiguous(null));
        calls.add(() -> ConfigException.enumUnavailable(null));
        return calls.stream();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void factoryCarriesCodeKindAndExactContext(Case c) {
        // Arrange
        ConfigException error = c.factory.get();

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
        ConfigException error = c.factory.get();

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
        Supplier<ConfigException> factory = c.factory;

        // Act
        DiwanContractsException caught = assertThrows(DiwanContractsException.class, () -> {
            throw factory.get();
        });

        // Assert
        assertNull(caught.getCause());
        assertInstanceOf(ConfigException.class, caught);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void serializationRoundTripKeepsCodeAndContext(Case c) throws Exception {
        // Arrange
        ConfigException original = c.factory.get();

        // Act
        ConfigException copy = roundTrip(original);

        // Assert
        assertSame(original.errorCode(), copy.errorCode());
        assertEquals(original.context(), copy.context());
        assertEquals(original.getMessage(), copy.getMessage());
    }

    @ParameterizedTest
    @MethodSource("nullCalls")
    void nullArgumentFailsWithNullPointerException(Supplier<ConfigException> call) {
        // Arrange
        Supplier<ConfigException> failing = call;

        // Act and Assert
        assertThrows(NullPointerException.class, failing::get);
    }

    @Test
    void messageNeverCarriesAValueWhenOnlyKeyAndTypeAreGiven() {
        // Arrange
        String secret = "secret99";

        // Act
        ConfigException error = ConfigException.valueInvalid("password.ttl", int.class);

        // Assert
        assertFalse(error.getMessage().contains(secret));
        assertFalse(error.context().values().toString().contains(secret));
        assertTrue(error.getMessage().contains("password.ttl"));
        assertTrue(error.getMessage().contains("int"));
    }

    @Test
    void classIsFinalWithOnlyANonPublicConstructor() {
        // Arrange
        Class<?> type = ConfigException.class;

        // Act
        Constructor<?>[] constructors = type.getDeclaredConstructors();

        // Assert
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, type.getConstructors().length);
        assertSame(DiwanContractsException.class, type.getSuperclass());
    }

    private static ConfigException roundTrip(ConfigException original)
            throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(original);
        }
        try (ObjectInputStream in =
                new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (ConfigException) in.readObject();
        }
    }
}

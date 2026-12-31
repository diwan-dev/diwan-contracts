// --- about start ---
// desc: Guards one public final exception per DiwanContractsErrorCode constant, under its family
//   base, built through its public constructor and carrying that code.
// outline: ExceptionPerCodeTest
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ExceptionPerCodeTest {

    private static final String ROOT = "org.aristonis.diwan.contracts.";
    private static final List<String> BASES = List.of(
            ROOT + "config.DiwanContractsConfigException",
            ROOT + "support.DiwanContractsJsonEncodingException",
            ROOT + "support.DiwanContractsMessageBagException",
            ROOT + "validation.DiwanContractsValidationException");

    @Test
    void eachCodeMapsToItsOwnExceptionClass() {
        // Arrange & Act
        long mapped = Arrays.stream(DiwanContractsErrorCode.values())
                .map(code -> exceptionClass(code).getName())
                .distinct()
                .count();

        // Assert
        assertEquals(DiwanContractsErrorCode.values().length, mapped);
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void exceptionIsPublicFinalAndExtendsItsFamilyBase(DiwanContractsErrorCode code) {
        // Arrange
        Class<?> type = exceptionClass(code);

        // Act & Assert
        assertTrue(Modifier.isPublic(type.getModifiers()), code + ": " + type + " must be public");
        assertTrue(Modifier.isFinal(type.getModifiers()), code + ": " + type + " must be final");
        assertEquals(baseName(code), type.getSuperclass().getName(), code.name());
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void instanceReturnsItsOwnCode(DiwanContractsErrorCode code) throws Exception {
        // Arrange
        Class<?> type = exceptionClass(code);
        Constructor<?> constructor = Arrays.stream(type.getConstructors())
                .max(Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow(() -> new AssertionError(code + ": no public constructor"));

        // Act
        Object instance = constructor.newInstance(sampleArguments(constructor));

        // Assert
        assertEquals(code, ((DiwanContractsException) instance).errorCode(), code.name());
    }

    @Test
    void everyFamilyBaseIsPublicAbstractWithOnlyProtectedConstructors() throws Exception {
        for (String name : BASES) {
            // Arrange
            Class<?> base = Class.forName(name);

            // Act & Assert
            assertTrue(Modifier.isPublic(base.getModifiers()), name + " must be public");
            assertTrue(Modifier.isAbstract(base.getModifiers()), name + " must be abstract");
            assertEquals(0, base.getConstructors().length, name + " has a public constructor");
            for (Constructor<?> constructor : base.getDeclaredConstructors()) {
                assertTrue(Modifier.isProtected(constructor.getModifiers()),
                        name + " constructor must be protected: " + constructor);
            }
        }
    }

    private static Class<?> exceptionClass(DiwanContractsErrorCode code) {
        String name = ROOT + group(code) + ".exception.DiwanContracts" + pascal(code)
                + "Exception";
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(code + " has no exception class; expected " + name, e);
        }
    }

    private static String group(DiwanContractsErrorCode code) {
        String name = code.name();
        if (name.startsWith("CONFIG_")) {
            return "config";
        }
        if (name.startsWith("VALIDATION_")) {
            return "validation";
        }
        if (name.startsWith("JSON_") || name.startsWith("MESSAGE_")) {
            return "support";
        }
        throw unknownPrefix(code);
    }

    private static String baseName(DiwanContractsErrorCode code) {
        String name = code.name();
        if (name.startsWith("JSON_")) {
            return BASES.get(1);
        }
        if (name.startsWith("MESSAGE_")) {
            return BASES.get(2);
        }
        if (name.startsWith("CONFIG_")) {
            return BASES.get(0);
        }
        if (name.startsWith("VALIDATION_")) {
            return BASES.get(3);
        }
        throw unknownPrefix(code);
    }

    private static AssertionError unknownPrefix(DiwanContractsErrorCode code) {
        return new AssertionError("no exception group for code " + code
                + "; add its prefix to the test");
    }

    private static String pascal(DiwanContractsErrorCode code) {
        StringBuilder out = new StringBuilder();
        for (String word : code.name().split("_")) {
            out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }

    private static Object[] sampleArguments(Constructor<?> constructor) {
        Class<?>[] types = constructor.getParameterTypes();
        Object[] arguments = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            if (types[i] == String.class) {
                arguments[i] = "k";
            } else if (types[i] == Class.class) {
                arguments[i] = String.class;
            } else if (types[i] == int.class) {
                arguments[i] = 1;
            } else {
                arguments[i] = ReferenceErrors.empty();
            }
        }
        return arguments;
    }
}

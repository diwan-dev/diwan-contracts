// --- about start ---
// desc: Tests the diwan.contracts codes: order, namespace, kind and context keys.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DiwanContractsErrorCodeTest {

    private static final List<String> EXPECTED_ORDER = List.of(
            "CONFIG_KEY_MISSING",
            "CONFIG_VALUE_INVALID",
            "CONFIG_NOT_A_LIST",
            "CONFIG_SET_CONFLICT",
            "CONFIG_UNSUPPORTED_TYPE",
            "CONFIG_UNSUPPORTED_VALUE",
            "CONFIG_KEY_MALFORMED",
            "CONFIG_KEYS_CLASH",
            "CONFIG_ENUM_AMBIGUOUS",
            "CONFIG_ENUM_UNAVAILABLE");

    private static ErrorKind expectedKind(DiwanContractsErrorCode code) {
        switch (code) {
            case CONFIG_KEY_MISSING:
            case CONFIG_VALUE_INVALID:
            case CONFIG_NOT_A_LIST:
            case CONFIG_SET_CONFLICT:
            case CONFIG_ENUM_UNAVAILABLE:
                return ErrorKind.CONFIG;
            default:
                return ErrorKind.USAGE;
        }
    }

    private static List<String> expectedKeys(DiwanContractsErrorCode code) {
        switch (code) {
            case CONFIG_VALUE_INVALID:
            case CONFIG_UNSUPPORTED_VALUE:
                return List.of("key", "type");
            case CONFIG_UNSUPPORTED_TYPE:
            case CONFIG_ENUM_AMBIGUOUS:
            case CONFIG_ENUM_UNAVAILABLE:
                return List.of("type");
            case CONFIG_KEYS_CLASH:
                return List.of("key", "otherKey");
            default:
                return List.of("key");
        }
    }

    @Test
    void valuesAreDeclaredInTheFixedOrder() {
        // Arrange
        List<String> expected = EXPECTED_ORDER;

        // Act
        List<String> actual = Arrays.stream(DiwanContractsErrorCode.values())
                .map(Enum::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(expected, actual);
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void everyCodeHasContractsNamespaceAndMatchingCode(DiwanContractsErrorCode code) {
        // Arrange & Act
        String namespace = code.namespace();

        // Assert
        assertEquals("diwan.contracts", namespace);
        assertEquals("diwan.contracts." + code.name(), code.code());
        assertEquals(code.name(), code.caseName());
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void everyCodeHasItsKind(DiwanContractsErrorCode code) {
        // Arrange & Act
        ErrorKind kind = code.kind();

        // Assert
        assertEquals(expectedKind(code), kind);
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void everyCodeDeclaresItsContextKeysInOrder(DiwanContractsErrorCode code) {
        // Arrange & Act
        List<String> keys = List.copyOf(code.contextKeys());

        // Assert
        assertEquals(expectedKeys(code), keys);
    }

    @ParameterizedTest
    @EnumSource(DiwanContractsErrorCode.class)
    void contextKeysCannotBeModified(DiwanContractsErrorCode code) {
        // Arrange
        Set<String> keys = code.contextKeys();

        // Act & Assert
        assertThrows(UnsupportedOperationException.class, () -> keys.add("extra"));
    }

    @Test
    void noTwoConstantsShareACode() {
        // Arrange
        List<String> codes = Arrays.stream(DiwanContractsErrorCode.values())
                .map(ErrorCode::code)
                .collect(Collectors.toList());

        // Act
        Set<String> distinct = new HashSet<>(codes);

        // Assert
        assertEquals(codes.size(), distinct.size());
    }
}

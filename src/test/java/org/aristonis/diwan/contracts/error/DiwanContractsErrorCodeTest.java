// --- about start ---
// desc: Tests the diwan.contracts codes: namespace, name and unmodifiable context keys.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DiwanContractsErrorCodeTest {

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
    void contextKeysCannotBeModified(DiwanContractsErrorCode code) {
        // Arrange
        Set<String> keys = code.contextKeys();

        // Act & Assert
        assertThrows(UnsupportedOperationException.class, () -> keys.add("extra"));
    }
}

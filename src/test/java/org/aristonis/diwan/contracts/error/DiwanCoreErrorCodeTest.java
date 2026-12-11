// --- about start ---
// desc: Tests the namespace, kind and context keys of the core error codes.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DiwanCoreErrorCodeTest {

    @Test
    void unknownCodeHasCoreNamespaceAndInternalKind() {
        // Arrange
        DiwanCoreErrorCode code = DiwanCoreErrorCode.UNKNOWN;

        // Act
        String value = code.code();
        ErrorKind kind = code.kind();
        String namespace = code.namespace();

        // Assert
        assertEquals("diwan.core.UNKNOWN", value);
        assertEquals(ErrorKind.INTERNAL, kind);
        assertEquals("diwan.core", namespace);
    }

    @Test
    void unknownCodeDeclaresOnlyCauseTypeContextKey() {
        // Arrange
        DiwanCoreErrorCode code = DiwanCoreErrorCode.UNKNOWN;

        // Act
        Set<String> keys = code.contextKeys();

        // Assert
        assertEquals(Collections.singleton("causeType"), keys);
    }

    @Test
    void contextKeysCannotBeModified() {
        // Arrange
        Set<String> keys = DiwanCoreErrorCode.UNKNOWN.contextKeys();

        // Act & Assert
        assertThrows(UnsupportedOperationException.class, () -> keys.add("extra"));
    }
}

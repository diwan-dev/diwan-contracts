// --- about start ---
// desc: Tests that the ErrorKind constants keep their fixed order.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ErrorKindTest {

    @Test
    void valuesAreDeclaredInFixedOrder() {
        // Arrange
        List<ErrorKind> expected = Arrays.asList(
                ErrorKind.USAGE,
                ErrorKind.CONFIG,
                ErrorKind.DATA,
                ErrorKind.TRANSIENT,
                ErrorKind.ENVIRONMENT,
                ErrorKind.INTERNAL);

        // Act
        List<ErrorKind> actual = Arrays.asList(ErrorKind.values());

        // Assert
        assertEquals(expected, actual);
    }
}

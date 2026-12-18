// --- about start ---
// desc: Proves the root test source set reaches the package-private JsonRead of the testing
// module.
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JsonReadAccessTest {

    @Test
    void jsonReadHoldsItsValueAndWhitespaceFlag() {
        // Arrange
        JsonRead read = new JsonRead("abc", true);

        // Act
        Object value = read.value();
        boolean hasWhitespace = read.hasWhitespaceOutsideStrings();

        // Assert
        assertEquals("abc", value);
        assertTrue(hasWhitespace);
    }

    @Test
    void jsonReadKeepsANullValueAndNoWhitespace() {
        // Arrange
        JsonRead read = new JsonRead(null, false);

        // Act and Assert
        assertEquals(null, read.value());
        assertFalse(read.hasWhitespaceOutsideStrings());
    }
}

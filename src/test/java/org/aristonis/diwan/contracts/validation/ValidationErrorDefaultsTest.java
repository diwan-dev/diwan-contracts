// --- about start ---
// desc: Tests what ValidationError answers when an implementation has only the four older
//   methods.
// outline: ValidationErrorDefaultsTest, OlderError
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ValidationErrorDefaultsTest {

    private final ValidationError error = new OlderError();

    @Test
    void messageKeyIsEmptyByDefault() {
        // Act
        Optional<String> key = error.messageKey();

        // Assert
        assertEquals(Optional.empty(), key);
    }

    @Test
    void parametersAreEmptyByDefault() {
        // Act
        Map<String, String> parameters = error.parameters();

        // Assert
        assertTrue(parameters.isEmpty());
    }

    @Test
    void defaultParametersCannotBeWritten() {
        // Arrange
        Map<String, String> parameters = error.parameters();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> parameters.put("max", "3"));
    }

    @Test
    void ruleKeyIsTheFieldByDefault() {
        // Act
        String ruleKey = error.ruleKey();

        // Assert
        assertEquals("tags.1", ruleKey);
    }

    private static final class OlderError implements ValidationError {

        @Override
        public String field() {
            return "tags.1";
        }

        @Override
        public Object input() {
            return null;
        }

        @Override
        public String message() {
            return "The tag is invalid.";
        }

        @Override
        public ValidationRule rule() {
            return new SampleRules.Never();
        }
    }
}

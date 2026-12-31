// --- about start ---
// desc: Tests the ValidatesWhenResolved contract through the reference form request.
// outline: ValidatesWhenResolvedTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.junit.jupiter.api.Test;

class ValidatesWhenResolvedTest {

    private static final String SECRET = "secret-value-42";

    private static ReferenceFormRequest requestFor(Object value) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", value);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        List<ValidationRule> list = new ArrayList<>();
        list.add(new SampleRules.MaxLength());
        rules.put("name", list);
        return new ReferenceFormRequest(data, rules);
    }

    @Test
    void validateResolvedReturnsWhenTheInputPasses() {
        // Arrange
        ValidatesWhenResolved request = requestFor("Ann");

        // Act and Assert
        assertDoesNotThrow(request::validateResolved);
    }

    @Test
    void validateResolvedThrowsValidationExceptionWhenTheInputFails() {
        // Arrange
        ValidatesWhenResolved request = requestFor(SECRET);

        // Act and Assert
        assertThrows(DiwanContractsValidationFailedException.class, request::validateResolved);
    }

    @Test
    void validateResolvedFailureCarriesTheValidationFailedCode() {
        // Arrange
        ValidatesWhenResolved request = requestFor(SECRET);

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class,
                        request::validateResolved);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_FAILED, error.errorCode());
    }
}

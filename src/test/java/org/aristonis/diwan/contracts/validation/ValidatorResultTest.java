// --- about start ---
// desc: Tests the result of a Validator run: passing data, failing data, validated and failed.
// outline: ValidatorResultTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.junit.jupiter.api.Test;

class ValidatorResultTest {

    private static final String LONG_TEXT = "far too long";

    private static Map<String, Object> data(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static List<ValidationRule> rules(ValidationRule... rules) {
        return new ArrayList<>(Arrays.asList(rules));
    }

    private static Validator failingValidator() {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", rules(new SampleRules.MaxLength()));
        rules.put("b", rules(new SampleRules.MaxLength()));
        return new ReferenceFactory().make(data("a", LONG_TEXT, "b", LONG_TEXT), rules);
    }

    @Test
    void validateReturnsTheValidatedMapForPassingData() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", rules(new SampleRules.MaxLength()));
        Validator validator = new ReferenceFactory().make(data("a", "ok"), rules);

        // Act
        Map<String, Object> result = validator.validate();

        // Assert
        assertEquals(data("a", "ok"), result);
    }

    @Test
    void validateThrowsValidationExceptionForFailingData() {
        // Arrange
        Validator validator = failingValidator();

        // Act and Assert
        assertThrows(DiwanContractsValidationFailedException.class, validator::validate);
    }

    @Test
    void validatedThrowsValidationExceptionForFailingData() {
        // Arrange
        Validator validator = failingValidator();

        // Act and Assert
        assertThrows(DiwanContractsValidationFailedException.class, validator::validated);
    }

    @Test
    void thrownExceptionHasCodeValidationFailed() {
        // Arrange
        Validator validator = failingValidator();

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class, validator::validate);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_FAILED, error.errorCode());
    }

    @Test
    void thrownExceptionHasKindData() {
        // Arrange
        Validator validator = failingValidator();

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class, validator::validate);

        // Assert
        assertEquals(ErrorKind.DATA, error.errorCode().kind());
    }

    @Test
    void thrownExceptionErrorsEqualTheValidatorErrors() {
        // Arrange
        Validator validator = failingValidator();

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class, validator::validate);

        // Assert
        assertEquals(parts(validator.errors()), parts(error.errors()));
    }

    @Test
    void thrownExceptionContextHoldsTheFieldCount() {
        // Arrange
        Validator validator = failingValidator();

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class, validator::validate);

        // Assert
        assertEquals(
                Integer.valueOf(validator.errors().fields().size()),
                error.context().get("fieldCount"));
    }

    @Test
    void thrownExceptionContextHoldsTheErrorCount() {
        // Arrange
        Validator validator = failingValidator();

        // Act
        DiwanContractsValidationFailedException error =
                assertThrows(DiwanContractsValidationFailedException.class, validator::validate);

        // Assert
        assertEquals(
                Integer.valueOf(validator.errors().count()), error.context().get("errorCount"));
    }

    @Test
    void validatedKeepsOnlyRuledKeysInRuleOrder() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", rules(new SampleRules.Never()));
        rules.put("c", rules(new SampleRules.Never()));
        Validator validator =
                new ReferenceFactory().make(data("a", "1", "b", "2", "c", "3"), rules);

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(Arrays.asList("a", "c"), new ArrayList<>(result.keySet()));
    }

    @Test
    void validatedResultRejectsPut() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", rules(new SampleRules.Never()));
        Map<String, Object> result =
                new ReferenceFactory().make(data("a", "1"), rules).validated();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> result.put("x", 1));
    }

    @Test
    void validatedNestedMapRejectsPut() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("address", rules(new SampleRules.Never()));
        Map<String, Object> result = new ReferenceFactory()
                .make(data("address", data("city", "Aden")), rules)
                .validated();

        // Act
        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) result.get("address");

        // Assert
        assertThrows(UnsupportedOperationException.class, () -> nested.put("x", 1));
    }

    @Test
    void validatedKeepsNestingForADottedRuleKey() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("address.city", rules(new SampleRules.Never()));
        Validator validator = new ReferenceFactory()
                .make(data("address", data("city", "Aden", "zip", "1")), rules);

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("address", data("city", "Aden")), result);
    }

    @Test
    void oneRuleInstanceUnderTwoFieldsAppearsUnderBothForField() {
        // Arrange
        SampleRules.MaxLength shared = new SampleRules.MaxLength();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", rules(shared));
        rules.put("b", rules(shared));
        Validator validator =
                new ReferenceFactory().make(data("a", LONG_TEXT, "b", LONG_TEXT), rules);

        // Act
        Map<String, List<ValidationRule>> failed = validator.failed();

        // Assert
        assertSame(shared, failed.get("a").get(0));
        assertSame(shared, failed.get("b").get(0));
    }

    @Test
    void failedMapRejectsPut() {
        // Arrange
        Map<String, List<ValidationRule>> failed = failingValidator().failed();

        // Act and Assert
        assertThrows(
                UnsupportedOperationException.class,
                () -> failed.put("x", Collections.<ValidationRule>emptyList()));
    }

    @Test
    void failedListsRejectAdd() {
        // Arrange
        Map<String, List<ValidationRule>> failed = failingValidator().failed();

        // Act and Assert
        assertThrows(
                UnsupportedOperationException.class,
                () -> failed.get("a").add(new SampleRules.Never()));
    }

    private static Validator validatorFor(Map<String, Object> input, String... keys) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        for (String key : keys) {
            rules.put(key, rules(new SampleRules.Never()));
        }
        return new ReferenceFactory().make(input, rules);
    }

    @Test
    void validatedKeepsAPresentNullUnderARuledKey() {
        // Arrange
        Validator validator = validatorFor(data("a", null), "a");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("a", null), result);
    }

    @Test
    void validatedLeavesOutAMissingRuledKey() {
        // Arrange
        Validator validator = validatorFor(data("a", "ok"), "a", "b");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("a", "ok"), result);
    }

    @Test
    void ruleKeyOverANullParentCountsAsMissing() {
        // Arrange
        Validator validator = validatorFor(data("a", null), "a.b");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(Collections.emptyMap(), result);
    }

    @Test
    void ruleKeyOverAScalarParentCountsAsMissing() {
        // Arrange
        Validator validator = validatorFor(data("a", "text"), "a.b");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(Collections.emptyMap(), result);
    }

    @Test
    void parentAndChildBothRuledKeepOnlyTheRuledChild() {
        // Arrange
        Map<String, Object> address = data("city", "Cairo", "zip", "11511");
        Validator validator = validatorFor(data("address", address), "address", "address.city");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("address", data("city", "Cairo")), result);
    }

    @Test
    void ruleOnAParentAloneKeepsTheWholeParentValue() {
        // Arrange
        Map<String, Object> address = data("city", "Cairo", "zip", "11511");
        Validator validator = validatorFor(data("address", address), "address");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("address", address), result);
    }

    @Test
    void validatedKeepsAListAsAList() {
        // Arrange
        Validator validator = validatorFor(
                data("tags", Arrays.asList("a", "b", "c")), "tags.1");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("tags", Arrays.asList("b")), result);
    }

    @Test
    void validatedListInInputOrderWhateverTheRuleOrder() {
        // Arrange
        Validator validator = validatorFor(
                data("tags", Arrays.asList("a", "b", "c")), "tags.2", "tags.0");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(data("tags", Arrays.asList("a", "c")), result);
    }

    @Test
    void validatedMapStaysAMap() {
        // Arrange
        Validator validator = validatorFor(data("address", data("city", "Aden")), "address");

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertTrue(result.get("address") instanceof Map);
        assertEquals(data("address", data("city", "Aden")), result);
    }

    /** Lists each error as field, message, input and rule, in field and record order. */
    private static List<List<Object>> parts(ValidationErrors errors) {
        List<List<Object>> result = new ArrayList<>();
        for (ValidationError error : errors.all()) {
            result.add(Arrays.asList(error.field(), error.message(), error.input(),
                    error.rule()));
        }
        return result;
    }
}

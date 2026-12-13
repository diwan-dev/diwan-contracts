// --- about start ---
// desc: Tests that the first result call of a Validator runs every rule exactly once.
// outline: ValidatorRunOnceTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ValidatorRunOnceTest {

    private static final String SECRET = "secret-value-42";
    private static final String FIELD = "name";
    private static final String MESSAGE = "bad";

    private static Map<String, Object> data() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(FIELD, SECRET);
        return data;
    }

    private static Map<String, List<ValidationRule>> rulesOf(ValidationRule rule) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(FIELD, Arrays.asList(rule));
        return rules;
    }

    private static Validator validatorOf(ValidationRule rule) {
        return new ReferenceFactory().make(data(), rulesOf(rule));
    }

    private static Validator failingValidator(SampleRules.Counting counting) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(FIELD, Arrays.asList(new SampleRules.Failing("failing", MESSAGE), counting));
        return new ReferenceFactory().make(data(), rules);
    }

    @Test
    void afterRunsOnceOverTwoFails() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(counting);
        SampleRules.Counting afterRule = new SampleRules.Counting();
        validator.after(afterRule);

        // Act
        validator.fails();
        validator.fails();
        validator.errors();

        // Assert
        assertEquals(1, afterRule.calls());
    }

    @Test
    void ruleRunsOnceOverTwoFailsAndErrors() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(counting);

        // Act
        validator.fails();
        validator.fails();
        validator.errors();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void errorsBeforeFailsHoldsTheError() {
        // Arrange
        Validator validator = validatorOf(new SampleRules.Failing("failing", MESSAGE));

        // Act
        ValidationErrors errors = validator.errors();

        // Assert
        assertTrue(errors.has(FIELD));
    }

    @Test
    void failsAfterErrorsIsTrue() {
        // Arrange
        Validator validator = validatorOf(new SampleRules.Failing("failing", MESSAGE));
        validator.errors();

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void ruleRunsOnceWhenErrorsComesBeforeFails() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = failingValidator(counting);

        // Act
        validator.errors();
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void getMessageBagAsFirstCallRunsTheValidation() {
        // Arrange
        Validator validator = validatorOf(new SampleRules.Failing("failing", MESSAGE));

        // Act
        boolean hasMessage = validator.getMessageBag().has(FIELD);

        // Assert
        assertTrue(hasMessage);
    }

    @Test
    void getMessageBagAsFirstCallRunsRulesOnce() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(counting);

        // Act
        validator.getMessageBag();
        validator.getMessageBag();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void validatedAsFirstCallRunsTheValidation() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(counting);

        // Act
        validator.validated();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void failedAsFirstCallRunsTheValidation() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(counting);

        // Act
        validator.failed();

        // Assert
        assertEquals(1, counting.calls());
    }
}

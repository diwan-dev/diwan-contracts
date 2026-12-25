// --- about start ---
// desc: Tests where a rule failure is reported: none, the rule's field, another field, bad text.
// outline: RuleReportingTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.junit.jupiter.api.Test;

class RuleReportingTest {

    private static final String SECRET = "secret-value-42";

    private static Validator validatorFor(String field, ValidationRule rule) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(field, SECRET);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(field, Collections.singletonList(rule));
        return new ReferenceFactory().make(data, rules);
    }

    private static ValidationRule failingWith(String message) {
        return new ValidationRule() {
            @Override
            public void validate(String attribute, Object value, Failures fail) {
                fail.fail(message);
            }

            @Override
            public String ruleName() {
                return "inline";
            }
        };
    }

    @Test
    void ruleThatNeverFailsLeavesFailsFalse() {
        // Arrange
        Validator validator = validatorFor("name", new SampleRules.Never());

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void ruleThatNeverFailsAddsNoErrorForItsField() {
        // Arrange
        Validator validator = validatorFor("name", new SampleRules.Never());

        // Act
        boolean hasName = validator.errors().has("name");

        // Assert
        assertFalse(hasName);
    }

    @Test
    void ruleThatNeverFailsLeavesTheErrorsEmpty() {
        // Arrange
        Validator validator = validatorFor("name", new SampleRules.Never());

        // Act
        boolean isEmpty = validator.errors().isEmpty();

        // Assert
        assertTrue(isEmpty);
    }

    @Test
    void failWithMessageReportsItUnderTheRuleField() {
        // Arrange
        Validator validator = validatorFor("name", new SampleRules.Failing("x", "bad"));

        // Act
        String message = validator.errors().field("name").first().get().message();

        // Assert
        assertEquals("bad", message);
    }

    @Test
    void failWithAnotherAttributeReportsItUnderThatField() {
        // Arrange
        Validator validator = validatorFor("a", new SampleRules.CrossField());

        // Act
        boolean hasB = validator.errors().has("b");

        // Assert
        assertTrue(hasB);
    }

    @Test
    void failWithAnotherAttributeLeavesTheRuleFieldWithoutError() {
        // Arrange
        Validator validator = validatorFor("a", new SampleRules.CrossField());

        // Act
        boolean hasA = validator.errors().has("a");

        // Assert
        assertFalse(hasA);
    }

    @Test
    void nullMessageIsANullPointerException() {
        // Arrange
        Validator validator = validatorFor("name", failingWith(null));

        // Act and Assert
        assertThrows(NullPointerException.class, validator::fails);
    }

    private static ValidationRule keyedWith(String messageKey, Map<String, String> parameters) {
        return new ValidationRule() {
            @Override
            public void validate(String attribute, Object value, Failures fail) {
                fail.fail("bad", messageKey, parameters);
            }

            @Override
            public String ruleName() {
                return "inline";
            }
        };
    }

    @Test
    void keyedFailGivesTheErrorItsKeyAndParameters() {
        // Arrange
        Validator validator = validatorFor(
                "name", keyedWith("inline.bad", Collections.singletonMap("max", "3")));

        // Act
        ValidationError error = validator.errors().field("name").first().get();

        // Assert
        assertEquals("inline.bad", error.messageKey().get());
        assertEquals(Collections.singletonMap("max", "3"), error.parameters());
    }

    @Test
    void emptyMessageKeyIsRefused() {
        // Arrange
        Validator validator = validatorFor("name", keyedWith("", Collections.emptyMap()));

        // Act and Assert
        assertThrows(IllegalArgumentException.class, validator::fails);
    }

    @Test
    void nullParameterValueIsRefused() {
        // Arrange
        Validator validator = validatorFor(
                "name", keyedWith("inline.bad", Collections.singletonMap("max", null)));

        // Act and Assert
        assertThrows(NullPointerException.class, validator::fails);
    }

    @Test
    void emptyMessageThrowsMessageEmptyException() {
        // Arrange
        Validator validator = validatorFor("name", failingWith(""));

        // Act and Assert
        assertThrows(DiwanContractsMessageEmptyException.class, validator::fails);
    }

    @Test
    void emptyMessageCarriesTheMessageEmptyCode() {
        // Arrange
        Validator validator = validatorFor("name", failingWith(""));

        // Act
        DiwanContractsMessageEmptyException error =
                assertThrows(DiwanContractsMessageEmptyException.class, validator::fails);

        // Assert
        assertSame(DiwanContractsErrorCode.MESSAGE_EMPTY, error.errorCode());
    }

    private static Validator validatorWithAfter(ValidationRule fieldRule, ValidationRule after) {
        Validator validator = validatorFor("a", fieldRule);
        validator.after(after);
        return validator;
    }

    @Test
    void afterRuleIsCalledWithEmptyAttributeAndTheInputMap() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorWithAfter(new SampleRules.Never(), counting);

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.singletonList(""), counting.attributes());
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("a", SECRET);
        assertEquals(expected, counting.values().get(0));
    }

    @Test
    void afterRuleRunsAfterTheFieldRules() {
        // Arrange
        SampleRules.Counting field = new SampleRules.Counting();
        SampleRules.Counting after = new SampleRules.Counting();
        Validator validator = validatorWithAfter(field, after);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, field.calls());
        assertEquals(1, after.calls());
    }

    @Test
    void afterRuleReportsUnderTheAttributeItNames() {
        // Arrange
        Validator validator = validatorWithAfter(
                new SampleRules.Never(), new SampleRules.CrossField());

        // Act
        boolean hasB = validator.errors().has("b");

        // Assert
        assertTrue(hasB);
    }

    @Test
    void afterRuleErrorCarriesItsRuleName() {
        // Arrange
        Validator validator = validatorWithAfter(
                new SampleRules.Never(), new SampleRules.CrossField());

        // Act
        String name = validator.errors().field("b").first().get().rule().ruleName();

        // Assert
        assertEquals("cross", name);
    }

    @Test
    void afterRuleFailWithoutAttributeRecordsUnderEmptyKey() {
        // Arrange
        Validator validator = validatorWithAfter(new SampleRules.Never(), failingWith("bad"));

        // Act
        boolean hasEmptyKey = validator.errors().has("");

        // Assert
        assertTrue(hasEmptyKey);
    }

    @Test
    void afterRuleCanCompareTwoFieldsOfTheInput() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("a", "one");
        data.put("b", "two");
        Validator validator = new ReferenceFactory().make(
                data, Collections.<String, List<ValidationRule>>emptyMap());
        validator.after(new SampleRules.AfterMatch());

        // Act
        String message = validator.errors().field("b").first().get().message();

        // Assert
        assertEquals("The b field must match the a field.", message);
    }
}

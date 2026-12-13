// --- about start ---
// desc: Tests what a rule receives: a missing field, a present null, and a wrong-typed value.
// outline: RuleInputTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleInputTest {

    private static Validator validatorFor(Map<String, Object> data, ValidationRule... rules) {
        Map<String, List<ValidationRule>> ruleMap = new LinkedHashMap<>();
        ruleMap.put("x", Arrays.asList(rules));
        return new ReferenceFactory().make(data, ruleMap);
    }

    @Test
    void missingFieldNeverReachesANonImplicitRule() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(), new SampleRules.Required(), counting);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, counting.calls());
    }

    @Test
    void missingFieldReachesAnImplicitRuleThatReportsItsFailure() {
        // Arrange
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(),
                new SampleRules.Required(),
                new SampleRules.Counting());

        // Act
        boolean hasX = validator.errors().has("x");

        // Assert
        assertTrue(hasX);
    }

    @Test
    void presentNullReachesTheRuleOnce() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void presentNullIsPassedAsNull() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertNull(counting.values().get(0));
    }

    @Test
    void presentNullIsPassedWithItsAttributeName() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertEquals("x", counting.attributes().get(0));
    }

    @Test
    void wrongTypeIsAFailure() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", Integer.valueOf(7));
        Validator validator = validatorFor(data, new SampleRules.MaxLength());

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void wrongTypeDoesNotThrow() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", Integer.valueOf(7));
        Validator validator = validatorFor(data, new SampleRules.MaxLength());

        // Act and Assert
        assertDoesNotThrow(validator::fails);
    }
}

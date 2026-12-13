// --- about start ---
// desc: Tests a throwing rule ending the run, and a result call during the run being refused.
// outline: ValidatorThrowingRuleTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class ValidatorThrowingRuleTest {

    private static Map<String, Object> data() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("a", "x");
        return data;
    }

    private static Validator validatorWith(ValidationRule rule) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.singletonList(rule));
        return new ReferenceFactory().make(data(), rules);
    }

    private static Validator validatorWithAfter(ValidationRule after) {
        Validator validator = new ReferenceFactory()
                .make(data(), Collections.<String, List<ValidationRule>>emptyMap());
        validator.after(after);
        return validator;
    }

    @Test
    void ruleThatThrowsMakesTheFirstResultCallThrowIt() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorWith(new SampleRules.Throwing(boom));

        // Act
        IllegalStateException thrown = assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void laterResultCallsRethrowTheSameRuleException() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorWith(new SampleRules.Throwing(boom));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        IllegalStateException fromErrors =
                assertThrows(IllegalStateException.class, validator::errors);
        IllegalStateException fromValidated =
                assertThrows(IllegalStateException.class, validator::validated);
        IllegalStateException fromBag =
                assertThrows(IllegalStateException.class, validator::getMessageBag);

        // Assert
        assertSame(boom, fromErrors);
        assertSame(boom, fromValidated);
        assertSame(boom, fromBag);
    }

    @Test
    void ruleThatThrewIsNotRunAgainByLaterResultCalls() {
        // Arrange
        SampleRules.Throwing throwing = new SampleRules.Throwing(new IllegalStateException("boom"));
        Validator validator = validatorWith(throwing);
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        assertThrows(IllegalStateException.class, validator::failed);
        assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertEquals(1, throwing.calls());
    }

    @Test
    void afterRuleThatThrowsMakesTheFirstResultCallThrowIt() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorWithAfter(new SampleRules.Throwing(boom));

        // Act
        IllegalStateException thrown = assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void laterResultCallsRethrowTheSameAfterRuleException() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorWithAfter(new SampleRules.Throwing(boom));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        IllegalStateException thrown = assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void afterRuleThatThrewIsNotRunAgainByLaterResultCalls() {
        // Arrange
        SampleRules.Throwing throwing = new SampleRules.Throwing(new IllegalStateException("boom"));
        Validator validator = validatorWithAfter(throwing);
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertEquals(1, throwing.calls());
    }

    @Test
    void resultCallInsideARuleIsRefusedWithRunInProgress() {
        // Arrange
        SampleRules.ReentrantProbe probe = new SampleRules.ReentrantProbe();
        Validator validator = validatorWith(probe);

        // Act
        validator.fails();

        // Assert
        assertNotNull(probe.caught());
        assertEquals(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                ((ValidationException) probe.caught()).errorCode());
    }

    @Test
    void resultCallInsideAnAfterRuleIsRefusedWithRunInProgress() {
        // Arrange
        SampleRules.ReentrantProbe probe = new SampleRules.ReentrantProbe();
        Validator validator = validatorWithAfter(probe);

        // Act
        validator.fails();

        // Assert
        assertNotNull(probe.caught());
        assertEquals(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                ((ValidationException) probe.caught()).errorCode());
    }

    @Test
    void validatorIsUsableAfterARefusedResultCallInsideARule() {
        // Arrange
        SampleRules.ReentrantProbe probe = new SampleRules.ReentrantProbe();
        Validator validator = validatorWith(probe);
        validator.fails();

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }
}

// --- about start ---
// desc: Tests stopOnFirstFailure: what still runs after a failure, the default without it and
// its refusal once the run has started.
// outline: RunStopTest, LateStop
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.junit.jupiter.api.Test;

class RunStopTest {

    private final Factory factory = new ReferenceFactory();

    /** Asks the validator to stop on first failure from inside the run. */
    private static final class LateStop implements ValidationRule {

        private Validator validator;
        private DiwanContractsValidationAlreadyRunException caught;

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            caught = assertThrows(DiwanContractsValidationAlreadyRunException.class,
                    validator::stopOnFirstFailure);
        }

        @Override
        public String ruleName() {
            return "late_stop";
        }
    }

    private static Map<String, Object> data() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("a", "x");
        data.put("b", "y");
        return data;
    }

    private static Map<String, List<ValidationRule>> rules(
            List<ValidationRule> forA, List<ValidationRule> forB) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", forA);
        rules.put("b", forB);
        return rules;
    }

    private static ValidationRule failing() {
        return new SampleRules.Failing("wrong", "The field is wrong.");
    }

    private static List<String> fields(Validator validator) {
        List<String> fields = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            fields.add(error.field());
        }
        return fields;
    }

    @Test
    void failingListFinishesItsPathAndNoLaterListRuns() {
        // Arrange
        SampleRules.Counting sameList = new SampleRules.Counting();
        SampleRules.Counting nextList = new SampleRules.Counting();
        Validator validator = factory.make(data(),
                rules(Arrays.asList(failing(), sameList), Arrays.asList(nextList)));

        // Act
        validator.stopOnFirstFailure().fails();

        // Assert
        assertEquals(1, sameList.calls());
        assertEquals(0, nextList.calls());
    }

    @Test
    void noLaterPathOfAWildcardListRuns() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("items", Arrays.asList("abc", "2"));
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("items.*", Collections.singletonList(type));
        Validator validator = factory.make(input, rules).stopOnFirstFailure();

        // Act
        List<String> fields = fields(validator);

        // Assert
        assertEquals(1, type.calls());
        assertEquals(Collections.singletonList("items.0"), fields);
    }

    @Test
    void failureUnderAnotherAttributeStopsTheRun() {
        // Arrange
        SampleRules.Counting nextList = new SampleRules.Counting();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.singletonList(new SampleRules.CrossField()));
        rules.put("b", Collections.singletonList(nextList));
        Validator validator = factory.make(data(), rules).stopOnFirstFailure();

        // Act
        List<String> fields = fields(validator);

        // Assert
        assertEquals(0, nextList.calls());
        assertEquals(Collections.singletonList("b"), fields);
    }

    @Test
    void passingRunRunsEveryListAndAfterRule() {
        // Arrange
        SampleRules.Counting first = new SampleRules.Counting();
        SampleRules.Counting second = new SampleRules.Counting();
        SampleRules.Counting after = new SampleRules.Counting();
        Validator validator = factory.make(data(),
                rules(Arrays.asList(first), Arrays.asList(second)));
        validator.stopOnFirstFailure().after(after);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, first.calls());
        assertEquals(1, second.calls());
        assertEquals(1, after.calls());
    }

    @Test
    void fieldFailureSkipsEveryAfterRule() {
        // Arrange
        SampleRules.Counting after = new SampleRules.Counting();
        Validator validator = factory.make(data(),
                rules(Arrays.asList(failing()), Arrays.asList()));
        validator.stopOnFirstFailure().after(after);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, after.calls());
    }

    @Test
    void failedAfterRuleSkipsTheNextOne() {
        // Arrange
        SampleRules.Counting secondAfter = new SampleRules.Counting();
        Validator validator = factory.make(data(), rules(Arrays.asList(), Arrays.asList()));
        validator.stopOnFirstFailure().after(failing()).after(secondAfter);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, secondAfter.calls());
    }

    @Test
    void withoutTheOptionEveryListAndAfterRuleRuns() {
        // Arrange
        SampleRules.Counting nextList = new SampleRules.Counting();
        SampleRules.Counting secondAfter = new SampleRules.Counting();
        Validator validator = factory.make(data(), rules(
                Arrays.asList(failing()), Arrays.asList(new SampleRules.Bail(), nextList)));
        validator.after(failing()).after(secondAfter);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, nextList.calls());
        assertEquals(1, secondAfter.calls());
    }

    @Test
    void optionIsRefusedWhileTheRunIsInProgress() {
        // Arrange
        LateStop late = new LateStop();
        Validator validator = factory.make(data(),
                rules(Arrays.asList(late), Arrays.asList()));
        late.validator = validator;

        // Act
        validator.fails();

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, late.caught.errorCode());
    }

    @Test
    void optionIsRefusedAfterTheRun() {
        // Arrange
        Validator validator = factory.make(data(), rules(Arrays.asList(), Arrays.asList()));
        validator.fails();

        // Act
        DiwanContractsValidationAlreadyRunException thrown = assertThrows(
                DiwanContractsValidationAlreadyRunException.class,
                validator::stopOnFirstFailure);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, thrown.errorCode());
    }

    @Test
    void optionIsRefusedAfterARunThatThrew() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = factory.make(data(),
                rules(Arrays.asList(new SampleRules.Throwing(boom)), Arrays.asList()));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        DiwanContractsValidationAlreadyRunException thrown = assertThrows(
                DiwanContractsValidationAlreadyRunException.class,
                validator::stopOnFirstFailure);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, thrown.errorCode());
    }

    @Test
    void optionReturnsTheSameValidator() {
        // Arrange
        Validator validator = factory.make(data(), rules(Arrays.asList(), Arrays.asList()));

        // Act
        Validator returned = validator.stopOnFirstFailure();

        // Assert
        assertSame(validator, returned);
    }
}

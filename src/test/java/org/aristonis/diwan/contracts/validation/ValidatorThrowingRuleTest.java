// --- about start ---
// desc: Tests a throwing rule ending the run, a thrown error or exception rethrown on every
// result call, a virtual machine error passing through, and a result call during the run
// being refused.
// outline: ValidatorThrowingRuleTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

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
        SampleRules.Throwing throwing =
                new SampleRules.Throwing(new IllegalStateException("boom"));
        Validator validator = validatorWith(throwing);
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        assertThrows(IllegalStateException.class, validator::failed);
        assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertEquals(1, throwing.calls());
    }

    /** Implicit rule that throws the given exception for a missing field and counts its calls. */
    private static final class ThrowingOnMissing implements ValidationRule {

        private final RuntimeException fault;
        private int calls;

        ThrowingOnMissing(RuntimeException fault) {
            this.fault = fault;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            // The field is missing, so the validator never calls this.
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            calls++;
            throw fault;
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return "throwing_on_missing";
        }
    }

    @Test
    void throwFromValidateMissingEndsTheRunAndIsRethrownSame() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        ThrowingOnMissing throwing = new ThrowingOnMissing(boom);
        Validator validator = new ReferenceFactory().make(data(),
                Collections.singletonMap("missing", Collections.singletonList(throwing)));

        // Act
        IllegalStateException first =
                assertThrows(IllegalStateException.class, validator::fails);
        IllegalStateException later =
                assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, first);
        assertSame(boom, later);
        assertEquals(1, throwing.calls);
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
        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void afterRuleThatThrewIsNotRunAgainByLaterResultCalls() {
        // Arrange
        SampleRules.Throwing throwing =
                new SampleRules.Throwing(new IllegalStateException("boom"));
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
        probe.attach(validator);

        // Act
        validator.fails();

        // Assert
        assertNotNull(probe.caught());
        assertEquals(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                ((DiwanContractsValidationRunInProgressException) probe.caught()).errorCode());
    }

    @Test
    void resultCallInsideAnAfterRuleIsRefusedWithRunInProgress() {
        // Arrange
        SampleRules.ReentrantProbe probe = new SampleRules.ReentrantProbe();
        Validator validator = validatorWithAfter(probe);
        probe.attach(validator);

        // Act
        validator.fails();

        // Assert
        assertNotNull(probe.caught());
        assertEquals(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                ((DiwanContractsValidationRunInProgressException) probe.caught()).errorCode());
    }

    @Test
    void validatorIsUsableAfterARefusedResultCallInsideARule() {
        // Arrange
        SampleRules.ReentrantProbe probe = new SampleRules.ReentrantProbe();
        Validator validator = validatorWith(probe);
        probe.attach(validator);
        validator.fails();

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void errorFromAFieldRuleIsRethrownSameOnEveryCall() {
        // Arrange
        LinkageError fault = new LinkageError("fault");
        Validator validator = validatorWith(new SampleRules.Throwing(fault));
        List<LinkageError> thrown = new ArrayList<>();

        // Act
        for (Executable call : resultCalls(validator)) {
            thrown.add(assertThrows(LinkageError.class, call));
        }

        // Assert
        for (LinkageError error : thrown) {
            assertSame(fault, error);
        }
    }

    @Test
    void errorFromAnAfterRuleIsRethrownSame() {
        // Arrange
        LinkageError fault = new LinkageError("fault");
        Validator validator = validatorWithAfter(new SampleRules.Throwing(fault));
        List<LinkageError> thrown = new ArrayList<>();

        // Act
        for (Executable call : resultCalls(validator)) {
            thrown.add(assertThrows(LinkageError.class, call));
        }

        // Assert
        for (LinkageError error : thrown) {
            assertSame(fault, error);
        }
    }

    @Test
    void ruleThatThrewAnErrorIsNotRunAgain() {
        // Arrange
        SampleRules.Throwing fieldRule = new SampleRules.Throwing(new LinkageError("fault"));
        SampleRules.Throwing afterRule = new SampleRules.Throwing(new LinkageError("fault"));
        Validator fieldValidator = validatorWith(fieldRule);
        Validator afterValidator = validatorWithAfter(afterRule);

        // Act
        for (Executable call : resultCalls(fieldValidator)) {
            assertThrows(LinkageError.class, call);
        }
        for (Executable call : resultCalls(afterValidator)) {
            assertThrows(LinkageError.class, call);
        }

        // Assert
        assertEquals(1, fieldRule.calls());
        assertEquals(1, afterRule.calls());
    }

    @Test
    void virtualMachineErrorFromARulePassesThroughTheFirstResultCall() {
        // Arrange
        StackOverflowError overflow = new StackOverflowError("constructed");
        Validator validator = validatorWith(new SampleRules.Throwing(overflow));

        // Act
        StackOverflowError thrown = assertThrows(StackOverflowError.class, validator::fails);

        // Assert
        assertSame(overflow, thrown);
    }

    @Test
    void virtualMachineErrorFromAnAfterRulePassesThroughTheFirstResultCall() {
        // Arrange
        StackOverflowError overflow = new StackOverflowError("constructed");
        Validator validator = validatorWithAfter(new SampleRules.Throwing(overflow));

        // Act
        StackOverflowError thrown = assertThrows(StackOverflowError.class, validator::errors);

        // Assert
        assertSame(overflow, thrown);
    }

    @Test
    void afterAVirtualMachineErrorEveryResultCallIsRefused() {
        // Arrange
        Validator fieldValidator = validatorWith(
                new SampleRules.Throwing(new StackOverflowError("constructed")));
        Validator afterValidator = validatorWithAfter(
                new SampleRules.Throwing(new OutOfMemoryError("constructed")));

        // Act
        assertThrows(StackOverflowError.class, fieldValidator::fails);
        assertThrows(OutOfMemoryError.class, afterValidator::fails);

        // Assert
        for (Executable call : resultCalls(fieldValidator)) {
            assertThrows(DiwanContractsValidationRunInProgressException.class, call);
        }
        for (Executable call : resultCalls(afterValidator)) {
            assertThrows(DiwanContractsValidationRunInProgressException.class, call);
        }
    }

    private static List<Executable> resultCalls(Validator validator) {
        List<Executable> calls = new ArrayList<>();
        calls.add(validator::validate);
        calls.add(validator::fails);
        calls.add(validator::failed);
        calls.add(validator::errors);
        calls.add(validator::validated);
        calls.add(validator::getMessageBag);
        return calls;
    }
}

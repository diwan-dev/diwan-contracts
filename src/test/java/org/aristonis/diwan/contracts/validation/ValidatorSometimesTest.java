// --- about start ---
// desc: Tests Validator sometimes and after: conditions, overloads, late calls and failures.
// outline: ValidatorSometimesTest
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.junit.jupiter.api.Test;

class ValidatorSometimesTest {

    private static Validator validatorOf(Map<String, Object> data) {
        return new ReferenceFactory()
                .make(data, Collections.<String, List<ValidationRule>>emptyMap());
    }

    private static ValidationRule afterRule(Runnable action) {
        return new ValidationRule() {
            @Override
            public void validate(String attribute, Object value, Failures fail) {
                action.run();
            }

            @Override
            public String ruleName() {
                return "inline_after";
            }
        };
    }

    private static Map<String, Object> dataOf(String... names) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (String name : names) {
            data.put(name, "x");
        }
        return data;
    }

    private static List<ValidationRule> rulesOf(SampleRules.Counting counting) {
        List<ValidationRule> rules = new ArrayList<>();
        rules.add(counting);
        return rules;
    }

    @Test
    void trueConditionRunsTheAddedRules() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a"));
        validator.sometimes("a", rulesOf(counting), data -> true);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void falseConditionDoesNotRunTheAddedRules() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a"));
        validator.sometimes("a", rulesOf(counting), data -> false);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, counting.calls());
    }

    @Test
    void conditionReceivesAnUnmodifiableMap() {
        // Arrange
        AtomicReference<Map<String, Object>> seen = new AtomicReference<>();
        Validator validator = validatorOf(dataOf("a"));

        // Act
        validator.sometimes("a", rulesOf(new SampleRules.Counting()), data -> {
            seen.set(data);
            return true;
        });

        // Assert
        assertThrows(UnsupportedOperationException.class, () -> seen.get().put("b", "y"));
    }

    @Test
    void collectionOverloadRunsTheRulesForBothAttributes() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a", "b"));
        validator.sometimes(Arrays.asList("a", "b"), rulesOf(counting), data -> true);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("a", "b"), counting.attributes());
    }

    @Test
    void singleAttributeOverloadReturnsTheSameValidator() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));

        // Act
        Validator returned =
                validator.sometimes("a", rulesOf(new SampleRules.Counting()), data -> true);

        // Assert
        assertSame(validator, returned);
    }

    @Test
    void collectionOverloadReturnsTheSameValidator() {
        // Arrange
        Validator validator = validatorOf(dataOf("a", "b"));

        // Act
        Validator returned =
                validator.sometimes(
                        Arrays.asList("a", "b"),
                        rulesOf(new SampleRules.Counting()), data -> true);

        // Assert
        assertSame(validator, returned);
    }

    @Test
    void conditionIsCalledAtRegistrationBeforeAnyResultCall() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        Validator validator = validatorOf(dataOf("a"));

        // Act
        validator.sometimes("a", rulesOf(new SampleRules.Counting()), data -> {
            calls.incrementAndGet();
            return true;
        });

        // Assert
        assertEquals(1, calls.get());
    }

    @Test
    void conditionIsNotCalledAgainWhenTheResultIsRead() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        Validator validator = validatorOf(dataOf("a"));
        validator.sometimes("a", rulesOf(new SampleRules.Counting()), data -> {
            calls.incrementAndGet();
            return true;
        });

        // Act
        validator.fails();

        // Assert
        assertEquals(1, calls.get());
    }

    @Test
    void sometimesAfterTheRunThrowsAlreadyRunCode() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(
                        DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.sometimes(
                                "a", rulesOf(new SampleRules.Counting()), data -> true));

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, error.errorCode());
    }

    @Test
    void sometimesAfterTheRunThrowsUsageKind() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(
                        DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.sometimes(
                                "a", rulesOf(new SampleRules.Counting()), data -> true));

        // Assert
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
    }

    @Test
    void sometimesAfterTheRunThrowsWithEmptyErrors() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(
                        DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.sometimes(
                                "a", rulesOf(new SampleRules.Counting()), data -> true));

        // Assert
        assertTrue(error.context().isEmpty());
    }

    @Test
    void collectionSometimesAfterTheRunThrowsAlreadyRunCode() {
        // Arrange
        Validator validator = validatorOf(dataOf("a", "b"));
        validator.fails();

        // Act
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(
                        DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.sometimes(
                                Arrays.asList("a", "b"),
                                rulesOf(new SampleRules.Counting()),
                                data -> true));

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, error.errorCode());
    }

    @Test
    void afterAfterTheRunThrowsAlreadyRunCode() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        ValidationRule rule = afterRule(() -> { });
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.after(rule));

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, error.errorCode());
    }

    @Test
    void afterAfterTheRunThrowsUsageKind() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        ValidationRule rule = afterRule(() -> { });
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.after(rule));

        // Assert
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
    }

    @Test
    void afterAfterTheRunThrowsWithEmptyErrors() {
        // Arrange
        Validator validator = validatorOf(dataOf("a"));
        validator.fails();

        // Act
        ValidationRule rule = afterRule(() -> { });
        DiwanContractsValidationAlreadyRunException error =
                assertThrows(DiwanContractsValidationAlreadyRunException.class,
                        () -> validator.after(rule));

        // Assert
        assertTrue(error.context().isEmpty());
    }

    @Test
    void afterRulesRunInRegistrationOrder() {
        // Arrange
        List<String> order = new ArrayList<>();
        Validator validator = validatorOf(dataOf("a"));
        validator.after(afterRule(() -> order.add("first")));
        validator.after(afterRule(() -> order.add("second")));
        validator.after(afterRule(() -> order.add("third")));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("first", "second", "third"), order);
    }

    @Test
    void throwingAfterRuleEndsTheRunWithThatException() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorOf(dataOf("a"));
        validator.after(afterRule(() -> {
            throw boom;
        }));

        // Act
        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void laterResultCallRethrowsTheSameAfterRuleException() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorOf(dataOf("a"));
        validator.after(afterRule(() -> {
            throw boom;
        }));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void laterResultCallAfterAThrowingRuleRunsNoRuleAgain() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a"));
        validator.sometimes("a", rulesOf(counting), data -> true);
        validator.after(afterRule(() -> {
            throw new IllegalStateException("boom");
        }));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        assertThrows(IllegalStateException.class, validator::failed);

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void laterResultCallAfterAThrowingRuleRunsNoAfterRuleAgain() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        Validator validator = validatorOf(dataOf("a"));
        validator.after(afterRule(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("boom");
        }));
        assertThrows(IllegalStateException.class, validator::fails);

        // Act
        assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertEquals(1, calls.get());
    }

    @Test
    void throwingSometimesConditionPropagatesFromSometimes() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Validator validator = validatorOf(dataOf("a"));

        // Act
        IllegalStateException thrown =
                assertThrows(
                        IllegalStateException.class,
                        () -> validator.sometimes(
                                "a",
                                rulesOf(new SampleRules.Counting()),
                                data -> {
                                    throw boom;
                                }));

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void throwingSometimesConditionStoresNoRules() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a"));
        assertThrows(
                IllegalStateException.class,
                () -> validator.sometimes("a", rulesOf(counting), data -> {
                    throw new IllegalStateException("boom");
                }));

        // Act
        validator.fails();

        // Assert
        assertEquals(0, counting.calls());
    }

    @Test
    void validatorStaysUsableAfterAThrowingSometimesCondition() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorOf(dataOf("a"));
        assertThrows(
                IllegalStateException.class,
                () -> validator.sometimes("a", rulesOf(new SampleRules.Counting()), data -> {
                    throw new IllegalStateException("boom");
                }));
        validator.sometimes("a", rulesOf(counting), data -> true);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void changingTheRulesListAfterSometimesDoesNotChangeTheRun() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        SampleRules.Counting added = new SampleRules.Counting();
        List<ValidationRule> rules = rulesOf(counting);
        Validator validator = validatorOf(dataOf("a"));
        validator.sometimes("a", rules, data -> true);

        // Act
        rules.add(added);
        rules.remove(counting);
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
        assertEquals(0, added.calls());
    }

    @Test
    void changingTheAttributesCollectionAfterSometimesDoesNotChangeTheRun() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        List<String> attributes = new ArrayList<>(Arrays.asList("a"));
        Validator validator = validatorOf(dataOf("a", "b"));
        validator.sometimes(attributes, rulesOf(counting), data -> true);

        // Act
        attributes.add("b");
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("a"), counting.attributes());
    }
}

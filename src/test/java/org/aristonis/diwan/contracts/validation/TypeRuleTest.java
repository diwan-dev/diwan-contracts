// --- about start ---
// desc: Tests the TypeRule default validate: it calls cast once and drops the result.
// outline: TypeRuleTest, ToInteger, defaultValidateCallsCastOnceWithSameArguments,
// defaultValidateReturnsNormallyWhenCastPasses, failureInsideCastReachesSinkThroughValidate,
// typeRuleIsAValidationRule, implicitDefaultsToFalse
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TypeRuleTest {

    /** Casts text to an Integer and reports a failure for text that is not a number. */
    private static final class ToInteger implements TypeRule<Integer> {

        private final List<String> attributes = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private final List<Failures> sinks = new ArrayList<>();

        @Override
        public Integer cast(String attribute, Object value, Failures fail) {
            attributes.add(attribute);
            values.add(value);
            sinks.add(fail);
            try {
                return Integer.valueOf(String.valueOf(value));
            } catch (NumberFormatException e) {
                fail.fail("The " + attribute + " field must be a whole number.");
                return null;
            }
        }

        @Override
        public String ruleName() {
            return "to_integer";
        }
    }

    /** Collects the messages of every failure it receives. */
    private static final class Sink implements Failures {

        private final List<String> messages = new ArrayList<>();

        @Override
        public void fail(String message) {
            messages.add(message);
        }

        @Override
        public void fail(String attribute, String message) {
            messages.add(attribute + ": " + message);
        }
    }

    @Test
    void defaultValidateCallsCastOnceWithSameArguments() {
        // Arrange
        ToInteger rule = new ToInteger();
        Sink sink = new Sink();

        // Act
        rule.validate("age", "25", sink);

        // Assert
        assertEquals(List.of("age"), rule.attributes);
        assertEquals(List.of("25"), rule.values);
        assertEquals(1, rule.sinks.size());
        assertSame(sink, rule.sinks.get(0));
    }

    @Test
    void defaultValidateReturnsNormallyWhenCastPasses() {
        // Arrange
        ToInteger rule = new ToInteger();
        Sink sink = new Sink();

        // Act
        rule.validate("age", "25", sink);

        // Assert
        assertTrue(sink.messages.isEmpty());
    }

    @Test
    void failureInsideCastReachesSinkThroughValidate() {
        // Arrange
        ToInteger rule = new ToInteger();
        Sink sink = new Sink();

        // Act
        rule.validate("age", "abc", sink);

        // Assert
        assertEquals(List.of("The age field must be a whole number."), sink.messages);
    }

    @Test
    void typeRuleIsAValidationRule() {
        // Arrange
        TypeRule<Integer> rule = new ToInteger();

        // Act
        ValidationRule asRule = rule;

        // Assert
        assertInstanceOf(TypeRule.class, asRule);
        assertEquals("to_integer", asRule.ruleName());
    }

    @Test
    void implicitDefaultsToFalse() {
        // Arrange
        TypeRule<Integer> rule = new ToInteger();

        // Act
        boolean implicit = rule.implicit();

        // Assert
        assertFalse(implicit);
    }
}

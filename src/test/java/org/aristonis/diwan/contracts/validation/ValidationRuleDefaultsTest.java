// --- about start ---
// desc: Checks the default values of the rule declarations on a plain rule and on a type rule,
// and the default call for a missing field.
// outline: ValidationRuleDefaultsTest, plainRuleDeclaresNothing, typeRuleDeclaresNothing,
// missingFieldDefaultsToOneValidateCallWithNull, PlainRule, TextType, RecordingRule, NoSink
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationRuleDefaultsTest {

    @Test
    void plainRuleDeclaresNothing() {
        // Arrange
        ValidationRule rule = new PlainRule();

        // Act and Assert
        assertFalse(rule.implicit());
        assertFalse(rule.allowsNull());
        assertFalse(rule.stopsOnFailure());
    }

    @Test
    void typeRuleDeclaresNothing() {
        // Arrange
        TypeRule<String> rule = new TextType();

        // Act and Assert
        assertFalse(rule.implicit());
        assertFalse(rule.allowsNull());
        assertFalse(rule.stopsOnFailure());
    }

    @Test
    void missingFieldDefaultsToOneValidateCallWithNull() {
        // Arrange
        RecordingRule rule = new RecordingRule();
        Failures sink = new NoSink();

        // Act
        rule.validateMissing("x", sink);

        // Assert
        assertEquals(Arrays.asList("x=null"), rule.calls);
        assertSame(sink, rule.sink);
    }

    private static final class PlainRule implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            // Only the declarations are read.
        }

        @Override
        public String ruleName() {
            return "plain";
        }
    }

    private static final class TextType implements TypeRule<String> {

        @Override
        public String cast(String attribute, Object value, Failures fail) {
            return String.valueOf(value);
        }

        @Override
        public String ruleName() {
            return "text";
        }
    }

    private static final class RecordingRule implements ValidationRule {

        private final List<String> calls = new ArrayList<>();
        private Failures sink;

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls.add(attribute + "=" + value);
            sink = fail;
        }

        @Override
        public String ruleName() {
            return "recording";
        }
    }

    private static final class NoSink implements Failures {

        @Override
        public void fail(String message) {
            // Only the identity of the sink is read.
        }

        @Override
        public void fail(String attribute, String message) {
            // Only the identity of the sink is read.
        }
    }
}

// --- about start ---
// desc: Checks the default values of the rule declarations on a plain rule and on a type rule.
// outline: ValidationRuleDefaultsTest, plainRuleDeclaresNothing, typeRuleDeclaresNothing,
// PlainRule, TextType
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertFalse;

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
}

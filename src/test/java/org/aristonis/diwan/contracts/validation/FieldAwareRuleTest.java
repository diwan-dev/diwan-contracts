// --- about start ---
// desc: Tests the field-aware rule contract: its default methods and the calls a validator makes
// to it, wrapped, shared and type rules included.
// outline: FieldAwareRuleTest, ReadsOther, Wrapper, TypeAndReader, CastReader
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;

class FieldAwareRuleTest {

    private static final int RUNS_PER_THREAD = 200;

    @Test
    void validateWithoutViewThrowsAndNamesTheRule() {
        // Arrange
        ValidationRule rule = new ReadsOther();
        List<String> failures = new ArrayList<>();

        // Act
        UnsupportedOperationException thrown = assertThrows(UnsupportedOperationException.class,
                () -> rule.validate("a", "x", sink(failures)));

        // Assert
        assertTrue(thrown.getMessage().contains("reads_other"), thrown.getMessage());
        assertTrue(failures.isEmpty());
    }

    @Test
    void validateMissingWithoutViewThrowsAndNamesTheRule() {
        // Arrange
        ValidationRule rule = new ReadsOther();

        // Act
        UnsupportedOperationException thrown = assertThrows(UnsupportedOperationException.class,
                () -> rule.validateMissing("a", sink(new ArrayList<>())));

        // Assert
        assertTrue(thrown.getMessage().contains("reads_other"), thrown.getMessage());
    }

    @Test
    void validateMissingWithViewValidatesANullValue() {
        // Arrange
        ReadsOther rule = new ReadsOther();

        // Act
        rule.validateMissing("a", emptyFields(), sink(new ArrayList<>()));

        // Assert
        assertEquals(List.of("a=null"), List.copyOf(rule.calls));
    }

    @Test
    void validatorPassesTheViewForPresentAndMissingFields() {
        // Arrange
        ReadsOther rule = new ReadsOther();
        Map<String, Object> data = map("other", "seen", "a", "x");

        // Act
        run(data, rules("a", rule, "b", rule));

        // Assert
        assertEquals(List.of("a=x:seen", "b=null:seen"), List.copyOf(rule.calls));
    }

    @Test
    void afterRuleGetsTheView() {
        // Arrange
        ReadsOther rule = new ReadsOther();
        Validator validator =
                new ReferenceFactory().make(map("other", "seen"), Collections.emptyMap());

        // Act
        validator.after(rule).fails();

        // Assert
        assertEquals(List.of("={other=seen}:seen"), List.copyOf(rule.calls));
    }

    @Test
    void typeRuleIsNeverCalledThroughTheFieldAwareMethods() {
        // Arrange
        TypeAndReader rule = new TypeAndReader();

        // Act
        run(map("a", "x"), rules("a", rule, "b", rule));

        // Assert
        assertEquals(List.of("cast:a", "cast:b"), rule.calls);
    }

    @Test
    void wrapperPassesTheViewOn() {
        // Arrange
        ReadsOther inner = new ReadsOther();
        Map<String, Object> data = map("other", "seen", "a", "x");

        // Act
        run(data, rules("a", new Wrapper(inner), "b", new Wrapper(inner)));

        // Assert
        assertEquals(List.of("a=x:seen", "b=null:seen"), List.copyOf(inner.calls));
    }

    @Test
    void castAndInputValuesAreReadFromOneView() {
        // Arrange
        CastReader rule = new CastReader();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("n", List.of(new SampleRules.IntegerType(false)));
        rules.put("a", List.of(rule));

        // Act
        run(map("n", "7", "a", "x"), rules);

        // Assert
        assertEquals(List.of("cast=7 input=7"), rule.seen);
        assertEquals(Integer.class, rule.castType);
        assertEquals(String.class, rule.inputType);
    }

    @Test
    void oneRuleObjectServesTwoValidatorsOnTwoThreads() {
        // Arrange
        ReadsOther rule = new ReadsOther();
        Runnable first = () -> repeat(rule, "left");
        Runnable second = () -> repeat(rule, "right");

        // Act
        CompletableFuture.allOf(
                CompletableFuture.runAsync(first), CompletableFuture.runAsync(second)).join();

        // Assert
        assertEquals(2 * RUNS_PER_THREAD, rule.calls.size());
        assertTrue(rule.calls.stream()
                .allMatch(call -> call.equals("a=left:left") || call.equals("a=right:right")));
    }

    private static void repeat(ValidationRule rule, String text) {
        for (int i = 0; i < RUNS_PER_THREAD; i++) {
            run(map("other", text, "a", text), rules("a", rule));
        }
    }

    private static void run(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        new ReferenceFactory().make(data, rules).fails();
    }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static Map<String, List<ValidationRule>> rules(Object... pairs) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            rules.put((String) pairs[i], List.of((ValidationRule) pairs[i + 1]));
        }
        return rules;
    }

    private static Failures sink(List<String> messages) {
        return new Failures() {
            @Override
            public void fail(String message) {
                messages.add(message);
            }

            @Override
            public void fail(String attribute, String message) {
                messages.add(message);
            }
        };
    }

    private static FieldValues emptyFields() {
        return new FieldValues() {
            @Override
            public String ruleKey() {
                return "a";
            }

            @Override
            public boolean has(String path) {
                return false;
            }

            @Override
            public Object get(String path) {
                return null;
            }

            @Override
            public boolean hasCast(String path) {
                return false;
            }

            @Override
            public Object getCast(String path) {
                return null;
            }
        };
    }

    /** Records each call, with the value of {@code other} when the input holds it. */
    private static final class ReadsOther implements FieldAwareRule {

        private final ConcurrentLinkedQueue<String> calls = new ConcurrentLinkedQueue<>();

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            String other = fields.has("other") ? ":" + fields.get("other") : "";
            calls.add(attribute + "=" + value + other);
        }

        @Override
        public String ruleName() {
            return "reads_other";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    private static final class Wrapper implements FieldAwareRule {

        private final FieldAwareRule inner;

        Wrapper(FieldAwareRule inner) {
            this.inner = inner;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            inner.validate(attribute, value, fields, fail);
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            inner.validateMissing(attribute, fields, fail);
        }

        @Override
        public String ruleName() {
            return inner.ruleName();
        }

        @Override
        public boolean implicit() {
            return inner.implicit();
        }
    }

    private static final class TypeAndReader implements TypeRule<Object>, FieldAwareRule {

        private final List<String> calls = new ArrayList<>();

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            calls.add("cast:" + attribute);
            return value;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls.add("validate:" + attribute);
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            calls.add("view:" + attribute);
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            calls.add("missing:" + attribute);
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            calls.add("plainMissing:" + attribute);
        }

        @Override
        public String ruleName() {
            return "any";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    private static final class CastReader implements FieldAwareRule {

        private final List<String> seen = new ArrayList<>();
        private Class<?> castType;
        private Class<?> inputType;

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            castType = fields.getCast("n").getClass();
            inputType = fields.get("n").getClass();
            seen.add("cast=" + fields.getCast("n") + " input=" + fields.get("n"));
        }

        @Override
        public String ruleName() {
            return "cast_reader";
        }
    }
}

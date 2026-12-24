// --- about start ---
// desc: Tests the run of a rule list with a type rule on the reference validator and factory.
// outline: TypeRuleRunTest, ToInteger, Probe, ReadsAge, typeRulePlacedLastRunsFirst,
// failedCastSkipsOtherRulesAtThatPathOnly, failureOnOtherAttributeCountsAsFailedCast,
// otherRuleReceivesCastValue, validatedHoldsCastValueAndPlainFieldKeepsInput,
// inputAndFieldValuesStayInput, afterRuleSeesInput, nullCastWithoutFailIsKept,
// wildcardCastsAndSkipsPerPath, lastCastInRunOrderWins,
// implicitTypeRuleGetsNullForMissingFieldAndNonImplicitIsNotCalled,
// duplicateTypeRuleFailsAtMake, duplicateTypeRuleFailsAtSometimesEvenWithFalseCondition,
// listWithoutTypeRuleRunsInOrder,
// ImplicitType, missingFieldCastGetsNullAndStaysOutOfResult, missingFieldCastFailureIsRecorded,
// nullElementInOtherListFailsBeforeDuplicateAtMake,
// nullAttributeFailsBeforeDuplicateAtSometimes
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;
import org.junit.jupiter.api.Test;

class TypeRuleRunTest {

    private final Factory factory = new ReferenceFactory();

    /** Casts text to an Integer; reports a failure, on a chosen attribute, for other text. */
    private static final class ToInteger implements TypeRule<Integer> {

        private final List<String> calls = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private final String failAttribute;
        private final boolean implicit;

        ToInteger() {
            this(null, false);
        }

        ToInteger(String failAttribute, boolean implicit) {
            this.failAttribute = failAttribute;
            this.implicit = implicit;
        }

        @Override
        public Integer cast(String attribute, Object value, Failures fail) {
            calls.add(attribute);
            values.add(value);
            if (value == null) {
                return null;
            }
            try {
                return Integer.valueOf(String.valueOf(value));
            } catch (NumberFormatException e) {
                if (failAttribute == null) {
                    fail.fail("The " + attribute + " field must be a whole number.");
                } else {
                    fail.fail(failAttribute, "The " + attribute + " field must be a number.");
                }
                return null;
            }
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        @Override
        public String ruleName() {
            return "to_integer";
        }
    }

    /** Records every call. */
    private static final class Probe implements ValidationRule {

        private final List<String> calls = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private final String name;

        Probe(String name) {
            this.name = name;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls.add(attribute);
            values.add(value);
        }

        @Override
        public String ruleName() {
            return name;
        }
    }

    /** Records what the input holds at {@code age} when it is called. */
    private static final class ReadsAge implements FieldAwareRule {

        private final List<Object> seen = new ArrayList<>();

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            seen.add(fields.get("age"));
        }

        @Override
        public String ruleName() {
            return "reads_age";
        }
    }

    /** Fails every call. */
    private static final class AlwaysFails implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            fail.fail("The " + attribute + " field is wrong.");
        }

        @Override
        public String ruleName() {
            return "always_fails";
        }
    }

    /** A rule that runs a callback with the path. */
    private static final class Plain implements ValidationRule {

        private final Consumer<String> callback;

        Plain(Consumer<String> callback) {
            this.callback = callback;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            callback.accept(attribute);
        }

        @Override
        public String ruleName() {
            return "plain";
        }
    }

    /** A type rule that returns a fixed cast value without failing. */
    private static final class Fixed implements TypeRule<Object> {

        private final Object result;
        private final Consumer<String> callback;

        Fixed(Object result, Consumer<String> callback) {
            this.result = result;
            this.callback = callback;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            callback.accept(attribute);
            return result;
        }

        @Override
        public String ruleName() {
            return "fixed";
        }
    }

    /** An implicit type rule that records its calls and optionally fails every one. */
    private static final class ImplicitType implements TypeRule<Object> {

        private final List<String> calls = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private final Object result;
        private final boolean failsAlways;

        ImplicitType(Object result, boolean failsAlways) {
            this.result = result;
            this.failsAlways = failsAlways;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            calls.add(attribute);
            values.add(value);
            if (failsAlways) {
                fail.fail("The " + attribute + " field is required.");
            }
            return result;
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return "implicit_type";
        }
    }

    private static Map<String, Object> data(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static Map<String, List<ValidationRule>> rules(Object... pairs) {
        Map<String, List<ValidationRule>> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            ValidationRule[] list = (ValidationRule[]) pairs[i + 1];
            map.put((String) pairs[i], new ArrayList<>(Arrays.asList(list)));
        }
        return map;
    }

    private static ValidationRule[] list(ValidationRule... rules) {
        return rules;
    }

    @Test
    void typeRulePlacedLastRunsFirst() {
        // Arrange
        List<String> order = new ArrayList<>();
        ValidationRule plain = new Plain(path -> order.add("plain"));
        TypeRule<Object> type = new Fixed(1, path -> order.add("type"));
        Validator validator = factory.make(data("age", "25"), rules("age", list(plain, type)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("type", "plain"), order);
    }

    @Test
    void failedCastSkipsOtherRulesAtThatPathOnly() {
        // Arrange
        Probe probe = new Probe("probe");
        Validator validator = factory.make(
                data("age", "abc", "year", "2020", "name", "x"),
                rules("age", list(probe, new ToInteger()),
                        "year", list(new ToInteger(), probe),
                        "name", list(probe)));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
        assertEquals(Arrays.asList("year", "name"), probe.calls);
        assertEquals("to_integer", validator.failed().get("age").get(0).ruleName());
    }

    @Test
    void failureOnOtherAttributeCountsAsFailedCast() {
        // Arrange
        Probe probe = new Probe("probe");
        Validator validator = factory.make(
                data("age", "abc"),
                rules("age", list(new ToInteger("note", false), probe)));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
        assertTrue(probe.calls.isEmpty());
        assertTrue(validator.errors().has("note"));
    }

    @Test
    void otherRuleReceivesCastValue() {
        // Arrange
        Probe probe = new Probe("probe");
        Validator validator = factory.make(
                data("age", "25"), rules("age", list(new ToInteger(), probe)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.<Object>asList(25), probe.values);
    }

    @Test
    void validatedHoldsCastValueAndPlainFieldKeepsInput() {
        // Arrange
        Validator validator = factory.make(
                data("name", "jhon Duo", "age", "25"),
                rules("name", list(new Probe("p")), "age", list(new ToInteger())));

        // Act
        Map<String, Object> validated = validator.validated();
        Map<String, Object> validate = validator.validate();

        // Assert
        assertEquals(data("name", "jhon Duo", "age", 25), validated);
        assertEquals(validated, validate);
    }

    @Test
    void inputAndFieldValuesStayInput() {
        // Arrange
        Map<String, Object> input = data("age", "25");
        ReadsAge reader = new ReadsAge();
        Validator validator = factory.make(
                input, rules("age", list(new ToInteger(), reader)));

        // Act
        validator.validated();

        // Assert
        assertEquals(data("age", "25"), input);
        assertEquals(Arrays.<Object>asList("25"), reader.seen);
    }

    @Test
    void afterRuleSeesInput() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Validator validator = factory.make(
                data("age", "25"), rules("age", list(new ToInteger())));
        validator.after(new ValidationRule() {
            @Override
            public void validate(String attribute, Object value, Failures fail) {
                seen.add(value);
            }

            @Override
            public String ruleName() {
                return "after_probe";
            }
        });

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.<Object>asList(data("age", "25")), seen);
    }

    @Test
    void nullCastWithoutFailIsKept() {
        // Arrange
        Probe probe = new Probe("probe");
        TypeRule<Object> toNull = new Fixed(null, path -> { });
        Validator validator = factory.make(
                data("age", "25"), rules("age", list(toNull, probe)));

        // Act
        Map<String, Object> validated = validator.validated();

        // Assert
        assertTrue(validated.containsKey("age"));
        assertNull(validated.get("age"));
        assertEquals(1, probe.values.size());
        assertNull(probe.values.get(0));
    }

    @Test
    void wildcardCastsAndSkipsPerPath() {
        // Arrange
        Probe probe = new Probe("probe");
        Map<String, Object> input =
                data("items", new ArrayList<Object>(Arrays.asList("1", "x", "3")));
        Validator validator = factory.make(
                input, rules("items.*", list(probe, new ToInteger())));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
        assertEquals(Arrays.asList("items.0", "items.2"), probe.calls);
        assertEquals(Arrays.<Object>asList(1, 3), probe.values);
        assertEquals(Arrays.asList("items.1"), new ArrayList<>(validator.failed().keySet()));
    }

    @Test
    void lastCastInRunOrderWins() {
        // Arrange
        Map<String, Object> input = data("items", new ArrayList<Object>(Arrays.asList("a", "b")));
        Validator validator = factory.make(input, rules(
                "items.*", list(new Fixed("first", path -> { })),
                "items.1", list(new Fixed("second", path -> { }))));

        // Act
        Map<String, Object> validated = validator.validated();

        // Assert
        assertEquals(data("items", Arrays.<Object>asList("first", "second")), validated);
    }

    @Test
    void implicitTypeRuleGetsNullForMissingFieldAndNonImplicitIsNotCalled() {
        // Arrange
        ToInteger implicit = new ToInteger(null, true);
        ToInteger plain = new ToInteger();
        Validator validator = factory.make(
                data(), rules("a", list(implicit), "b", list(plain)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("a"), implicit.calls);
        assertNull(implicit.values.get(0));
        assertTrue(plain.calls.isEmpty());
    }

    @Test
    void duplicateTypeRuleFailsAtMake() {
        // Arrange
        Map<String, List<ValidationRule>> twoTypes =
                rules("age", list(new ToInteger(), new ToInteger()));

        // Act and Assert
        assertThrows(DiwanContractsValidationTypeRuleDuplicateException.class,
                () -> factory.make(data("age", "1"), twoTypes));
    }

    @Test
    void nullRulesStillFailWithNullPointerBeforeDuplicateCheck() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("age", Arrays.asList(new ToInteger(), new ToInteger(), null));

        // Act and Assert
        assertThrows(NullPointerException.class, () -> factory.make(data(), rules));
    }

    @Test
    void duplicateTypeRuleFailsAtSometimesEvenWithFalseCondition() {
        // Arrange
        Validator validator = factory.make(data("age", "1"), rules());
        List<ValidationRule> twoTypes = Arrays.asList(new ToInteger(), new ToInteger());

        // Act and Assert
        assertThrows(DiwanContractsValidationTypeRuleDuplicateException.class,
                () -> validator.sometimes("age", twoTypes, d -> false));
    }

    @Test
    void listWithoutTypeRuleRunsInOrder() {
        // Arrange
        List<String> order = new ArrayList<>();
        ValidationRule one = new Plain(path -> order.add("one:" + path));
        ValidationRule two = new Plain(path -> order.add("two:" + path));
        Validator validator = factory.make(
                data("a", "1", "b", "2"), rules("a", list(one, two, new AlwaysFails()),
                        "b", list(one)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("one:a", "two:a", "one:b"), order);
        assertFalse(validator.failed().containsKey("b"));
    }

    @Test
    void missingFieldCastGetsNullAndStaysOutOfResult() {
        // Arrange
        ImplicitType type = new ImplicitType(7, false);
        Validator validator = factory.make(
                data("a", "1"), rules("a", list(new Probe("p")), "b", list(type)));

        // Act
        Map<String, Object> validated = validator.validated();

        // Assert
        assertEquals(Arrays.asList("b"), type.calls);
        assertNull(type.values.get(0));
        assertEquals(data("a", "1"), validated);
    }

    @Test
    void missingFieldCastFailureIsRecorded() {
        // Arrange
        ImplicitType type = new ImplicitType(7, true);
        Validator validator = factory.make(data("a", "1"), rules("b", list(type)));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
        assertTrue(validator.errors().has("b"));
        assertEquals("implicit_type", validator.failed().get("b").get(0).ruleName());
    }

    @Test
    void nullElementInOtherListFailsBeforeDuplicateAtMake() {
        // Arrange
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Arrays.asList(new ToInteger(), new ToInteger()));
        rules.put("b", Arrays.asList(new ToInteger(), null));

        // Act and Assert
        assertThrows(NullPointerException.class, () -> factory.make(data(), rules));
    }

    @Test
    void nullAttributeFailsBeforeDuplicateAtSometimes() {
        // Arrange
        Validator validator = factory.make(data("age", "1"), rules());
        List<String> attributes = Arrays.asList("age", null);
        List<ValidationRule> twoTypes = Arrays.asList(new ToInteger(), new ToInteger());

        // Act and Assert
        assertThrows(NullPointerException.class,
                () -> validator.sometimes(attributes, twoTypes, d -> true));
    }
}

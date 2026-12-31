// --- about start ---
// desc: Tests what stops the rules of one path: an allowed null, a declared stop and a failed
// implicit rule, and the path-by-path order of a wildcard list.
// outline: FieldStopTest, Logging, Marking
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FieldStopTest {

    private final Factory factory = new ReferenceFactory();

    /** Logs each call as tag, attribute and value. */
    private static final class Logging implements ValidationRule {

        private final String tag;
        private final boolean implicit;
        private final List<String> log;

        Logging(String tag, boolean implicit, List<String> log) {
            this.tag = tag;
            this.implicit = implicit;
            this.log = log;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            String type = value == null ? "null" : value.getClass().getSimpleName();
            log.add(tag + ":" + attribute + "=" + value + "(" + type + ")");
        }

        @Override
        public String ruleName() {
            return "logging";
        }

        @Override
        public boolean implicit() {
            return implicit;
        }
    }

    /** Implicit type rule that casts every value, null included, to a marker text. */
    private static final class Marking implements TypeRule<String> {

        @Override
        public String cast(String attribute, Object value, Failures fail) {
            return "marked";
        }

        @Override
        public String ruleName() {
            return "marking";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    private static Map<String, Object> data(String key, Object value) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(key, value);
        return data;
    }

    private static Map<String, List<ValidationRule>> rules(String key, ValidationRule... list) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(key, Arrays.asList(list));
        return rules;
    }

    private static List<String> messages(Validator validator) {
        List<String> messages = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            messages.add(error.field() + ": " + error.message());
        }
        return messages;
    }

    @Test
    void allowedNullReachesOnlyImplicitRulesOfEveryList() {
        // Arrange
        SampleRules.Counting plain = new SampleRules.Counting();
        SampleRules.Counting later = new SampleRules.Counting();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        List<String> log = new ArrayList<>();
        Validator validator = factory.make(data("n", null), rules("n", plain, type));
        validator.sometimes("n",
                Arrays.asList(later, new Logging("implicit", true, log),
                        new SampleRules.Nullable()),
                input -> true);

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(0, plain.calls());
        assertEquals(0, later.calls());
        assertEquals(0, type.calls());
        assertEquals(Collections.singletonList("implicit:n=null(null)"), log);
        assertEquals(Collections.singletonMap("n", null), result);
    }

    @Test
    void implicitTypeRuleStillCastsAnAllowedNull() {
        // Arrange
        Validator validator = factory.make(data("n", null),
                rules("n", new SampleRules.Nullable(), new Marking()));

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(Collections.singletonMap("n", "marked"), result);
    }

    @Test
    void emptyValuesAreNotAnAllowedNull() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("text", "");
        input.put("number", 0);
        input.put("flag", false);
        input.put("list", new ArrayList<>());
        input.put("map", new LinkedHashMap<>());
        SampleRules.Counting count = new SampleRules.Counting();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        for (String key : Arrays.asList("text", "number", "flag", "list", "map", "missing")) {
            rules.put(key, Arrays.asList(new SampleRules.Nullable(), count));
        }

        // Act
        factory.make(input, rules).fails();

        // Assert
        assertEquals(Arrays.asList("text", "number", "flag", "list", "map"), count.attributes());
    }

    @Test
    void declaredStopSkipsTheRestOfThePathInEveryListWhateverItsPlace() {
        // Arrange
        SampleRules.Counting sameList = new SampleRules.Counting();
        SampleRules.Counting laterList = new SampleRules.Counting();
        SampleRules.Counting otherPath = new SampleRules.Counting();
        Map<String, Object> input = data("n", "x");
        input.put("m", "y");
        Map<String, List<ValidationRule>> rules = rules("n",
                new SampleRules.Failing("first", "The n field is wrong."), sameList,
                new SampleRules.Bail());
        rules.put("m", Arrays.asList(
                new SampleRules.Failing("second", "The m field is wrong."), otherPath));
        Validator validator = factory.make(input, rules);
        validator.sometimes("n", Collections.singletonList(laterList), data -> true);

        // Act
        List<String> errors = messages(validator);

        // Assert
        assertEquals(0, sameList.calls());
        assertEquals(0, laterList.calls());
        assertEquals(1, otherPath.calls());
        assertEquals(Arrays.asList("n: The n field is wrong.", "m: The m field is wrong."),
                errors);
    }

    @Test
    void failureReportedUnderAnotherAttributeStopsTheRunningPathOnly() {
        // Arrange
        SampleRules.Counting onRunningPath = new SampleRules.Counting();
        SampleRules.Counting onNamedPath = new SampleRules.Counting();
        Map<String, Object> input = data("a", "x");
        input.put("b", "y");
        Map<String, List<ValidationRule>> rules = rules("a",
                new SampleRules.Bail(), new SampleRules.CrossField(), onRunningPath);
        rules.put("b", Arrays.asList(new SampleRules.Bail(), onNamedPath));

        // Act
        factory.make(input, rules).fails();

        // Assert
        assertEquals(0, onRunningPath.calls());
        assertEquals(1, onNamedPath.calls());
    }

    @Test
    void failedImplicitRuleStopsTheListsThatComeBeforeItsOwn() {
        // Arrange
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("n", null), rules("n", type));
        validator.sometimes("n",
                Collections.singletonList(new SampleRules.Required()), input -> true);

        // Act
        List<String> errors = messages(validator);

        // Assert
        assertEquals(0, type.calls());
        assertEquals(Collections.singletonList("n: The n field is required."), errors);
    }

    @Test
    void requiredAndIntegerOnAPresentNullGiveOneError() {
        // Arrange
        Validator validator = factory.make(data("n", null),
                rules("n", new SampleRules.Required(), new SampleRules.IntegerType(false)));

        // Act
        List<String> errors = messages(validator);

        // Assert
        assertEquals(Collections.singletonList("n: The n field is required."), errors);
    }

    @Test
    void failedImplicitTypeRuleStopsASecondList() {
        // Arrange
        SampleRules.Counting second = new SampleRules.Counting();
        Validator validator = factory.make(data("n", "abc"),
                rules("n", new SampleRules.IntegerType(true)));
        validator.sometimes("n", Collections.singletonList(second), input -> true);

        // Act
        List<String> errors = messages(validator);

        // Assert
        assertEquals(0, second.calls());
        assertEquals(Collections.singletonList("n: The n field must be a whole number."), errors);
    }

    @Test
    void implicitRuleRunsFirstWithTheInputValue() {
        // Arrange
        List<String> log = new ArrayList<>();
        Validator validator = factory.make(data("n", "25"), rules("n",
                new SampleRules.IntegerType(false), new Logging("plain", false, log),
                new Logging("implicit", true, log)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("implicit:n=25(String)", "plain:n=25(Integer)"), log);
    }

    @Test
    void wildcardListFinishesOnePathBeforeTheNext() {
        // Arrange
        List<String> log = new ArrayList<>();
        Validator validator = factory.make(data("items", Arrays.asList("1", "2")),
                rules("items.*", new Logging("first", false, log),
                        new Logging("second", false, log)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(
                "first:items.0=1(String)", "second:items.0=1(String)",
                "first:items.1=2(String)", "second:items.1=2(String)"), log);
    }
}

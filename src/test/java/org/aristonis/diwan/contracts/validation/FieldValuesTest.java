// --- about start ---
// desc: Tests the view of the fields: rule key, presence, stars over the current item, real keys,
// refused paths and read-only values.
// outline: FieldValuesTest, Asking
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FieldValuesTest {

    private static final List<BiConsumer<FieldValues, String>> PATH_METHODS = List.of(
            FieldValues::has, FieldValues::get, FieldValues::hasCast, FieldValues::getCast);

    @Test
    void presentNullIsToldFromAMissingField() {
        // Arrange
        Map<String, Object> data = map("a", null);

        // Act
        List<String> seen = ask(data, "x", "a", "b");

        // Assert
        assertEquals(List.of("true:null", "false:null"), seen);
    }

    @Test
    void oneStarReadsTheSameItem() {
        // Arrange
        Map<String, Object> data = map("items", list(map("type", "a"), map("type", "b")));

        // Act
        List<String> seen = ask(data, "items.*.code", "items.*.type");

        // Assert
        assertEquals(List.of("true:a", "true:b"), seen);
    }

    @Test
    void twoStarsAreFilledInOrder() {
        // Arrange
        Map<String, Object> data = map("rows", list(
                map("cells", list(map("t", "00"), map("t", "01"))),
                map("cells", list(map("t", "10")))));

        // Act
        List<String> seen = ask(data, "rows.*.cells.*.v", "rows.*.cells.*.t");

        // Assert
        assertEquals(List.of("true:00", "true:01", "true:10"), seen);
    }

    @Test
    void aPathOfAnotherDepthStillReadsTheSameItem() {
        // Arrange
        Map<String, Object> data = map("items", list(
                map("code", "c0", "meta", map("type", "t0")),
                map("code", "c1", "meta", map("type", "t1"))));

        // Act
        List<String> deeper = ask(data, "items.*.code", "items.*.meta.type");
        List<String> shallower = ask(data, "items.*.meta.type", "items.*.code");

        // Assert
        assertEquals(List.of("true:t0", "true:t1"), deeper);
        assertEquals(List.of("true:c0", "true:c1"), shallower);
    }

    @Test
    void aStarIsFilledWithTheRealKey() {
        // Arrange
        Map<Object, Object> items = new LinkedHashMap<>();
        items.put("a.b", map("type", "dotted"));
        items.put("a", map("b", map("type", "nested")));
        items.put(1, map("type", "number"));
        items.put("1", map("type", "text"));
        items.put(null, map("type", "none"));
        items.put("", map("type", "empty"));
        Asking rule = new Asking("items.*.type");

        // Act
        run(map("items", items), rules("items.*.code", rule));

        // Assert
        assertEquals(
                List.of("true:dotted", "false:null", "true:number", "true:text", "true:none",
                        "true:empty"),
                rule.seen);
    }

    @Test
    void aDottedTopLevelKeyIsNotReadForADottedPath() {
        // Arrange
        Map<String, Object> data = map("a.b", "flat", "a", map());

        // Act
        List<String> seen = ask(data, "x", "a.b");

        // Assert
        assertEquals(List.of("false:null"), seen);
    }

    @Test
    void listPositionAndTextKeyNameEachOther() {
        // Arrange
        Map<String, Object> listToMap = map(
                "left", list("x"), "right", map("0", "zero"));
        Map<String, Object> mapToList = map(
                "left", map("0", "x"), "right", list("first"));

        // Act
        List<String> fromList = ask(listToMap, "left.*", "right.*");
        List<String> fromMap = ask(mapToList, "left.*", "right.*");

        // Assert
        assertEquals(List.of("true:zero"), fromList);
        assertEquals(List.of("true:first"), fromMap);
    }

    @Test
    void oneRuleInTwoListsTakesTheStarsOfEachRuleKey() {
        // Arrange: both keys reach items.0.code, where "*" stands for 0 in one and for
        // "items" in the other.
        Map<String, Object> data = map("items", list(map("code", "c")), "0", "zero");
        Asking rule = new Asking("*");
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("items.*.code", List.of(rule));
        rules.put("*.0.code", List.of(rule));

        // Act
        run(data, rules);

        // Assert
        assertEquals(List.of("true:zero", "true:[{code=c}]", "true:zero"), rule.seen);
    }

    @Test
    void ownFieldReadByRuleKeyGivesTheInputValue() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Asking rule = Asking.notImplicit(fields -> {
            seen.add(fields.get(fields.ruleKey()));
            seen.add(fields.get("b"));
        });
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", List.of(new SampleRules.IntegerType(false), rule));

        // Act
        run(map("a", "5", "b", "5"), rules);

        // Assert
        assertEquals(List.of("5", "5"), seen);
    }

    @Test
    void confirmationOfAnItemWithADottedKeyIsItsSibling() {
        // Arrange
        Map<String, Object> data = map(
                "items", map("x.y", map("password", "s", "password_confirmation", "t")));
        List<Object> seen = new ArrayList<>();
        Asking rule = new Asking(
                fields -> seen.add(fields.get(fields.ruleKey() + "_confirmation")));

        // Act
        run(data, rules("items.*.password", rule));

        // Assert
        assertEquals(List.of("t"), seen);
    }

    @Test
    void confirmationOfAKeyEndingInAStarNamesAMapKey() {
        // Arrange
        Map<String, Object> data = map("tags", map("a", "x", "*_confirmation", "z"));
        List<Object> seen = new ArrayList<>();
        Asking rule = new Asking(
                fields -> seen.add(fields.get(fields.ruleKey() + "_confirmation")));

        // Act
        run(data, rules("tags.*", rule));

        // Assert
        assertEquals(List.of("z", "z"), seen);
    }

    @Test
    void eachRuleSeesTheKeyOfItsOwnList() {
        // Arrange
        List<String> seen = new ArrayList<>();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("items.*.a",
                List.of(new Asking(fields -> seen.add("star " + fields.ruleKey()))));
        rules.put("items.0.a",
                List.of(new Asking(fields -> seen.add("plain " + fields.ruleKey()))));

        // Act
        run(map("items", list(map("a", "v"))), rules);

        // Assert
        assertEquals(List.of("star items.*.a", "plain items.0.a"), seen);
    }

    @Test
    void implicitRuleRunningAheadOfItsListSeesItsOwnKey() {
        // Arrange: both rules are called for the missing field on the first list's visit.
        List<String> seen = new ArrayList<>();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("items.*.x",
                List.of(new Asking(fields -> seen.add("first " + fields.ruleKey()))));
        rules.put("other", List.of(new Asking(fields -> seen.add("other"))));
        rules.put("items.0.x",
                List.of(new Asking(fields -> seen.add("ahead " + fields.ruleKey()))));

        // Act
        run(map("items", list(map()), "other", "o"), rules);

        // Assert
        assertEquals(List.of("first items.*.x", "ahead items.0.x", "other"), seen);
    }

    @Test
    void rulesAddedBySometimesSeeTheAttributeAsTheirKey() {
        // Arrange
        List<String> seen = new ArrayList<>();
        Validator validator = new ReferenceFactory()
                .make(map("items", list(map("a", "v"))), Collections.emptyMap());
        validator.sometimes("items.*.a",
                List.of(new Asking(fields -> seen.add(fields.ruleKey()))), data -> true);

        // Act
        validator.fails();

        // Assert
        assertEquals(List.of("items.*.a"), seen);
    }

    @Test
    void afterRuleHasAnEmptyKeyAndReadsInputAndCastValues() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Validator validator = new ReferenceFactory().make(
                map("a", "x", "n", "7"), rules("n", new SampleRules.IntegerType(false)));
        validator.after(new Asking(fields -> {
            seen.add(fields.ruleKey());
            seen.add(fields.get("a"));
            seen.add(fields.get("n"));
            seen.add(fields.getCast("n"));
            assertThrows(IllegalArgumentException.class, () -> fields.get(fields.ruleKey()));
        }));

        // Act
        validator.fails();

        // Assert
        assertEquals(List.of("", "x", "7", 7), seen);
    }

    @Test
    void afterRuleCannotAskWithAStar() {
        for (BiConsumer<FieldValues, String> method : PATH_METHODS) {
            // Arrange
            Validator validator = new ReferenceFactory()
                    .make(map("items", list("x")), Collections.emptyMap());
            validator.after(new Asking(fields -> method.accept(fields, "items.*")));

            // Act
            DiwanContractsValidationRuleMisplacedException thrown = assertThrows(
                    DiwanContractsValidationRuleMisplacedException.class, validator::fails);

            // Assert
            assertEquals("asking", thrown.context().get("rule"));
        }
    }

    @Test
    void aStarTooManyIsRefusedBeforeAnyCast() {
        for (BiConsumer<FieldValues, String> method : PATH_METHODS) {
            // Arrange
            SampleRules.IntegerType type = new SampleRules.IntegerType(false);
            Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
            rules.put("a", List.of(new Asking(fields -> method.accept(fields, "prices.*"))));
            rules.put("prices.*", List.of(type));

            // Act
            DiwanContractsValidationRuleMisplacedException thrown = assertThrows(
                    DiwanContractsValidationRuleMisplacedException.class,
                    () -> run(map("a", "x", "prices", list("1")), rules));

            // Assert
            assertEquals("asking", thrown.context().get("rule"));
            assertEquals(0, type.calls());
        }
    }

    @Test
    void aSecondStarUnderAKeyWithOneIsRefused() {
        for (BiConsumer<FieldValues, String> method : PATH_METHODS) {
            // Arrange
            Map<String, Object> data = map("items", list(map("a", "x", "b", list("y"))));

            // Act
            DiwanContractsValidationRuleMisplacedException thrown = assertThrows(
                    DiwanContractsValidationRuleMisplacedException.class,
                    () -> during(data, "items.*.a",
                            fields -> method.accept(fields, "items.*.b.*")));

            // Assert
            assertEquals("asking", thrown.context().get("rule"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "secret..b", "secret.", ".secret"})
    void aMalformedPathIsRefusedByEveryMethod(String path) {
        for (BiConsumer<FieldValues, String> method : PATH_METHODS) {
            // Arrange
            Map<String, Object> data = map("items", list("x"));

            // Act
            IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                    () -> during(data, "items.*", fields -> method.accept(fields, path)));

            // Assert
            assertFalse(thrown.getMessage().contains("secret"), thrown.getMessage());
        }
    }

    @Test
    void aNullPathIsRefusedByEveryMethod() {
        for (BiConsumer<FieldValues, String> method : PATH_METHODS) {
            // Arrange
            Map<String, Object> data = map("a", "x");

            // Act and Assert
            assertThrows(NullPointerException.class,
                    () -> during(data, "a", fields -> method.accept(fields, null)));
        }
    }

    @Test
    void mapsAndListsAreReadOnlyAtEveryDepth() {
        // Arrange
        Map<String, Object> data = map("a", map("b", list(map("c", "d"))));

        // Act and Assert
        during(data, "x", fields -> {
            Map<?, ?> outer = (Map<?, ?>) fields.get("a");
            List<?> inner = (List<?>) outer.get("b");
            assertThrows(UnsupportedOperationException.class, outer::clear);
            assertThrows(UnsupportedOperationException.class, inner::clear);
            assertThrows(UnsupportedOperationException.class,
                    ((Map<?, ?>) inner.get(0))::clear);
        });
    }

    @Test
    void aChangeToTheDataAfterMakeDoesNotShow() {
        // Arrange
        List<Object> tags = list("x", "y");
        List<Object> seen = new ArrayList<>();
        Validator validator = new ReferenceFactory().make(
                map("tags", tags), rules("tags", new Asking(
                        fields -> seen.add(fields.get("tags")))));

        // Act
        tags.add("added-by-caller");
        validator.fails();

        // Assert
        assertEquals(List.of(List.of("x", "y")), seen);
    }

    /** Runs the asking rule under the rule key and returns what it read at each call. */
    private static List<String> ask(Map<String, Object> data, String ruleKey, String... paths) {
        Asking rule = new Asking(paths);
        run(data, rules(ruleKey, rule));
        return rule.seen;
    }

    private static void during(Map<String, Object> data, String ruleKey,
            Consumer<FieldValues> action) {
        run(data, rules(ruleKey, new Asking(action)));
    }

    private static void run(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        new ReferenceFactory().make(data, rules).fails();
    }

    private static Map<String, List<ValidationRule>> rules(String key, ValidationRule rule) {
        return Collections.singletonMap(key, List.of(rule));
    }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static List<Object> list(Object... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    /** Rule, implicit unless built otherwise, that records what it reads for each path. */
    private static final class Asking implements FieldAwareRule {

        private final List<String> seen = new ArrayList<>();
        private final Consumer<FieldValues> action;
        private boolean implicit = true;

        static Asking notImplicit(Consumer<FieldValues> action) {
            Asking rule = new Asking(action);
            rule.implicit = false;
            return rule;
        }

        Asking(String... paths) {
            this.action = fields -> {
                for (String path : paths) {
                    seen.add(fields.has(path) + ":" + fields.get(path));
                }
            };
        }

        Asking(Consumer<FieldValues> action) {
            this.action = action;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            action.accept(fields);
        }

        @Override
        public String ruleName() {
            return "asking";
        }

        @Override
        public boolean implicit() {
            return implicit;
        }
    }
}

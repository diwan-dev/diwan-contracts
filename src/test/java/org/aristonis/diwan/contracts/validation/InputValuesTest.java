// --- about start ---
// desc: Tests the view of the input fields: presence, stars over the current item, real keys,
// refused paths and read-only values.
// outline: InputValuesTest, Asking
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InputValuesTest {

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

        // Act: built directly, because the factory copy turns every map key into text.
        new ReferenceValidator(map("items", items), rules("items.*.code", rule)).fails();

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

    @ParameterizedTest
    @ValueSource(strings = {"", "a..b", "a.", ".a", "items.*.*"})
    void aMalformedPathIsRefused(String path) {
        // Arrange
        Map<String, Object> data = map("items", list("x"));

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> during(data, "items.*", input -> input.has(path)));

        // Assert
        assertTrue(thrown.getMessage().contains("\"" + path + "\""), thrown.getMessage());
    }

    @Test
    void aStarUnderAKeyWithoutOneIsRefused() {
        // Arrange
        Map<String, Object> data = map("a", "x");

        // Act and Assert
        assertThrows(IllegalArgumentException.class,
                () -> during(data, "a", input -> input.get("items.*")));
    }

    @Test
    void anAfterRuleCannotAskWithAStar() {
        // Arrange
        Asking rule = new Asking("items.*");
        Validator validator = new ReferenceFactory()
                .make(map("items", list("x")), rules("items.*", new SampleRules.Required()));

        // Act and Assert
        assertThrows(IllegalArgumentException.class, () -> validator.after(rule).fails());
    }

    @Test
    void aNullPathIsRefused() {
        // Arrange
        Map<String, Object> data = map("a", "x");

        // Act and Assert
        assertThrows(NullPointerException.class,
                () -> during(data, "a", input -> input.has(null)));
        assertThrows(NullPointerException.class,
                () -> during(data, "a", input -> input.get(null)));
    }

    @Test
    void mapsAndListsAreReadOnlyAtEveryDepth() {
        // Arrange
        Map<String, Object> data = map("a", map("b", list(map("c", "d"))));

        // Act and Assert
        during(data, "x", input -> {
            Map<?, ?> outer = (Map<?, ?>) input.get("a");
            List<?> inner = (List<?>) outer.get("b");
            assertThrows(UnsupportedOperationException.class, outer::clear);
            assertThrows(UnsupportedOperationException.class, inner::clear);
            assertThrows(UnsupportedOperationException.class,
                    ((Map<?, ?>) inner.get(0))::clear);
        });
    }

    /** Runs the asking rule under the rule key and returns what it read at each call. */
    private static List<String> ask(Map<String, Object> data, String ruleKey, String... paths) {
        Asking rule = new Asking(paths);
        run(data, rules(ruleKey, rule));
        return rule.seen;
    }

    private static void during(Map<String, Object> data, String ruleKey,
            Consumer<InputValues> action) {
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

    /** Implicit rule that records presence and value for each path it asks. */
    private static final class Asking implements FieldAwareRule {

        private final List<String> seen = new ArrayList<>();
        private final Consumer<InputValues> action;

        Asking(String... paths) {
            this.action = input -> {
                for (String path : paths) {
                    seen.add(input.has(path) + ":" + input.get(path));
                }
            };
        }

        Asking(Consumer<InputValues> action) {
            this.action = action;
        }

        @Override
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            action.accept(input);
        }

        @Override
        public String ruleName() {
            return "asking";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }
}

// --- about start ---
// desc: Tests how errors are looked up by rule name and field path, including wildcard paths.
// outline: ErrorLookupTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ErrorLookupTest {

    private static final Factory FACTORY = new ReferenceFactory();

    private static ValidationErrors errorsFor(
            Map<String, Object> data, String key, ValidationRule... rules) {
        Map<String, List<ValidationRule>> ruleMap = new LinkedHashMap<>();
        ruleMap.put(key, Arrays.asList(rules));
        return FACTORY.make(data, ruleMap).errors();
    }

    private static ValidationErrors requiredThenMaxErrors() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "");
        return errorsFor(
                data,
                "name",
                new SampleRules.Failing("required", "is required"),
                new SampleRules.Failing("max", "is too long"));
    }

    private static Map<String, Object> tagsData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", Arrays.<Object>asList("ok", 5));
        return data;
    }

    private static Map<String, Object> mapData() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("k1", 5);
        inner.put("k2", "ok");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("m", inner);
        return data;
    }

    @Test
    void ruleLookupReturnsTheErrorOfThatRule() {
        // Arrange
        ValidationErrors errors = requiredThenMaxErrors();

        // Act
        ValidationError max = errors.field("name").rule("max").get();

        // Assert
        assertEquals("is too long", max.message());
    }

    @Test
    void rulesListsRuleNamesInTheOrderTheyFailed() {
        // Arrange
        ValidationErrors errors = requiredThenMaxErrors();

        // Act
        List<String> rules = errors.field("name").rules();

        // Assert
        assertEquals(Arrays.asList("required", "max"), rules);
    }

    @Test
    void ruleLookupOfUnknownNameIsEmpty() {
        // Arrange
        ValidationErrors errors = requiredThenMaxErrors();

        // Act
        boolean isPresent = errors.field("name").rule("zzz").isPresent();

        // Assert
        assertFalse(isPresent);
    }

    @Test
    void wildcardFailureIsRecordedUnderTheConcreteItemPath() {
        // Arrange
        ValidationErrors errors = errorsFor(tagsData(), "tags.*", new SampleRules.TextOnly());

        // Act
        List<ValidationError> list = errors.field("tags.1").all();

        // Assert
        assertEquals(1, list.size());
    }

    @Test
    void wildcardErrorCarriesTheRawItemAsInput() {
        // Arrange
        ValidationErrors errors = errorsFor(tagsData(), "tags.*", new SampleRules.TextOnly());

        // Act
        Object input = errors.field("tags.1").first().get().input();

        // Assert
        assertEquals(Integer.valueOf(5), input);
    }

    @Test
    void wildcardErrorKeepsTheRuleInstanceThatFailed() {
        // Arrange
        ValidationRule rule = new SampleRules.TextOnly();
        ValidationErrors errors = errorsFor(tagsData(), "tags.*", rule);

        // Act
        ValidationRule found = errors.field("tags.1").first().get().rule();

        // Assert
        assertSame(rule, found);
    }

    @Test
    void wildcardErrorCarriesTheRuleMessage() {
        // Arrange
        ValidationErrors errors = errorsFor(tagsData(), "tags.*", new SampleRules.TextOnly());

        // Act
        String message = errors.field("tags.1").first().get().message();

        // Assert
        assertEquals("The tags.1 field must be text.", message);
    }

    @Test
    void wildcardPassingItemHasNoErrors() {
        // Arrange
        ValidationErrors errors = errorsFor(tagsData(), "tags.*", new SampleRules.TextOnly());

        // Act
        List<ValidationError> list = errors.field("tags.0").all();

        // Assert
        assertTrue(list.isEmpty());
    }

    @Test
    void implicitRuleOnMissingAttributeRecordsNullInput() {
        // Arrange
        ValidationErrors errors =
                errorsFor(new LinkedHashMap<String, Object>(), "x", new SampleRules.Required());

        // Act
        Object input = errors.field("x").first().get().input();

        // Assert
        assertNull(input);
    }

    @Test
    void wildcardOverEmptyListRunsNoRule() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", Collections.emptyList());
        SampleRules.Counting counting = new SampleRules.Counting();

        // Act
        errorsFor(data, "tags.*", counting);

        // Assert
        assertEquals(0, counting.calls());
    }

    @Test
    void starOverMapValuesExpandsEachValue() {
        // Arrange
        ValidationErrors errors = errorsFor(mapData(), "m.*", new SampleRules.TextOnly());

        // Act
        Object input = errors.field("m.k1").first().get().input();

        // Assert
        assertEquals(Integer.valueOf(5), input);
    }

    @Test
    void starOverMapValuesLeavesPassingValueWithoutError() {
        // Arrange
        ValidationErrors errors = errorsFor(mapData(), "m.*", new SampleRules.TextOnly());

        // Act
        List<ValidationError> list = errors.field("m.k2").all();

        // Assert
        assertTrue(list.isEmpty());
    }

    @Test
    void starOverMapValuesGivesTheRuleTheConcretePaths() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();

        // Act
        errorsFor(mapData(), "m.*", counting);

        // Assert
        assertEquals(Arrays.asList("m.k1", "m.k2"), counting.attributes());
    }

    @Test
    void starOverMoreThanTenItemsExpandsEveryItemInListOrder() {
        // Arrange
        List<Object> items = new java.util.ArrayList<>();
        for (int index = 0; index < 12; index++) {
            items.add("v" + index);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", items);
        SampleRules.Counting counting = new SampleRules.Counting();

        // Act
        errorsFor(data, "tags.*", counting);

        // Assert
        assertEquals(12, counting.calls());
        assertEquals("tags.10", counting.attributes().get(10));
        assertEquals("tags.11", counting.attributes().get(11));
    }

    @Test
    void nonContainerItemUnderItemsStarCountsAsMissing() {
        // Arrange
        Map<String, Object> first = new LinkedHashMap<>();
        first.put("x", "ok");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", Arrays.<Object>asList(first, "plain-text"));
        SampleRules.Counting counting = new SampleRules.Counting();

        // Act
        errorsFor(data, "items.*.x", counting);

        // Assert
        assertEquals(Arrays.asList("items.0.x"), counting.attributes());
    }
}

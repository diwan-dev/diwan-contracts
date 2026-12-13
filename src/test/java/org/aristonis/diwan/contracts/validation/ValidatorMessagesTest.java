// --- about start ---
// desc: Tests that Validator.getMessageBag mirrors errors(): same keys, order and messages.
// outline: ValidatorMessagesTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ValidatorMessagesTest {

    private static final String SECRET = "secret-value-42";

    private static Validator failingOnCThenA() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("c", SECRET);
        data.put("a", SECRET);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("c", Arrays.<ValidationRule>asList(
                new SampleRules.Failing("first", "c is bad")));
        rules.put("a", Arrays.<ValidationRule>asList(
                new SampleRules.Failing("first", "a is bad")));
        return new ReferenceFactory().make(data, rules);
    }

    private static Validator failingTwiceOnName() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", SECRET);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("name", Arrays.<ValidationRule>asList(
                new SampleRules.Failing("one", "first problem"),
                new SampleRules.Failing("two", "second problem")));
        return new ReferenceFactory().make(data, rules);
    }

    private static List<String> messagesOf(ValidationErrors errors, String field) {
        List<String> messages = new ArrayList<>();
        for (ValidationError error : errors.field(field).all()) {
            messages.add(error.message());
        }
        return messages;
    }

    @Test
    void bagMessagesForFieldCEqualErrorsMessagesInOrder() {
        // Arrange
        Validator validator = failingOnCThenA();

        // Act
        List<String> bagMessages = validator.getMessageBag().get("c");

        // Assert
        assertEquals(messagesOf(validator.errors(), "c"), bagMessages);
    }

    @Test
    void bagMessagesForFieldAEqualErrorsMessagesInOrder() {
        // Arrange
        Validator validator = failingOnCThenA();

        // Act
        List<String> bagMessages = validator.getMessageBag().get("a");

        // Assert
        assertEquals(messagesOf(validator.errors(), "a"), bagMessages);
    }

    @Test
    void bagKeysEqualErrorFieldsInOrder() {
        // Arrange
        Validator validator = failingOnCThenA();

        // Act
        List<String> keys = new ArrayList<>(validator.getMessageBag().keys());

        // Assert
        assertEquals(new ArrayList<>(validator.errors().fields()), keys);
    }

    @Test
    void bagKeysListCBeforeA() {
        // Arrange
        Validator validator = failingOnCThenA();

        // Act
        List<String> keys = new ArrayList<>(validator.getMessageBag().keys());

        // Assert
        assertEquals(Arrays.asList("c", "a"), keys);
    }

    @Test
    void fieldWithTwoErrorsKeepsBothMessagesInOrderInBag() {
        // Arrange
        Validator validator = failingTwiceOnName();

        // Act
        List<String> bagMessages = validator.getMessageBag().get("name");

        // Assert
        assertEquals(Arrays.asList("first problem", "second problem"), bagMessages);
    }

    @Test
    void passingValidatorGivesEmptyBag() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "ok");
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("name", Arrays.<ValidationRule>asList(new SampleRules.Never()));
        Validator validator = new ReferenceFactory().make(data, rules);

        // Act
        boolean isEmpty = validator.getMessageBag().isEmpty();

        // Assert
        assertTrue(isEmpty);
    }

    @Test
    void passingValidatorBagHasNoKeys() {
        // Arrange
        Validator validator = new ReferenceFactory().make(
                Collections.<String, Object>emptyMap(),
                Collections.<String, List<ValidationRule>>emptyMap());

        // Act
        boolean hasNoKeys = validator.getMessageBag().keys().isEmpty();

        // Assert
        assertTrue(hasNoKeys);
    }

    @Test
    void messageKeyIsSplitAtTheLastDotSoADottedFieldIsMatched() {
        // Arrange
        Map<String, Object> city = new LinkedHashMap<>();
        city.put("city", SECRET);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("address", city);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("address.city", Arrays.<ValidationRule>asList(
                new SampleRules.Failing("max", "default text")));
        Map<String, String> messages = new LinkedHashMap<>();
        messages.put("address.city.max", "custom text");
        Validator validator = new ReferenceFactory().make(
                data, rules, messages, Collections.<String, String>emptyMap());

        // Act
        String message = validator.errors().field("address.city").first().get().message();

        // Assert
        assertEquals("custom text", message);
    }
}

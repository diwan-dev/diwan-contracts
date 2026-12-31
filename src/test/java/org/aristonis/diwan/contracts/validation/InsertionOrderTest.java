// --- about start ---
// desc: Tests that errors, failed rules and message bags keep the order they were recorded in.
// outline: InsertionOrderTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.junit.jupiter.api.Test;

class InsertionOrderTest {

    private static final String SECRET = "secret-value-42";
    private static final List<String> CAB = Arrays.asList("c", "a", "b");

    private static Validator failingValidatorForCab() {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        for (String field : CAB) {
            data.put(field, SECRET);
            rules.put(field, Arrays.<ValidationRule>asList(
                    new SampleRules.Failing("always", "failed")));
        }
        return new ReferenceFactory().make(data, rules);
    }

    private static InMemoryMessageBag bagForCab() {
        InMemoryMessageBag bag = new InMemoryMessageBag();
        for (String key : CAB) {
            bag.add(key, "message " + key);
        }
        return bag;
    }

    @Test
    void errorsFieldsKeepRecordedOrder() {
        // Arrange
        Validator validator = failingValidatorForCab();

        // Act
        List<String> fields = new ArrayList<>(validator.errors().fields());

        // Assert
        assertEquals(CAB, fields);
    }

    @Test
    void errorsToMapKeysKeepRecordedOrder() {
        // Arrange
        Validator validator = failingValidatorForCab();

        // Act
        List<String> keys = new ArrayList<>(validator.errors().toMap().keySet());

        // Assert
        assertEquals(CAB, keys);
    }

    @Test
    void failedKeysKeepRecordedOrder() {
        // Arrange
        Validator validator = failingValidatorForCab();

        // Act
        List<String> keys = new ArrayList<>(validator.failed().keySet());

        // Assert
        assertEquals(CAB, keys);
    }

    @Test
    void errorsAllListsFieldsInRecordedOrder() {
        // Arrange
        Validator validator = failingValidatorForCab();

        // Act
        List<String> fields = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            fields.add(error.field());
        }

        // Assert
        assertEquals(CAB, fields);
    }

    @Test
    void messageBagKeysKeepRecordedOrder() {
        // Arrange
        Validator validator = failingValidatorForCab();

        // Act
        List<String> keys = new ArrayList<>(validator.getMessageBag().keys());

        // Assert
        assertEquals(CAB, keys);
    }

    @Test
    void bagKeysKeepAddedOrder() {
        // Arrange
        InMemoryMessageBag bag = bagForCab();

        // Act
        List<String> keys = new ArrayList<>(bag.keys());

        // Assert
        assertEquals(CAB, keys);
    }

    @Test
    void bagAllKeepsAddedOrder() {
        // Arrange
        InMemoryMessageBag bag = bagForCab();

        // Act
        List<String> all = bag.all();

        // Assert
        assertEquals(Arrays.asList("message c", "message a", "message b"), all);
    }

    @Test
    void bagMatchingStarKeepsAddedOrder() {
        // Arrange
        InMemoryMessageBag bag = bagForCab();

        // Act
        List<String> keys = new ArrayList<>(bag.matching("*").keySet());

        // Assert
        assertEquals(CAB, keys);
    }
}

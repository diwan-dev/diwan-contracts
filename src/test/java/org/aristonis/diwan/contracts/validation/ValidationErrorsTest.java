// --- about start ---
// desc: Tests the ValidationErrors contract: field order, per-field views, counts, emptiness.
// outline: ValidationErrorsTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidationErrorsTest {

    private static final String SECRET = "secret-value-42";

    private static ValidationError error(String field, ValidationRule rule) {
        return new ReferenceError(field, SECRET, "failed", rule);
    }

    private static ValidationErrors errorsForCab() {
        ValidationRule rule = new SampleRules.Required();
        return ReferenceErrors.of(Arrays.asList(
                error("c", rule), error("a", rule), error("b", rule)));
    }

    private static ValidationErrors errorsForNameOnly() {
        return ReferenceErrors.of(Arrays.asList(error("name", new SampleRules.Required())));
    }

    private static ValidationErrors errorsForAAndB() {
        ValidationRule rule = new SampleRules.Required();
        return ReferenceErrors.of(Arrays.asList(
                error("a", rule), error("b", rule), error("a", rule)));
    }

    @Test
    void fieldsListFieldsInRecordedOrder() {
        // Arrange
        ValidationErrors errors = errorsForCab();

        // Act
        List<String> fields = new ArrayList<>(errors.fields());

        // Assert
        assertEquals(Arrays.asList("c", "a", "b"), fields);
    }

    @Test
    void toMapKeysListFieldsInRecordedOrder() {
        // Arrange
        ValidationErrors errors = errorsForCab();

        // Act
        List<String> keys = new ArrayList<>(errors.toMap().keySet());

        // Assert
        assertEquals(Arrays.asList("c", "a", "b"), keys);
    }

    @Test
    void fieldWithNoErrorsHasEmptyAll() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        FieldErrors age = errors.field("age");

        // Assert
        assertTrue(age.all().isEmpty());
    }

    @Test
    void fieldWithNoErrorsHasEmptyRules() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        FieldErrors age = errors.field("age");

        // Assert
        assertTrue(age.rules().isEmpty());
    }

    @Test
    void fieldWithNoErrorsHasEmptyFirst() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        FieldErrors age = errors.field("age");

        // Assert
        assertFalse(age.first().isPresent());
    }

    @Test
    void fieldWithNoErrorsHasEmptyRuleLookup() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        FieldErrors age = errors.field("age");

        // Assert
        assertFalse(age.rule("x").isPresent());
    }

    @Test
    void hasIsFalseForFieldWithNoErrors() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        boolean hasAge = errors.has("age");

        // Assert
        assertFalse(hasAge);
    }

    @Test
    void countIsTotalOfAllErrors() {
        // Arrange
        ValidationErrors errors = errorsForAAndB();

        // Act
        int count = errors.count();

        // Assert
        assertEquals(3, count);
    }

    @Test
    void fieldsCountDistinctFieldsOnly() {
        // Arrange
        ValidationErrors errors = errorsForAAndB();

        // Act
        int fieldCount = errors.fields().size();

        // Assert
        assertEquals(2, fieldCount);
    }

    @Test
    void emptyResultIsEmpty() {
        // Arrange
        ValidationErrors errors = ReferenceErrors.empty();

        // Act
        boolean isEmpty = errors.isEmpty();

        // Assert
        assertTrue(isEmpty);
    }

    @Test
    void resultWithErrorsIsNotEmpty() {
        // Arrange
        ValidationErrors errors = errorsForNameOnly();

        // Act
        boolean isEmpty = errors.isEmpty();

        // Assert
        assertFalse(isEmpty);
    }

    @Test
    void allListsErrorsInFieldOrderThenRecordOrder() {
        // Arrange
        ValidationRule rule = new SampleRules.Required();
        ValidationError a1 = error("a", rule);
        ValidationError b1 = error("b", rule);
        ValidationError a2 = error("a", rule);
        ValidationErrors errors = ReferenceErrors.of(Arrays.asList(a1, b1, a2));

        // Act
        List<ValidationError> all = errors.all();

        // Assert
        assertEquals(3, all.size());
        assertSame(a1, all.get(0));
        assertSame(a2, all.get(1));
        assertSame(b1, all.get(2));
    }
}

// --- about start ---
// desc: Tests that ErrorsSnapshot rejects a hostile source with a documented, value-free
// exception.
// outline: ErrorsSnapshotTest, MapErrors, StubError, StubRule
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.junit.jupiter.api.Test;

class ErrorsSnapshotTest {

    private static final String SECRET = "secret-value-42";
    private static final String INVALID = "validation error";

    private static ValidationErrors source(String key, ValidationError... errors) {
        Map<String, List<ValidationError>> map = new LinkedHashMap<>();
        map.put(key, new ArrayList<>(Arrays.asList(errors)));
        return new MapErrors(map);
    }

    private static ValidationError error(String field, String message, ValidationRule rule) {
        return new StubError(field, message, rule);
    }

    private static ValidationRule rule(String name) {
        return new StubRule(name);
    }

    private static void assertValueFree(Throwable thrown) {
        assertFalse(String.valueOf(thrown.getMessage()).contains(SECRET));
    }

    @Test
    void nullSourceThrowsNullPointer() {
        // Arrange
        ValidationErrors missing = null;

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(missing));

        // Assert
        assertValueFree(thrown);
    }

    @Test
    void nullMapThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = new MapErrors(null);

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullKeyThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source(null, error(SECRET, "m", rule("required")));

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullListThrowsNullPointerWithConstantMessage() {
        // Arrange
        Map<String, List<ValidationError>> map = new LinkedHashMap<>();
        map.put("name", null);
        ValidationErrors hostile = new MapErrors(map);

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullErrorThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", (ValidationError) null);

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullFieldThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", error(null, SECRET, rule("required")));

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullMessageThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", error("name", null, rule("required")));

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullRuleThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", error("name", SECRET, null));

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullRuleNameThrowsIllegalArgumentWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", error("name", SECRET, rule(null)));

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void emptyRuleNameThrowsIllegalArgumentWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name", error("name", SECRET, rule("")));

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void keyDifferingFromFieldThrowsIllegalArgumentWithoutTheValue() {
        // Arrange
        ValidationErrors hostile = source("name", error(SECRET, SECRET, rule("required")));

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
        assertValueFree(thrown);
    }

    @Test
    void emptyListThrowsIllegalArgumentWithConstantMessage() {
        // Arrange
        ValidationErrors hostile = source("name");

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> ErrorsSnapshot.of(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void wellFormedSourceIsCopied() {
        // Arrange
        ValidationErrors valid = source("name", error("name", "required", rule("required")));

        // Act
        ValidationErrors copy = ErrorsSnapshot.of(valid);

        // Assert
        assertEquals(1, copy.count());
        assertEquals("name", copy.all().get(0).field());
    }

    private static class MapErrors implements ValidationErrors {

        private final Map<String, List<ValidationError>> map;

        MapErrors(Map<String, List<ValidationError>> map) {
            this.map = map;
        }

        @Override
        public FieldErrors field(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean has(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Set<String> fields() {
            return map == null ? Collections.<String>emptySet() : map.keySet();
        }

        @Override
        public List<ValidationError> all() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isEmpty() {
            return map == null || map.isEmpty();
        }

        @Override
        public int count() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, List<ValidationError>> toMap() {
            return map;
        }
    }

    private static final class StubError implements ValidationError {

        private final String field;
        private final String message;
        private final ValidationRule rule;

        StubError(String field, String message, ValidationRule rule) {
            this.field = field;
            this.message = message;
            this.rule = rule;
        }

        @Override
        public String field() {
            return field;
        }

        @Override
        public Object input() {
            return SECRET;
        }

        @Override
        public String message() {
            return message;
        }

        @Override
        public ValidationRule rule() {
            return rule;
        }
    }

    private static final class StubRule implements ValidationRule {

        private final String name;

        StubRule(String name) {
            this.name = name;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            // a stub: never validates
        }

        @Override
        public String ruleName() {
            return name;
        }
    }
}

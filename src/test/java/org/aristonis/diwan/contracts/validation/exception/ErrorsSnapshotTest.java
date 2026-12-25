// --- about start ---
// desc: Tests that ErrorsSnapshot copies each error into a frozen one and rejects a hostile
//   source with a documented, value-free exception.
// outline: ErrorsSnapshotTest, MapErrors, StubError, KeyedError, FirstReadEntry, StubRule
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    private static Map<String, String> threeParameters() {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("mid", "3");
        parameters.put("alpha", "2");
        parameters.put("zeta", "1");
        return parameters;
    }

    private static List<Map.Entry<String, String>> threeEntries() {
        return List.of(Map.entry("mid", "3"), Map.entry("alpha", "2"), Map.entry("zeta", "1"));
    }

    private static ValidationError keyed(
            Optional<String> messageKey, Map<String, String> parameters, String ruleKey) {
        return new KeyedError(messageKey, parameters, ruleKey);
    }

    private static ValidationError copyOfOne(ValidationError error) {
        return ErrorsSnapshot.of(source(error.field(), error)).all().get(0);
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

    @Test
    void copyKeepsMessageKeyParameterOrderAndRuleKey() {
        // Arrange
        ValidationError error = keyed(Optional.of("max.text"), threeParameters(), "tags.*");

        // Act
        ValidationError copy = copyOfOne(error);

        // Assert
        assertEquals(Optional.of("max.text"), copy.messageKey());
        assertEquals(threeEntries(), List.copyOf(copy.parameters().entrySet()));
        assertEquals("tags.*", copy.ruleKey());
    }

    // A second order: a map that sorts or hashes its names can match one order by chance.
    @Test
    void copyKeepsASecondParameterOrder() {
        // Arrange
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("alpha", "2");
        parameters.put("zeta", "1");
        parameters.put("mid", "3");

        // Act
        ValidationError copy =
                copyOfOne(keyed(Optional.of("max.text"), parameters, "tags.*"));

        // Assert
        assertEquals(List.of(Map.entry("alpha", "2"), Map.entry("zeta", "1"),
                Map.entry("mid", "3")), List.copyOf(copy.parameters().entrySet()));
    }

    @Test
    void copyOfAnErrorWithoutAKeyHasNoneAndTheFieldAsRuleKey() {
        // Arrange
        ValidationError error = error("name", "required", rule("required"));

        // Act
        ValidationError copy = copyOfOne(error);

        // Assert
        assertEquals(Optional.empty(), copy.messageKey());
        assertTrue(copy.parameters().isEmpty());
        assertThrows(UnsupportedOperationException.class,
                () -> copy.parameters().put("extra", "4"));
        assertEquals("name", copy.ruleKey());
    }

    @Test
    void parametersAreReadFromTheSourceMapOnce() {
        // Arrange
        Map<String, String> readOnce = new AbstractMap<String, String>() {
            private final Set<Map.Entry<String, String>> entries = new LinkedHashSet<>(
                    Collections.singletonList(new FirstReadEntry("max", "3")));

            @Override
            public Set<Map.Entry<String, String>> entrySet() {
                return entries;
            }
        };
        ValidationError error = keyed(Optional.of("max.text"), readOnce, "tags.*");

        // Act
        ValidationError copy = copyOfOne(error);

        // Assert
        assertEquals(List.of(Map.entry("max", "3")), List.copyOf(copy.parameters().entrySet()));
    }

    @Test
    void laterChangeOfTheSourceMapDoesNotReachTheCopy() {
        // Arrange
        Map<String, String> parameters = threeParameters();
        ValidationError copy = copyOfOne(keyed(Optional.of("max.text"), parameters, "tags.*"));

        // Act
        parameters.put("zeta", "9");
        parameters.put("extra", "4");
        parameters.remove("alpha");

        // Assert
        assertEquals(threeEntries(), List.copyOf(copy.parameters().entrySet()));
    }

    @Test
    void copiedParametersCannotBeWrittenByAnyPath() {
        // Arrange
        ValidationError copy =
                copyOfOne(keyed(Optional.of("max.text"), threeParameters(), "tags.*"));
        Map<String, String> parameters = copy.parameters();
        Map.Entry<String, String> first = parameters.entrySet().iterator().next();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> parameters.put("extra", "4"));
        assertThrows(UnsupportedOperationException.class, () -> parameters.remove("zeta"));
        assertThrows(UnsupportedOperationException.class, () -> parameters.clear());
        assertThrows(UnsupportedOperationException.class, () -> first.setValue("9"));
        assertThrows(UnsupportedOperationException.class,
                () -> parameters.keySet().remove("zeta"));
        assertThrows(UnsupportedOperationException.class,
                () -> parameters.values().remove("1"));
        assertEquals(threeEntries(), List.copyOf(parameters.entrySet()));
    }

    @Test
    void nullMessageKeyOptionalThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(null, threeParameters(), "tags.*");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullParametersThrowNullPointerWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(Optional.of("max.text"), null, "tags.*");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullParameterNameThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(
                Optional.of("max.text"), Collections.singletonMap(null, SECRET), "tags.*");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullParameterValueThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(
                Optional.of("max.text"), Collections.singletonMap("max", null), "tags.*");

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void nullRuleKeyThrowsNullPointerWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(Optional.of("max.text"), threeParameters(), null);

        // Act
        NullPointerException thrown = assertThrows(NullPointerException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
    }

    @Test
    void emptyMessageKeyThrowsIllegalArgumentWithConstantMessage() {
        // Arrange
        ValidationError hostile = keyed(Optional.of(""), threeParameters(), "tags.*");

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> copyOfOne(hostile));

        // Assert
        assertEquals(INVALID, thrown.getMessage());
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

    private static final class KeyedError implements ValidationError {

        private final Optional<String> messageKey;
        private final Map<String, String> parameters;
        private final String ruleKey;

        KeyedError(Optional<String> messageKey, Map<String, String> parameters, String ruleKey) {
            this.messageKey = messageKey;
            this.parameters = parameters;
            this.ruleKey = ruleKey;
        }

        @Override
        public String field() {
            return "tags.1";
        }

        @Override
        public Object input() {
            return SECRET;
        }

        @Override
        public String message() {
            return "invalid";
        }

        @Override
        public ValidationRule rule() {
            return new StubRule("max");
        }

        @Override
        public Optional<String> messageKey() {
            return messageKey;
        }

        @Override
        public Map<String, String> parameters() {
            return parameters;
        }

        @Override
        public String ruleKey() {
            return ruleKey;
        }
    }

    /** An entry that gives its value once and null on every later read. */
    private static final class FirstReadEntry extends AbstractMap.SimpleEntry<String, String> {

        private static final long serialVersionUID = 1L;

        private boolean isRead;

        FirstReadEntry(String key, String value) {
            super(key, value);
        }

        @Override
        public String getValue() {
            if (isRead) {
                return null;
            }
            isRead = true;
            return super.getValue();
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

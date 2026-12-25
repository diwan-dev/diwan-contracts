// --- about start ---
// desc: Package-private frozen copy of any ValidationErrors, made for the failed exception, so a
//   hostile source cannot change it.
// outline: ErrorsSnapshot, of, empty, Errors, Field, Item
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * Builds immutable copies of {@link ValidationErrors}.
 *
 * <p>The copy reads the source only through its public methods, once, and keeps nothing the
 * source returned except the {@code input} and {@code rule} objects by reference. A source
 * that returns live lists therefore cannot change the copy later.
 *
 * <p>This is the only package-private helper; it lives in main because the exception must own a
 * frozen copy.
 *
 * <p>Thread safety: immutable and thread-safe; the copies are safe to share between threads.
 */
final class ErrorsSnapshot {

    private static final String INVALID = "validation error";

    private static final ValidationErrors EMPTY = new Errors(
            Collections.<String, List<ValidationError>>emptyMap());

    private ErrorsSnapshot() {
    }

    /**
     * Returns a frozen copy of the given errors.
     *
     * @param source the errors to copy
     * @return {@code source} itself when it already is a snapshot, otherwise a new copy; never null
     * @throws NullPointerException when {@code source}, its map, a list, an error, or a field,
     *     message, rule, message key result, parameters map, parameter name, parameter value or
     *     rule key of an error is null
     * @throws IllegalArgumentException when a rule name or a message key is empty, a map key
     *     differs from the field of its error, or a field has an empty list; the message never
     *     holds a value
     */
    static ValidationErrors of(ValidationErrors source) {
        Objects.requireNonNull(source, "source");
        if (source instanceof Errors) {
            return source;
        }
        Map<String, List<ValidationError>> copy = new LinkedHashMap<>();
        Map<String, List<ValidationError>> sourceMap = Objects.requireNonNull(source.toMap(), INVALID);
        for (Map.Entry<String, List<ValidationError>> entry : sourceMap.entrySet()) {
            Objects.requireNonNull(entry.getKey(), INVALID);
            List<ValidationError> sourceList = Objects.requireNonNull(entry.getValue(), INVALID);
            if (sourceList.isEmpty()) {
                throw new IllegalArgumentException(INVALID);
            }
            List<ValidationError> items = new ArrayList<>();
            for (ValidationError error : sourceList) {
                Item item = new Item(Objects.requireNonNull(error, INVALID));
                if (!item.field().equals(entry.getKey())) {
                    throw new IllegalArgumentException(INVALID);
                }
                items.add(item);
            }
            copy.put(entry.getKey(), Collections.unmodifiableList(items));
        }
        return new Errors(Collections.unmodifiableMap(copy));
    }

    /**
     * Returns the shared empty errors.
     *
     * @return the empty errors; never null
     */
    static ValidationErrors empty() {
        return EMPTY;
    }

    private static final class Errors implements ValidationErrors {
        private final Map<String, List<ValidationError>> byField;

        Errors(Map<String, List<ValidationError>> byField) {
            this.byField = byField;
        }

        @Override
        public FieldErrors field(String name) {
            List<ValidationError> list = byField.get(name);
            return new Field(list == null ? Collections.<ValidationError>emptyList() : list);
        }

        @Override
        public boolean has(String name) {
            return byField.containsKey(name);
        }

        @Override
        public Set<String> fields() {
            return byField.keySet();
        }

        @Override
        public List<ValidationError> all() {
            List<ValidationError> flat = new ArrayList<>();
            for (List<ValidationError> list : byField.values()) {
                flat.addAll(list);
            }
            return Collections.unmodifiableList(flat);
        }

        @Override
        public boolean isEmpty() {
            return byField.isEmpty();
        }

        @Override
        public int count() {
            int total = 0;
            for (List<ValidationError> list : byField.values()) {
                total += list.size();
            }
            return total;
        }

        @Override
        public Map<String, List<ValidationError>> toMap() {
            return byField;
        }

        @Override
        public String toString() {
            return "ValidationErrors{fields=" + byField.size() + ", errors=" + count() + "}";
        }
    }

    private static final class Field implements FieldErrors {
        private final List<ValidationError> errors;

        Field(List<ValidationError> errors) {
            this.errors = errors;
        }

        @Override
        public Optional<ValidationError> rule(String ruleName) {
            for (ValidationError error : errors) {
                if (error.rule().ruleName().equals(ruleName)) {
                    return Optional.of(error);
                }
            }
            return Optional.empty();
        }

        @Override
        public List<String> rules() {
            Set<String> names = new LinkedHashSet<>();
            for (ValidationError error : errors) {
                names.add(error.rule().ruleName());
            }
            return Collections.unmodifiableList(new ArrayList<>(names));
        }

        @Override
        public Optional<ValidationError> first() {
            return errors.isEmpty() ? Optional.<ValidationError>empty() : Optional.of(errors.get(0));
        }

        @Override
        public List<ValidationError> all() {
            return errors;
        }

        @Override
        public String toString() {
            return "FieldErrors{errors=" + errors.size() + "}";
        }
    }

    private static final class Item implements ValidationError {
        private final String field;
        private final Object input;
        private final String message;
        private final ValidationRule rule;
        private final Optional<String> messageKey;
        private final Map<String, String> parameters;
        private final String ruleKey;

        Item(ValidationError source) {
            this.field = source.field();
            this.input = source.input();
            this.message = source.message();
            this.rule = source.rule();
            this.messageKey = Objects.requireNonNull(source.messageKey(), INVALID);
            this.parameters = frozen(Objects.requireNonNull(source.parameters(), INVALID));
            this.ruleKey = source.ruleKey();
            if (field == null || message == null || rule == null || ruleKey == null) {
                throw new NullPointerException(INVALID);
            }
            String ruleName = rule.ruleName();
            if (ruleName == null || ruleName.isEmpty()) {
                throw new IllegalArgumentException(INVALID);
            }
            if (messageKey.isPresent() && messageKey.get().isEmpty()) {
                throw new IllegalArgumentException(INVALID);
            }
        }

        // The source map is read once and the copy is checked, so a map that answers differently
        // on a second read cannot slip a null in. LinkedHashMap keeps the order; Map.copyOf
        // would lose it.
        private static Map<String, String> frozen(Map<String, String> source) {
            Map<String, String> copy = new LinkedHashMap<>(source);
            for (Map.Entry<String, String> parameter : copy.entrySet()) {
                Objects.requireNonNull(parameter.getKey(), INVALID);
                Objects.requireNonNull(parameter.getValue(), INVALID);
            }
            return Collections.unmodifiableMap(copy);
        }

        @Override
        public String field() {
            return field;
        }

        @Override
        public Object input() {
            return input;
        }

        @Override
        public String message() {
            return message;
        }

        @Override
        public ValidationRule rule() {
            return rule;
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

        @Override
        public String toString() {
            return "ValidationError{}";
        }
    }
}

// --- about start ---
// desc: Test-only immutable ValidationErrors grouped by field in first-error order, public so
//   the exception tests in other packages can build one.
// outline: ReferenceErrors, of, empty
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The errors of one run in a reference implementation, used only by tests.
 *
 * <p>Thread safety: immutable; safe to share between threads.
 */
public final class ReferenceErrors implements ValidationErrors {

    private final Map<String, List<ValidationError>> byField;
    private final List<ValidationError> all;

    private ReferenceErrors(List<ValidationError> inRecordOrder) {
        Map<String, List<ValidationError>> grouped = new LinkedHashMap<>();
        for (ValidationError error : inRecordOrder) {
            grouped.computeIfAbsent(error.field(), key -> new ArrayList<>()).add(error);
        }
        Map<String, List<ValidationError>> frozen = new LinkedHashMap<>();
        List<ValidationError> fieldOrder = new ArrayList<>();
        for (Map.Entry<String, List<ValidationError>> entry : grouped.entrySet()) {
            frozen.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
            fieldOrder.addAll(entry.getValue());
        }
        this.byField = Collections.unmodifiableMap(frozen);
        this.all = Collections.unmodifiableList(fieldOrder);
    }

    /**
     * Groups the errors by field, in the order each field first failed.
     *
     * @param inRecordOrder the errors in the order they were recorded; copied, never wrapped
     * @return the grouped errors; never null
     */
    public static ReferenceErrors of(List<ValidationError> inRecordOrder) {
        Objects.requireNonNull(inRecordOrder, "inRecordOrder");
        return new ReferenceErrors(inRecordOrder);
    }

    /**
     * Returns a result with no errors.
     *
     * @return an empty result; never null
     */
    public static ReferenceErrors empty() {
        return new ReferenceErrors(new ArrayList<>());
    }

    @Override
    public FieldErrors field(String name) {
        Objects.requireNonNull(name, "name");
        List<ValidationError> errors = byField.get(name);
        return new ReferenceFieldErrors(errors == null ? new ArrayList<>() : errors);
    }

    @Override
    public boolean has(String name) {
        Objects.requireNonNull(name, "name");
        return byField.containsKey(name);
    }

    @Override
    public Set<String> fields() {
        return byField.keySet();
    }

    @Override
    public List<ValidationError> all() {
        return all;
    }

    @Override
    public boolean isEmpty() {
        return all.isEmpty();
    }

    @Override
    public int count() {
        return all.size();
    }

    @Override
    public Map<String, List<ValidationError>> toMap() {
        return byField;
    }

    @Override
    public String toString() {
        return "ReferenceErrors{fields=" + byField.size() + ", errors=" + all.size() + "}";
    }
}

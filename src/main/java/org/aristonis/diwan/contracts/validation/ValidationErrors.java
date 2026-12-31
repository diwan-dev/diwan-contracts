// --- about start ---
// desc: Contract for the validation errors of one run, grouped by field in insertion order.
// outline: ValidationErrors, field, has, fields, all, isEmpty, count
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.support.Arrayable;

/**
 * The errors of one validation run, grouped by field in insertion order.
 *
 * <p>{@link #toMap()} is inherited from {@link Arrayable}: it returns each field path with its
 * errors, as an unmodifiable map of unmodifiable lists in the same order as {@link #fields()}.
 * It is a copy that does not follow later changes of its source.
 *
 * <p>Field paths, and so the keys of {@code toMap()}, are the paths as they appeared in the
 * input. They are not sanitized and may hold user text, even a newline, so a caller escapes
 * them before logging or showing them.
 *
 * <p>Thread safety: an implementation is immutable and safe to share between threads. The rule
 * objects reachable from a result follow the thread rule of their own type.
 *
 * @implSpec
 *     <ol>
 *       <li>An implementation is immutable and builds its collections once at construction,
 *           never wrapping a caller-owned collection.
 *       <li>Every list, set and map returned is unmodifiable and does not follow later
 *           changes of its source.
 *       <li>{@code toString()} prints counts only, never a field name or a value.
 *     </ol>
 */
public interface ValidationErrors extends Arrayable<String, List<ValidationError>> {

    /**
     * Returns the errors of one field.
     *
     * <p>A field with no errors gives an empty {@link FieldErrors}, and {@link #has} is false
     * for it.
     *
     * @param name the field path, as it appeared in the input
     * @return the errors of that field; never null
     */
    FieldErrors field(String name);

    /**
     * Tells whether the field has at least one error.
     *
     * @param name the field path, as it appeared in the input
     * @return true when the field has at least one error
     */
    boolean has(String name);

    /**
     * Returns the fields that have errors.
     *
     * <p>The order is the order of each field's first error.
     *
     * @return an unmodifiable set of field paths in insertion order; never null
     */
    Set<String> fields();

    /**
     * Returns every error of the run.
     *
     * <p>The order is field order, then record order within each field.
     *
     * @return an unmodifiable list of all errors; never null
     */
    List<ValidationError> all();

    /**
     * Tells whether the run recorded no error.
     *
     * @return true when there are no errors
     */
    boolean isEmpty();

    /**
     * Returns the total number of errors, not the number of fields.
     *
     * @return the total error count
     */
    int count();
}

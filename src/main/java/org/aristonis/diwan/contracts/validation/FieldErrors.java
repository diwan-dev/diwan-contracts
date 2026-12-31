// --- about start ---
// desc: Contract for the errors recorded for one field, looked up by rule name.
// outline: FieldErrors, rule, rules, first, all
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.List;
import java.util.Optional;

/**
 * The errors recorded for one field.
 *
 * <p>A field with no errors gives an empty instance: {@link #rule} and {@link #first} are empty
 * and {@link #rules()} and {@link #all()} are empty lists.
 *
 * <p>Thread safety: an implementation is immutable and safe to share between threads. The rule
 * objects reachable from a result follow the thread rule of their own type.
 *
 * @implSpec
 *     <ol>
 *       <li>An implementation is immutable and builds its collections once at construction,
 *           never wrapping a caller-owned collection.
 *       <li>Every list returned is unmodifiable and does not follow later changes of its
 *           source.
 *       <li>{@code toString()} prints counts only, never a field name or a value.
 *     </ol>
 */
public interface FieldErrors {

    /**
     * Returns the first error of the given rule name.
     *
     * <p>The lookup uses {@link ValidationRule#ruleName()} of the failed rule.
     *
     * @param ruleName the rule name to look up, such as {@code required}
     * @return the first error of that rule name, or empty when none was recorded; never null
     */
    Optional<ValidationError> rule(String ruleName);

    /**
     * Returns the distinct rule names that failed, in the order of their first failure.
     *
     * @return an unmodifiable list of distinct rule names; never null
     */
    List<String> rules();

    /**
     * Returns the first error recorded for this field.
     *
     * @return the first recorded error, or empty when the field has none; never null
     */
    Optional<ValidationError> first();

    /**
     * Returns every error of this field in record order.
     *
     * @return an unmodifiable list of the errors; never null
     */
    List<ValidationError> all();
}

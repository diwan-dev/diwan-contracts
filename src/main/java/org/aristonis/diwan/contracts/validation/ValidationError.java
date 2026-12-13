// --- about start ---
// desc: Contract for one recorded validation failure: field path, raw input, message and rule.
// outline: ValidationError, field, input, message, rule
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * One validation failure recorded for one field.
 *
 * <p>The field path is the path as it appeared in the input. It is not sanitized and may hold
 * user text, even a newline, so a caller escapes it before logging or showing it.
 *
 * <p>Thread safety: an implementation is immutable and safe to share between threads. The input
 * is kept by reference, so a mutable input stays mutable and is the caller's to protect. The rule
 * object follows the thread rule of its own type.
 *
 * @implSpec
 *     <ol>
 *       <li>An implementation is immutable and returns the same values on every call.
 *       <li>{@code toString()} never contains {@link #input()}; a result type prints counts
 *           only, never a field name or a value.
 *     </ol>
 */
public interface ValidationError {

    /**
     * Returns the data path of the field that failed.
     *
     * <p>List items keep their keys, for example {@code tags.1}. The path is not sanitized and
     * may hold user text, so a caller escapes it before logging or showing it.
     *
     * @return the data path of the failed field; never null
     */
    String field();

    /**
     * Returns the raw value the user gave for {@link #field()}.
     *
     * <p>The value is {@code null} when the field is missing or present with a null value; the
     * two are not told apart. The value is returned as is and never masked: hiding it is the
     * application's job.
     *
     * @return the raw input value, or null when the field is missing or null
     */
    Object input();

    /**
     * Returns the failure text, exactly as the rule reported it.
     *
     * <p>The text never contains {@link #input()}; an application translates it by
     * {@code rule().ruleName()} and {@code field()}.
     *
     * @return the failure message; never null
     */
    String message();

    /**
     * Returns the rule that failed.
     *
     * <p>Its name is {@code rule().ruleName()}.
     *
     * @return the failed rule object; never null
     */
    ValidationRule rule();
}

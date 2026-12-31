// --- about start ---
// desc: Contract for one recorded validation failure: field path, raw input, message, rule,
//   message key, parameters and rule key.
// outline: ValidationError, field, input, message, rule, messageKey, parameters, ruleKey
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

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
 * <p>An application that wraps an error, for example to mask {@link #input()}, passes
 * {@link #messageKey()}, {@link #parameters()} and {@link #ruleKey()} on. Otherwise their
 * defaults give no key, no parameters and the field.
 *
 * @implSpec
 *     <ol>
 *       <li>An implementation is immutable and returns the same values on every call.
 *       <li>{@code toString()} never contains {@link #input()}; a result type prints counts
 *           only, never a field name or a value.
 *     </ol>
 *     <p>The validator copies the parameters map a rule passes at the {@link Failures} call: it
 *     reads the map once and runs the null checks on its copy. It keeps the order and gives the
 *     copy read-only. A failure reported by {@link Failures#fail(String)} or
 *     {@link Failures#fail(String, String)} has no key and no parameters. The rule key is the key
 *     as the developer wrote it, such as {@code tags.*}, when the failure is recorded under
 *     exactly the path the rule was called for. Otherwise it is the reported field, also for a
 *     child of that path, and for an {@code after} rule it is always the reported field.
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
     * <p>The text never contains {@link #input()}. The application owns the text its user reads
     * and maps {@link #messageKey()} and {@link #parameters()} to it; without a key it falls back
     * to {@code rule().ruleName()} or to this message.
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

    /**
     * Returns the key of the message, when the rule gave one.
     *
     * @implSpec The default implementation returns an empty result. An implementation never
     *     returns null or an empty key.
     * @return the message key, or empty when the failure has none; never null
     */
    default Optional<String> messageKey() {
        return Optional.empty();
    }

    /**
     * Returns the parameters of the message, by name.
     *
     * <p>The map is read-only and iterates in the order the rule gave.
     *
     * @implSpec The default implementation returns an empty map. An implementation returns an
     *     unmodifiable map with no null name or value.
     * @return the parameters, empty when the failure has none; never null
     */
    default Map<String, String> parameters() {
        return Collections.emptyMap();
    }

    /**
     * Returns the rule key the failure belongs to.
     *
     * <p>For an {@code after} rule this is the reported field, while
     * {@link FieldValues#ruleKey()} is an empty text there.
     *
     * @implSpec The default implementation returns {@link #field()}. An implementation returns
     *     the key as written when the failure is under exactly the path the rule was called for,
     *     else the reported field.
     * @return the rule key as written, such as {@code tags.*}, or the reported field; never null
     */
    default String ruleKey() {
        return field();
    }
}

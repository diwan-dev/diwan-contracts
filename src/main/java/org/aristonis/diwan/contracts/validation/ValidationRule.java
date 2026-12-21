// --- about start ---
// desc: Contract for one validation check of one input value, or of its cast value.
// outline: validate, ruleName, implicit
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Checks one input value and reports every way it is invalid.
 *
 * <p>The validator calls {@link #validate} once per field the rule is attached to.
 *
 * <ol>
 *   <li>{@code attribute} is the concrete field path, with dots for nesting and {@code tags.1}
 *       for a list item; it is never null. {@code value} is an {@code Object}: null means the
 *       field is present and null. A field missing from the input reaches only a rule whose
 *       {@link #implicit()} is true, and then with a null value. When the rule list has a
 *       {@link TypeRule}, {@code value} is that rule's cast value at the path; errors still
 *       report the input.
 *   <li>Each rule documents the value types it accepts. A value of another type is a rule
 *       failure reported through {@link Failures}, never a thrown exception.
 *   <li>A call that never calls {@code fail} means the value passed. A rule may call
 *       {@code fail} more than once.
 *   <li>The message passed to {@code fail} is a finished sentence (English by default in the rules
 *       of diwan-validation). It may name the field and never names {@code value} or any part of
 *       it. The validator never changes the text: {@link ValidationError#message()} equals what the
 *       rule gave, so an application translates it by {@link #ruleName()} and field.
 *   <li>{@link #ruleName()} returns the same text on every call, and the text matches
 *       {@code [a-z][a-z0-9_]*}: a lowercase letter first, then lowercase letters, digits and
 *       underscores, with no dot and no colon. It is a declared name such as
 *       {@code required}, never {@code getClass().getName()}, because callers look errors up
 *       by it. The method is not called {@code name()} because a Kotlin enum that
 *       implements this interface cannot declare a method with that name.
 *   <li>A rule that throws, an exception or an {@link Error}, ends the run; see {@link Validator}.
 * </ol>
 *
 * <p>Thread safety: a rule that implements {@link DataAwareRule} or {@link ValidatorAwareRule}
 * holds state and is called by one thread at a time. Any other rule is stateless or immutable and
 * may be shared. A validator may use one rule instance for several fields, so a rule must not
 * keep per-field state across calls.
 */
public interface ValidationRule {

    /**
     * Checks one value and reports each failure to {@code fail}.
     *
     * <p>The method returns normally whether the value passed or not; it signals failure only
     * through {@code fail}.
     *
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param value the field value, or its cast value when the rule list has a {@link TypeRule};
     *     null when the field is present and null, or when it is missing and this rule is implicit
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    void validate(String attribute, Object value, Failures fail);

    /**
     * Returns the declared name of this rule.
     *
     * @implSpec An implementation returns the same text on every call, matching
     *     {@code [a-z][a-z0-9_]*}, such as {@code required}, and never a class name.
     * @return the rule name, such as {@code required}; never null, matching {@code [a-z][a-z0-9_]*}
     */
    String ruleName();

    /**
     * Tells whether the rule also runs when its field is missing from the input.
     *
     * <p>Most rules return false and are skipped for a missing field. A rule such as
     * {@code required} returns true so it can report the absence.
     *
     * @implSpec The default implementation returns false.
     * @return true if the rule must be called for a missing field, with a null value
     */
    default boolean implicit() {
        return false;
    }
}

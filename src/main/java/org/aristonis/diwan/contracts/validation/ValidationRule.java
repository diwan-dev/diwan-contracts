// --- about start ---
// desc: Contract for one validation check of one input value, or of its cast value.
// outline: validate, validateMissing, ruleName, implicit, allowsNull, stopsOnFailure
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Checks one input value and reports every way it is invalid.
 *
 * <p>The validator calls {@link #validate} at most once for each concrete path of each rule list
 * that holds the rule; see {@link Validator} for the order of the run and for the calls it skips.
 * For a missing field, {@link #validateMissing} takes the place of that call. A
 * {@link FieldAwareRule} gets its own two calls, which take the input values, in place of these
 * two.
 *
 * <ol>
 *   <li>{@code attribute} is the concrete field path, with dots for nesting and {@code tags.1}
 *       for a list item; it is never null. {@code value} is an {@code Object}: a null input value
 *       means the field is present and null, except when the default {@link #validateMissing}
 *       makes the call. A field missing from the input reaches only a rule whose
 *       {@link #implicit()} is true; see {@link #validateMissing}. When the rule list has a
 *       {@link TypeRule}, a rule that is not implicit gets that rule's cast value at the path;
 *       errors still report the input. An implicit rule that is not a type rule runs before the
 *       turn of the type rule and gets the input value.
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
 *   <li>Declarations. {@link #implicit()}, {@link #allowsNull()} and {@link #stopsOnFailure()}
 *       describe the rule instead of checking a value. The validator reads the last two before
 *       any rule of a path runs, and they have no meaning on an {@code after} rule. A rule that
 *       wraps another rule forwards all three, and forwards {@link #validateMissing} to the
 *       wrapped rule's {@code validateMissing}. A wrapper that does not forward it turns a
 *       missing field into a null value for the wrapped rule, so a wrapped rule that only
 *       requires the field to be present accepts a missing field. When the wrapped rule is a
 *       {@link FieldAwareRule}, a {@link DataAwareRule} or a {@link CastAwareRule}, the wrapper
 *       implements the same interface and passes the call on.
 * </ol>
 *
 * <p>Thread safety: a rule that implements {@link DataAwareRule} or {@link CastAwareRule}
 * holds state and is called by one thread at a time. Any other rule, a {@link FieldAwareRule}
 * that implements neither included, is stateless or immutable and may be shared. A validator may
 * use one rule instance for several fields, so a rule must not keep per-field state across calls.
 */
public interface ValidationRule {

    /**
     * Checks one value and reports each failure to {@code fail}.
     *
     * <p>The method returns normally whether the value passed or not; it signals failure only
     * through {@code fail}.
     *
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param value the field value, or its cast value when the rule list has a {@link TypeRule}
     *     and this rule is not implicit (an implicit rule that is not a type rule gets the input
     *     value); null when that value is null, or when the default {@link #validateMissing}
     *     makes the call for a missing field
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    void validate(String attribute, Object value, Failures fail);

    /**
     * Checks a field that is missing from the input and reports each failure to {@code fail}.
     *
     * <p>The validator calls this method, and not {@link #validate}, when the field is missing and
     * the rule is implicit and is not a {@link TypeRule}. It calls it where it would have called
     * {@code validate}, so at most once for each concrete path of each rule list that holds the
     * rule. A present field, null or not, always goes to {@code validate}. A rule that is not
     * implicit is not called at all for a missing field, so overriding this method has no effect
     * unless {@link #implicit()} returns true.
     *
     * <p>{@link DataAwareRule#setData} and {@link CastAwareRule#setCasts} are called before this
     * method exactly as before {@code validate}. The {@link Failures} and the {@link CastValues}
     * are valid only during this call. A {@code fail} call here counts as a failure of an
     * implicit rule, which ends the path. A throw ends the run like one from {@code validate}.
     *
     * <p>This method is never called on an {@code after} rule or on a {@code TypeRule}: an
     * implicit type rule still gets {@code cast(attribute, null, fail)} for a missing field. A
     * rule that wraps another rule forwards this method, as the class description says.
     *
     * @implSpec The default implementation calls {@link #validate} with the same attribute, a null
     *     value and the same sink.
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    default void validateMissing(String attribute, Failures fail) {
        validate(attribute, null, fail);
    }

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
     * {@code required} returns true so it can report the absence. An implicit rule that is not a
     * type rule also runs before the other rules of its path, and an implicit rule is still
     * called for a present null that a rule allows. When an implicit rule fails, a type rule
     * included, the remaining rules of that path are skipped.
     *
     * @implSpec The default implementation returns false.
     * @return true if the rule must be called for a missing field, through
     *     {@link #validateMissing}, or through {@link TypeRule#cast} with a null value for a type
     *     rule
     */
    default boolean implicit() {
        return false;
    }

    /**
     * Tells whether a present null at the path of this rule is accepted.
     *
     * <p>When a rule returns true and the input value at its path is present and null, only the
     * implicit rules of that path are called. This covers every rule list that reaches the path,
     * lists added by {@code sometimes} included, whatever the place of the declaring rule. A type
     * rule that is not implicit is not called and the result keeps null. An implicit type rule is
     * called and its cast value is the result. Only a real null counts: empty text, zero, false,
     * an empty list or map, a missing field and a cast that returns null do not.
     *
     * @implSpec The default implementation returns false. An implementation returns the same
     *     value on every call. A wrapper returns the value of the rule it wraps.
     * @return true if a present null reaches only the implicit rules of the path
     */
    default boolean allowsNull() {
        return false;
    }

    /**
     * Tells whether a failure at the path of this rule skips the rules that remain there.
     *
     * <p>When a rule returns true, the first {@code fail} call by any rule running at that path,
     * whatever attribute it reports under, skips the remaining rules of the path in every rule
     * list that reaches it, lists added by {@code sometimes} included, whatever the place of the
     * declaring rule. A failed cast counts as a failure. A failure reported under this path by a
     * rule running at another path does not count, and other paths run.
     *
     * @implSpec The default implementation returns false. An implementation returns the same
     *     value on every call. A wrapper returns the value of the rule it wraps.
     * @return true if a failure at the path skips its remaining rules
     */
    default boolean stopsOnFailure() {
        return false;
    }
}

// --- about start ---
// desc: Contract for a rule that turns the input value into the type the other rules check.
// outline: TypeRule, cast, validate
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Turns the input value of a field into the type the other rules of that field check, for
 * example the text {@code "25"} into the {@link Integer} 25.
 *
 * <p>The validator calls {@link #cast}, never {@link #validate}, on a type rule; {@code validate}
 * exists so a type rule is also a {@link ValidationRule}.
 *
 * <ol>
 *   <li>Cast. {@code cast} returns the value the other rules of the list that are not implicit
 *       receive. The cast
 *       failed when the rule called {@code fail} at least once during {@code cast}, on any
 *       attribute; the return value is then ignored. A null return without a call to
 *       {@code fail} is the cast value: a nullable field.
 *   <li>One per list. A rule list holds at most one type rule; see {@link Factory} and
 *       {@link Validator} for the order of the run and for what a failed cast skips.
 *   <li>Same rules as any rule. The presence rules of {@link ValidationRule#implicit()}, the
 *       {@link ValidationRule#ruleName()} text rules and the finished-sentence message rule of
 *       {@link ValidationRule} apply to a type rule unchanged.
 *   <li>Wrappers. A rule that wraps a type rule, for example to change its message, must itself
 *       implement {@code TypeRule} and return the wrapped cast; otherwise the validator treats
 *       it as a plain rule and does not cast. It forwards {@link ValidationRule#implicit()},
 *       {@link ValidationRule#allowsNull()} and {@link ValidationRule#stopsOnFailure()}.
 *       Accepting null and stopping early need no wrapper: they are these declarations.
 *   <li>Missing field. A cast reached only because the type rule is implicit can only fail the
 *       field; its value is not added to the result.
 *   <li>Cast on demand. A {@link FieldAwareRule} may ask for the cast value of a path with
 *       {@link FieldValues#getCast} or {@link FieldValues#hasCast} before the turn of its type
 *       rule, so {@code cast} is not always called in run order. The validator casts one path of
 *       one rule list at most once per run.
 *   <li>No view. A type rule never gets the {@link FieldValues}, even when it also implements
 *       {@link FieldAwareRule}: it is called through {@code cast} only, so its cast cannot ask
 *       for another cast. A validator may have a type rule of its own that holds other rules and
 *       casts with them. The rules it holds are called as this contract says, so a
 *       {@link FieldAwareRule} among them may read other fields and their casts. Such a
 *       validator refuses two casts that need each other with an exception that ends the run.
 * </ol>
 *
 * <p>Thread safety: as {@link ValidationRule}; a type rule must not keep per-field state across
 * calls.
 *
 * @param <T> the type the cast produces
 */
public interface TypeRule<T> extends ValidationRule {

    /**
     * Turns one input value into the type the other rules check, reporting each failure to
     * {@code fail}.
     *
     * <p>The method returns normally whether the cast worked or not; it signals failure only
     * through {@code fail}.
     *
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param value the input value; null when the field is present and null, or when it is
     *     missing and this rule is implicit
     * @param fail the sink for failure messages, valid only during this call; never null
     * @return the cast value, which may be null for a nullable field; ignored when the cast failed
     */
    T cast(String attribute, Object value, Failures fail);

    /**
     * Casts the value and drops the result, so a type rule is usable as a plain rule.
     *
     * @implSpec The default implementation calls {@link #cast} with the same arguments and
     *     ignores the returned value.
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param value the input value; null when the field is present and null, or when it is
     *     missing and this rule is implicit
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    @Override
    default void validate(String attribute, Object value, Failures fail) {
        cast(attribute, value, fail);
    }
}

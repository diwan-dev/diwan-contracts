// --- about start ---
// desc: Contract for a rule that reads other fields of the input and holds no state.
// outline: FieldAwareRule, validate, validateMissing
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * A validation rule that reads other fields of the input during its call, for example a rule that
 * requires a field only when another field has a certain value.
 *
 * <p>The validator hands the {@link InputValues} to the call itself, so the rule stores nothing
 * and one object may serve many validators and threads. Under a wildcard key the view reads the
 * same item: see {@link InputValues}.
 *
 * <ol>
 *   <li>Calls. The validator calls {@link #validate(String, Object, InputValues, Failures)} where
 *       it would call {@link ValidationRule#validate} and
 *       {@link #validateMissing(String, InputValues, Failures)} where it would call
 *       {@link ValidationRule#validateMissing}. Everything else {@link ValidationRule} and
 *       {@link Validator} say about those calls holds here too. An {@code after} rule may be
 *       field-aware.
 *   <li>Two kinds of value. The {@code value} of the call is the cast value when the rule list
 *       has a {@link TypeRule}, while the view always gives input values, the one of this field
 *       included. A rule that compares cast values implements {@link CastAwareRule}.
 *   <li>The two calls without the view are not used. They throw, so a caller that does not know
 *       this interface never takes a check that could not run for a pass.
 *   <li>Wrapping. A rule that wraps a field-aware rule implements this interface as well and
 *       passes the view on in both calls.
 *   <li>A {@link TypeRule} is never called through this interface.
 * </ol>
 *
 * <p>A rule that needs the cast value of another field implements {@link CastAwareRule}, and may
 * implement both.
 *
 * <p>Thread safety: an implementation is stateless or immutable and may be shared, unless it also
 * implements {@link DataAwareRule} or {@link CastAwareRule}.
 */
public interface FieldAwareRule extends ValidationRule {

    /**
     * Checks one value and reports each failure to {@code fail}.
     *
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param value the value, as for {@link ValidationRule#validate}
     * @param input the view of the input fields, valid only during this call; never null
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    void validate(String attribute, Object value, InputValues input, Failures fail);

    /**
     * Checks a field that is missing from the input and reports each failure to {@code fail}.
     *
     * <p>It is called only when {@link #implicit()} returns true, as
     * {@link ValidationRule#validateMissing} is.
     *
     * @implSpec The default implementation calls
     *     {@link #validate(String, Object, InputValues, Failures)} with a null value and the same
     *     other arguments.
     * @param attribute the concrete field path, with dots for nesting; never null
     * @param input the view of the input fields, valid only during this call; never null
     * @param fail the sink for failure messages, valid only during this call; never null
     */
    default void validateMissing(String attribute, InputValues input, Failures fail) {
        validate(attribute, null, input, fail);
    }

    /**
     * Refuses a call without the view of the input.
     *
     * @implSpec The default implementation always throws. An implementation does not override it.
     * @param attribute the concrete field path
     * @param value the value
     * @param fail the sink for failure messages
     * @throws UnsupportedOperationException always
     */
    @Override
    default void validate(String attribute, Object value, Failures fail) {
        throw new UnsupportedOperationException(
                "The rule " + ruleName() + " needs the input values: call it as a FieldAwareRule");
    }

    /**
     * Refuses a call without the view of the input.
     *
     * @implSpec The default implementation always throws. An implementation does not override it.
     * @param attribute the concrete field path
     * @param fail the sink for failure messages
     * @throws UnsupportedOperationException always
     */
    @Override
    default void validateMissing(String attribute, Failures fail) {
        throw new UnsupportedOperationException(
                "The rule " + ruleName() + " needs the input values: call it as a FieldAwareRule");
    }
}

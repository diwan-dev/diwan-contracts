// --- about start ---
// desc: Contract for a validation rule that reads the cast value of another field.
// outline: CastAwareRule, setCasts
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Marks a validation rule that needs the cast value of another field, for example an end date
 * that must follow a start date.
 *
 * <p>The validator passes a {@link CastValues} view to the rule before each {@code validate} or
 * {@link ValidationRule#validateMissing} call. A rule that also implements {@link DataAwareRule}
 * still gets the input values there. An {@code after} rule may be cast-aware. The validator never
 * calls {@link #setCasts} on a {@link TypeRule}, so a cast cannot ask for another cast.
 *
 * <p>A rule that only needs input values implements {@link FieldAwareRule} instead, which holds
 * no state. A rule may implement both.
 *
 * <p>Thread safety: a rule that implements this interface holds state and is called by one thread
 * at a time. An instance must not be shared between validators.
 */
public interface CastAwareRule {

    /**
     * Gives the rule the cast values for the next rule call.
     *
     * <p>The validator calls this on the same thread as the rule call, {@code validate} or
     * {@link ValidationRule#validateMissing}, and before each one, so one rule instance used on
     * two fields is set twice.
     *
     * @implSpec An implementation uses the view only during the rule call that follows. It
     *     checks the type of each value it gets and reports an unexpected one as a failure,
     *     never as an exception.
     * @param casts the view of the cast values; never null
     */
    void setCasts(CastValues casts);
}

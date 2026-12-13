// --- about start ---
// desc: Contract for a validation rule that receives the validator running it.
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Marks a validation rule that needs the validator running it, for example to add an error.
 *
 * <p>Thread safety: a rule that implements this interface holds state and is called by one thread
 * at a time. An instance must not be shared between validators.
 */
public interface ValidatorAwareRule {

    /**
     * Gives the rule the validator for the next validate call.
     *
     * <p>The validator calls this on the same thread as the validate call and before each one, so
     * one rule instance used on two fields is set twice.
     *
     * @implSpec An implementation must not call {@code fails()} or {@code errors()} on the
     *     validator from inside its validate method while that validator is running it: the run is
     *     not complete yet, and re-entrant calls are undefined.
     * @param validator the validator running the rule; never null
     */
    void setValidator(Validator validator);
}

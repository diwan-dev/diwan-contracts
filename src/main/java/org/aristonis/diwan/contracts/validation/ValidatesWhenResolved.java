// --- about start ---
// desc: Contract for an object that validates its own input when a container resolves it.
// outline: ValidatesWhenResolved, validateResolved
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * An object that checks its own input at the moment a container builds it.
 *
 * <p>Prepare, authorize and passed hooks stay with the implementation; this contract only fixes
 * the outcome of the check.
 *
 * <p>Thread safety: the implementation's; the object is built and resolved by one container
 * thread.
 */
public interface ValidatesWhenResolved {

    /**
     * Validates the input of this object.
     *
     * <p>It returns normally when the input passes.
     *
     * @throws DiwanContractsValidationFailedException if the input fails, with code
     *     {@code VALIDATION_FAILED}
     */
    void validateResolved();
}

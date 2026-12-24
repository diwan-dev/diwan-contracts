// --- about start ---
// desc: The abstract base of the coded errors of the validation area; one subclass per code.
// outline: DiwanContractsValidationException (abstract, protected constructor)
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The base of the errors a validation raises on purpose.
 *
 * <p>Each {@link DiwanContractsErrorCode} of the {@code VALIDATION_} family has its own final
 * subclass in the {@code validation.exception} package:
 * {@code DiwanContractsValidationFailedException},
 * {@code DiwanContractsValidationAlreadyRunException},
 * {@code DiwanContractsValidationVerifierUnavailableException},
 * {@code DiwanContractsValidationRunInProgressException},
 * {@code DiwanContractsValidationTypeRuleDuplicateException} and
 * {@code DiwanContractsValidationRuleMisplacedException}. A client catches this base to cover
 * them all, or a subclass for one code. The constructor is protected and a client never throws the
 * base itself.
 *
 * <p>The message is constant text and the context holds only counts or a rule name, or is empty.
 * No field name and no input value appears in the message, the context or {@code toString()}.
 * No cause is ever attached, because the text of a cause can quote an input value. The wording of
 * a message is not part of the contract: classify an error by {@link #errorCode()}.
 *
 * <p>The base holds no state. The failures of a validation are read from
 * {@code DiwanContractsValidationFailedException.errors()} only; a catch of this base that needs
 * them tests {@code instanceof} on that subclass.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public abstract class DiwanContractsValidationException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error with its code, message and exact context.
     *
     * @param code the error code of this error
     * @param message the message text without the code prefix
     * @param context the values the code declares, keyed by name
     * @throws NullPointerException if {@code code}, {@code message} or {@code context} is
     *     {@code null}, or any context key or value is {@code null}
     * @throws IllegalArgumentException if the context keys differ from {@code code.contextKeys()}
     */
    protected DiwanContractsValidationException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }
}

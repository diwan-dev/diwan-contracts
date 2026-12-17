// --- about start ---
// desc: The error of a verifier that could not reach its source of compromised values.
// outline: DiwanContractsValidationVerifierUnavailableException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when a verifier could not reach its source of compromised values, code
 * {@code VALIDATION_VERIFIER_UNAVAILABLE}.
 *
 * <p>The context is empty and no cause is attached. The message is constant text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationVerifierUnavailableException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a verifier that could not reach its source of compromised values.
     */
    public DiwanContractsValidationVerifierUnavailableException() {
        super(
                DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE,
                "The compromised-value source could not be reached",
                Collections.<String, Object>emptyMap());
    }
}

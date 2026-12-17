// --- about start ---
// desc: The error of a result call made while the validation run is in progress.
// outline: DiwanContractsValidationRunInProgressException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when a result is requested while the validation run is in progress, code
 * {@code VALIDATION_RUN_IN_PROGRESS}.
 *
 * <p>The context is empty and no cause is attached. The message is constant text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationRunInProgressException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a result call made while the validation run is in progress.
     */
    public DiwanContractsValidationRunInProgressException() {
        super(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                "A result was requested while the validation run is in progress",
                Collections.<String, Object>emptyMap());
    }
}

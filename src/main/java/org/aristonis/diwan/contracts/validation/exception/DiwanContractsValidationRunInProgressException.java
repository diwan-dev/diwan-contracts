// --- about start ---
// desc: The error of a result call made while the validation run is in progress.
// outline: DiwanContractsValidationRunInProgressException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when a result is requested while the validation run is in progress, or after a
 * {@link VirtualMachineError} ended the run before it finished, code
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
     * Creates the error for a result call made before the validation run has finished.
     */
    public DiwanContractsValidationRunInProgressException() {
        super(
                DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS,
                "A result was requested before the validation run finished",
                Collections.<String, Object>emptyMap());
    }
}

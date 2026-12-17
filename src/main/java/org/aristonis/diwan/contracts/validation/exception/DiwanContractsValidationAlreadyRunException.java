// --- about start ---
// desc: The error of {@code sometimes} or {@code after} called on a validator that has run.
// outline: DiwanContractsValidationAlreadyRunException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when {@code sometimes} or {@code after} is called on a validator that has
 * already run, code {@code VALIDATION_ALREADY_RUN}.
 *
 * <p>The context is empty and no cause is attached. The message is constant text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationAlreadyRunException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for {@code sometimes} or {@code after} called on a validator that has
     * already run.
     */
    public DiwanContractsValidationAlreadyRunException() {
        super(
                DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                "The validator has already run; add sometimes and after before the first result",
                Collections.<String, Object>emptyMap());
    }
}

// --- about start ---
// desc: The error of adding a rule or an option to a validator that has already run.
// outline: DiwanContractsValidationAlreadyRunException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when {@code sometimes}, {@code after} or {@code stopOnFirstFailure} is called
 * on a validator that has already run, code {@code VALIDATION_ALREADY_RUN}.
 *
 * <p>The context is empty and no cause is attached. The message is constant text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationAlreadyRunException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for {@code sometimes}, {@code after} or {@code stopOnFirstFailure} called
     * on a validator that has already run.
     */
    public DiwanContractsValidationAlreadyRunException() {
        super(
                DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                "The validator has already run; add rules and options before the first result",
                Collections.<String, Object>emptyMap());
    }
}

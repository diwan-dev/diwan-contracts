// --- about start ---
// desc: The error for a floating-point value that is NaN or infinite.
// outline: DiwanContractsJsonNotFiniteException()
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;

/**
 * The error for a floating-point value that is NaN or infinite.
 *
 * <p>Its code is {@code JSON_NOT_FINITE}. The context is empty and the message holds a fixed
 * phrase.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsJsonNotFiniteException
        extends DiwanContractsJsonEncodingException {

    private static final long serialVersionUID = 1L;

    /** Creates the error for a floating-point value that is NaN or infinite. */
    public DiwanContractsJsonNotFiniteException() {
        super(
                DiwanContractsErrorCode.JSON_NOT_FINITE,
                "A floating-point value is NaN or infinite",
                Collections.<String, Object>emptyMap());
    }
}

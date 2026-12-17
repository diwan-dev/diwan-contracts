// --- about start ---
// desc: The error for a string or map key that holds a lone or reversed UTF-16 surrogate.
// outline: DiwanContractsJsonInvalidTextException()
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;

/**
 * The error for a string or map key that holds a lone or reversed UTF-16 surrogate.
 *
 * <p>Its code is {@code JSON_INVALID_TEXT}. The context is empty and the message holds a fixed
 * phrase, never the text.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsJsonInvalidTextException
        extends DiwanContractsJsonEncodingException {

    private static final long serialVersionUID = 1L;

    /** Creates the error for a string or map key with a lone or reversed UTF-16 surrogate. */
    public DiwanContractsJsonInvalidTextException() {
        super(
                DiwanContractsErrorCode.JSON_INVALID_TEXT,
                "A string holds a lone or reversed UTF-16 surrogate",
                Collections.<String, Object>emptyMap());
    }
}

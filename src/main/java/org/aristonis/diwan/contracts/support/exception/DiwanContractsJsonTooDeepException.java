// --- about start ---
// desc: The error for a value nested deeper than the limit of the JSON encoder.
// outline: DiwanContractsJsonTooDeepException(int, int)
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;

/**
 * The error for a value nested deeper than the limit of the JSON encoder.
 *
 * <p>Its code is {@code JSON_TOO_DEEP}. The context holds the keys {@code depth}, the nesting
 * level of the first refused level, and {@code limit}, the nesting limit the encoder uses.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsJsonTooDeepException
        extends DiwanContractsJsonEncodingException {

    private static final long serialVersionUID = 1L;

    private static final String DEPTH = "depth";
    private static final String LIMIT = "limit";

    /**
     * Creates the error for a value nested deeper than the limit of the encoder.
     *
     * @param limit the nesting limit the encoder uses, its {@code maxDepth()}
     * @param depth the nesting level of the first refused level, at least {@code limit + 1}
     */
    public DiwanContractsJsonTooDeepException(int limit, int depth) {
        super(
                DiwanContractsErrorCode.JSON_TOO_DEEP,
                "A value is nested deeper than the limit of " + limit + " levels",
                context(DEPTH, depth, LIMIT, limit));
    }
}

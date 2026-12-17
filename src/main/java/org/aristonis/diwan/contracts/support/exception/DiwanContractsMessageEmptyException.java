// --- about start ---
// desc: The coded error a message bag raises when it is given an empty message.
// outline: DiwanContractsMessageEmptyException
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsMessageBagException;

/**
 * Thrown as {@code DiwanContractsMessageEmptyException} when a message bag is given an empty
 * message, with code {@code MESSAGE_EMPTY}.
 *
 * <p>The context key {@code key} holds the key the empty message was added for. The key is only in
 * the context and never in the message text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsMessageEmptyException extends DiwanContractsMessageBagException {

    private static final long serialVersionUID = 1L;

    private static final String KEY = "key";

    /**
     * Creates the error for a message bag that was given an empty message.
     *
     * @param key the key the empty message was added for
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public DiwanContractsMessageEmptyException(String key) {
        super(
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                "A message bag cannot hold an empty message",
                context(KEY, Objects.requireNonNull(key, KEY)));
    }
}

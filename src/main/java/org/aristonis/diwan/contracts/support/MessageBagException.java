// --- about start ---
// desc: The coded error a message bag raises when it is given an empty message.
// outline: emptyMessage
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The error a message bag raises on purpose when it is misused.
 *
 * <p>It lives in the support package because support must not import the validation package, yet
 * the misuse still needs a coded error. The code carries the key the caller tried to fill, so a
 * caller can find the faulty call without any message text.
 *
 * <p>The key is only in the context and never in the message. The key is raw input: encode it
 * before logging. No cause is ever attached. The
 * wording of the message is not part of the contract: classify an error by {@link #errorCode()}.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class MessageBagException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    private static final String KEY = "key";

    private MessageBagException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }

    /**
     * Creates the error for a message bag that was given an empty message.
     *
     * @param key the key the empty message was added for
     * @return the error with code {@code MESSAGE_EMPTY}
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public static MessageBagException emptyMessage(String key) {
        Objects.requireNonNull(key, KEY);
        return new MessageBagException(
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                "A message bag cannot hold an empty message",
                context(KEY, key));
    }
}

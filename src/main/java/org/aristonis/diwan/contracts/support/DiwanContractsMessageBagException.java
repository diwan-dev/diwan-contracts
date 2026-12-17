// --- about start ---
// desc: Abstract root of the coded errors a message bag raises when it is misused.
// outline: DiwanContractsMessageBagException (abstract, protected constructor)
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsException;
import org.aristonis.diwan.contracts.error.ErrorCode;

/**
 * The root of the errors a message bag raises on purpose when it is misused.
 *
 * <p>Catch this class to handle every bag error at once; catch a case class such as
 * {@code DiwanContractsMessageEmptyException} of the {@code support.exception} package to handle
 * one error. The class is abstract and its constructor is protected, so it is never thrown
 * directly.
 *
 * <p>It lives in the support package because support must not import the validation package, yet
 * the misuse still needs a coded error. The code carries the key the caller tried to fill, so a
 * caller can find the faulty call without any message text.
 *
 * <p>The key is only in the context and never in the message. The key is raw input: encode it
 * before logging. No cause is ever attached. The wording of the message is not part of the
 * contract: classify an error by {@link #errorCode()}.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public abstract class DiwanContractsMessageBagException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error with its code, message and exact context.
     *
     * @param code the code of the error
     * @param message the message without the code prefix
     * @param context the exact context of the code
     */
    protected DiwanContractsMessageBagException(
            ErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }
}

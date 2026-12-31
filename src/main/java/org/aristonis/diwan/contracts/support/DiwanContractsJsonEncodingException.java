// --- about start ---
// desc: The shared base of the coded errors a JSON encoder raises; never thrown on its own.
// outline: DiwanContractsJsonEncodingException (abstract, protected constructor)
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The base of the errors a JSON encoder raises on purpose when a value cannot be written as JSON.
 *
 * <p>Each {@code JSON_} code of {@link DiwanContractsErrorCode} has its own public case class in
 * the {@code support.exception} package: {@code DiwanContractsJsonUnsupportedTypeException},
 * {@code DiwanContractsJsonNotFiniteException}, {@code DiwanContractsJsonKeyNotStringException},
 * {@code DiwanContractsJsonTooDeepException} and
 * {@code DiwanContractsJsonInvalidTextException}. The encoders of other packages throw these
 * classes, so the context keys and the value-free messages cannot drift between encoders. Catch
 * this base to handle every JSON encoding error at once.
 *
 * <p>The constructor is protected for the case classes only; the base is never thrown directly.
 *
 * <p>A message and a context hold a class name, a depth or a fixed phrase, and never a value. A
 * class name is the result of {@link Class#getName()}. No cause is ever attached. The wording of a
 * message is not part of the contract: classify an error by {@link #errorCode()}.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public abstract class DiwanContractsJsonEncodingException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error with its code, message and exact context.
     *
     * @param code the code of the error
     * @param message the message without the code prefix
     * @param context the exact context of the code, holding no value
     */
    protected DiwanContractsJsonEncodingException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }
}

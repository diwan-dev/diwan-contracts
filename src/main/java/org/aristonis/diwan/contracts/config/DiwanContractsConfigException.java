// --- about start ---
// desc: The abstract base of the config errors; one final subclass per CONFIG_ code.
// outline: DiwanContractsConfigException (abstract, protected constructor)
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The base of the errors a configuration read or write raises on purpose.
 *
 * <p>Each {@link DiwanContractsErrorCode} of the {@code CONFIG_} family has its own final subclass
 * in the {@code config.exception} package, whose public constructor takes the context values and
 * builds the value-free message and the exact context. The constructor is protected and never
 * called by a client; a catch of the base covers every case.
 *
 * <p>The message and the context name a key or a class name and never a value. No cause is ever
 * attached, because the text of a parse failure quotes its input. The wording of a message is not
 * part of the contract: classify an error by {@link #errorCode()}. A class name in a context is
 * the result of {@link Class#getName()}.
 */
public abstract class DiwanContractsConfigException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error with its code, message and exact context.
     *
     * @param code the error code of the case
     * @param message the message without the code prefix
     * @param context the context map that equals the code's context keys
     */
    protected DiwanContractsConfigException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }
}

// --- about start ---
// desc: Root exception of every error the contracts package throws on purpose.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Map;

/**
 * Root of every error the contracts package throws on purpose.
 *
 * <p>A later contract area adds its own subclass of this class, so one
 * {@code catch (DiwanContractsException e)} covers every error the contracts package raises, and
 * {@code catch (DiwanException e)} still covers every Diwan package error.
 *
 * <p>The class adds no state. It keeps the message format, the context checks and the safety
 * rules of {@link DiwanException}.
 */
public abstract class DiwanContractsException extends DiwanException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception without a cause.
     *
     * @param code the code that names the error
     * @param message the human-readable description, without row values or user data
     * @param context the values the code declares, keyed by name
     * @throws NullPointerException if {@code code}, {@code message}, {@code code.code()},
     *     {@code code.contextKeys()}, {@code context}, or any context key or value is {@code null}
     * @throws IllegalArgumentException if the context keys differ from {@code code.contextKeys()}
     */
    protected DiwanContractsException(ErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }

    /**
     * Creates an exception with a cause.
     *
     * @param code the code that names the error
     * @param message the human-readable description, without row values or user data
     * @param context the values the code declares, keyed by name
     * @param cause the failure that led to this one, or {@code null} for none
     * @throws NullPointerException if {@code code}, {@code message}, {@code code.code()},
     *     {@code code.contextKeys()}, {@code context}, or any context key or value is {@code null}
     * @throws IllegalArgumentException if the context keys differ from {@code code.contextKeys()}
     */
    protected DiwanContractsException(
            ErrorCode code, String message, Map<String, Object> context, Throwable cause) {
        super(code, message, context, cause);
    }
}

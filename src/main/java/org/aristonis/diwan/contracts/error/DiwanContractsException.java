// --- about start ---
// desc: Root exception of every error the contracts package throws on purpose, with the helpers
// that build its context maps.
// outline: context
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Root of every error the contracts package throws on purpose.
 *
 * <p>The family bases of the contracts package extend this class: {@code
 * DiwanContractsConfigException}, {@code DiwanContractsJsonEncodingException}, {@code
 * DiwanContractsValidationException} and {@code DiwanContractsMessageBagException}. A catch of
 * one of them covers all its codes, and one {@code catch (DiwanContractsException e)} covers
 * every error the contracts package raises, while {@code catch (DiwanException e)} still covers
 * every Diwan package error.
 *
 * <p>The class adds no state. It keeps the message format, the context checks and the safety
 * rules of {@link DiwanException}. Its two static {@code context} helpers build the context map
 * for a subclass constructor, so no subclass keeps a private copy.
 *
 * <p>Thread safety: immutable once built, as {@link DiwanException} is; the helpers keep no state
 * and are safe to call from any thread.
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

    /**
     * Builds a context map with one entry.
     *
     * @param key the context key
     * @param value the context value
     * @return a new mutable map holding the entry, never {@code null}
     */
    protected static Map<String, Object> context(String key, Object value) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put(key, value);
        return context;
    }

    /**
     * Builds a context map with two entries in call order.
     *
     * @param firstKey the first context key
     * @param firstValue the first context value
     * @param secondKey the second context key
     * @param secondValue the second context value
     * @return a new mutable map holding the entries in call order, never {@code null}
     */
    protected static Map<String, Object> context(
            String firstKey, Object firstValue, String secondKey, Object secondValue) {
        Map<String, Object> context = context(firstKey, firstValue);
        context.put(secondKey, secondValue);
        return context;
    }
}

// --- about start ---
// desc: Base exception of every Diwan package: carries an error code and its checked context.
// outline: errorCode, context, rootCause, originalMessage, readObject
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Base class of every error a Diwan package throws on purpose.
 *
 * <p>Each exception carries an {@link ErrorCode} that names what went wrong and a context map with
 * the values the code declares through {@link ErrorCode#contextKeys()}. Each package has one root
 * {@code Diwan<Package>Exception} that extends this class, and its specific errors extend that root,
 * so {@code catch (DiwanException e)} catches every Diwan package error.
 *
 * <p>{@link #getMessage()} has the format {@code "<code>: <message>"}. It never holds the text of
 * the cause or any context value, so it is safe to log.
 *
 * <p>Context values are small, immutable, serializable ids, names or counts. They are never row
 * values or user data. The context is copied shallowly on construction, so a value that is changed
 * later by its owner changes here too.
 *
 * <p>After construction the exception does not change its own state, so it is safe to share across
 * threads. Neither {@code equals} nor {@code hashCode} is overridden.
 */
public abstract class DiwanException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The error code this exception carries, never {@code null}. */
    private final ErrorCode errorCode;
    /** The checked copy of the context, holding exactly the code's context keys. */
    private final LinkedHashMap<String, Object> context;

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
    protected DiwanException(ErrorCode code, String message, Map<String, Object> context) {
        super(messageOf(code, message));
        this.errorCode = code;
        this.context = checkedContext(code, context);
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
    protected DiwanException(
            ErrorCode code, String message, Map<String, Object> context, Throwable cause) {
        super(messageOf(code, message), cause);
        this.errorCode = code;
        this.context = checkedContext(code, context);
    }

    /**
     * Returns the code that names this error.
     *
     * @return the error code, never {@code null}
     */
    public ErrorCode errorCode() {
        return errorCode;
    }

    /**
     * Returns the context values of this error.
     *
     * @return an unmodifiable view of the context, in insertion order, never {@code null}
     */
    public Map<String, Object> context() {
        return Collections.unmodifiableMap(context);
    }

    /**
     * Returns the deepest throwable in the cause chain.
     *
     * <p>The walk stops at a throwable with no cause, or at one it has already seen, so a chain that
     * loops back on itself still ends.
     *
     * @return the last throwable of the chain, or empty when this exception has no cause
     */
    public Optional<Throwable> rootCause() {
        Throwable current = getCause();
        if (current == null) {
            return Optional.empty();
        }
        // A cause chain can loop, so remember what was seen by identity, not by equals.
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(this);
        Throwable last = current;
        while (current != null && seen.add(current)) {
            last = current;
            current = current.getCause();
        }
        return Optional.of(last);
    }

    /**
     * Returns the message of the root cause, as the original failure wrote it.
     *
     * <p>The raw text may hold row values or personal data. Use it for local debugging only, never
     * in API responses or shared logs.
     *
     * @return the message of {@link #rootCause()}, or empty when there is no cause or its message is
     *     {@code null}
     */
    public Optional<String> originalMessage() {
        return rootCause().map(Throwable::getMessage);
    }

    private static String messageOf(ErrorCode code, String message) {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
        String codeText = Objects.requireNonNull(code.code(), "code.code()");
        return codeText + ": " + message;
    }

    private static LinkedHashMap<String, Object> checkedContext(
            ErrorCode code, Map<String, Object> context) {
        Objects.requireNonNull(context, "context");
        // Copy before validating so the caller cannot change the map between the check and the store.
        LinkedHashMap<String, Object> copy = new LinkedHashMap<>(context);
        for (Map.Entry<String, Object> entry : copy.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "context key");
            Objects.requireNonNull(entry.getValue(), "context value for key " + entry.getKey());
        }
        // contextKeys() belongs to the implementer, so call it once and use that one answer.
        Set<String> declared = Objects.requireNonNull(code.contextKeys(), "contextKeys()");
        List<String> missing = new ArrayList<>();
        for (String key : declared) {
            if (!copy.containsKey(key)) {
                missing.add(key);
            }
        }
        List<String> undeclared = new ArrayList<>();
        for (String key : copy.keySet()) {
            if (!declared.contains(key)) {
                undeclared.add(key);
            }
        }
        if (!missing.isEmpty() || !undeclared.isEmpty()) {
            Collections.sort(missing);
            Collections.sort(undeclared);
            throw new IllegalArgumentException("Context keys do not match " + code.code()
                    + ": missing " + missing + ", undeclared " + undeclared);
        }
        return copy;
    }

    /**
     * Restores the exception and checks the restored code and context, because no constructor runs.
     *
     * @param in the stream to read from
     * @throws IOException if the stream cannot be read, or holds a {@code null} code or context, or a
     *     context that does not match the code's context keys
     * @throws ClassNotFoundException if a class in the stream cannot be found
     */
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (errorCode == null || context == null) {
            throw new InvalidObjectException("DiwanException needs an error code and a context");
        }
        try {
            checkedContext(errorCode, context);
        } catch (RuntimeException e) {
            InvalidObjectException invalid =
                    new InvalidObjectException("DiwanException context does not match its code");
            invalid.initCause(e);
            throw invalid;
        }
    }
}

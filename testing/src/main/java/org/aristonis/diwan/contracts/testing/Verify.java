// --- about start ---
// desc: Generic assertion helpers shared by the check groups of the kit; a failure is an
// AssertionError.
// outline: fail, isTrue, same, expectNpe, valueFree, entries
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The generic assertion helpers of the kits: plain methods that throw {@link AssertionError}, so a
 * kit needs no test framework.
 *
 * <p>Every check group uses these helpers and none repeats one. A helper message names the thing
 * checked and never repeats the message of an unexpected exception, because that message can quote
 * a configuration value. An unexpected exception is replaced by a placeholder with its class name
 * and its stack trace. {@code ConfigVerify} adds the helpers for the config types.
 */
final class Verify {

    private Verify() {}

    /**
     * Fails the current check.
     *
     * @param message the reason, naming what was checked
     * @throws AssertionError always
     */
    static void fail(String message) {
        throw new AssertionError(message);
    }

    /**
     * Fails the current check and keeps the cause.
     *
     * @param message the reason, naming what was checked
     * @param cause the failure that led here, kept as the cause
     * @throws AssertionError always
     */
    static void fail(String message, Throwable cause) {
        throw new AssertionError(message, cause);
    }

    /**
     * Fails the current check unless a condition holds.
     *
     * @param condition the condition that must be true
     * @param message the reason given when it is false, naming what was checked
     * @throws AssertionError if {@code condition} is false
     */
    static void isTrue(boolean condition, String message) {
        if (!condition) {
            fail(message);
        }
    }

    /**
     * Fails the current check unless two converted results are equal and of the same type.
     *
     * <p>Compare converted results of one type, such as the {@code int} 30 against the {@code int}
     * 30. Never compare an {@code Integer} against a {@code Long} against a {@code String}: the
     * types differ even when the value looks alike, and this method fails on that.
     *
     * @param expected the expected converted result; not null
     * @param actual the converted result read from the implementation under test; not null
     * @param what the thing compared, named in the failure message
     * @throws AssertionError if either value is {@code null}, the types differ or the values are
     *     not equal
     */
    static void same(Object expected, Object actual, String what) {
        if (expected == null || actual == null) {
            fail(what + ": a converted result is never null");
        }
        if (expected.getClass() != actual.getClass()) {
            fail(what + ": expected type " + expected.getClass().getName() + " but was type "
                    + actual.getClass().getName());
        }
        if (!expected.equals(actual)) {
            fail(what + ": expected " + expected + " but was " + actual);
        }
    }

    /**
     * Runs an action that must throw a {@link NullPointerException}.
     *
     * @param action the action expected to throw
     * @throws AssertionError if the action does not throw, or throws another exception
     */
    static void expectNpe(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException expected) {
            return;
        } catch (RuntimeException error) {
            throw new AssertionError(
                    "expected a NullPointerException but got " + error.getClass().getName(),
                    valueFree(error));
        }
        throw new AssertionError("expected a NullPointerException but nothing was thrown");
    }

    /**
     * Replaces an unexpected exception by a placeholder that carries no value.
     *
     * <p>The placeholder has the class name of the original as its message and the same stack
     * trace, and it has no cause and no suppressed exceptions. The loss of the message and the
     * cause is on purpose, so that no configuration value reaches a kit failure. An
     * {@link AssertionError} is returned as it is.
     *
     * @param original the unexpected exception; not null
     * @return the original when it is an {@code AssertionError}, otherwise a new placeholder;
     *     never null
     */
    static Throwable valueFree(Throwable original) {
        if (original instanceof AssertionError) {
            return original;
        }
        return new ImplementationFailure(original);
    }

    /** The placeholder for an unexpected exception: its class name and its stack trace only. */
    private static final class ImplementationFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        ImplementationFailure(Throwable original) {
            super("threw " + original.getClass().getName(), null, false, true);
            setStackTrace(original.getStackTrace());
        }
    }

    /**
     * Builds flat dot keys from alternating keys and values, in the given order.
     *
     * @param keysAndValues the key, then its value, then the next key, and so on; a value may be
     *     {@code null} to stand for a stored null
     * @return a new mutable map the caller owns; never null
     * @throws IllegalArgumentException if the count of arguments is odd
     */
    static Map<String, String> entries(String... keysAndValues) {
        if (keysAndValues.length % 2 != 0) {
            throw new IllegalArgumentException("entries takes pairs of a key and a value");
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            map.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return map;
    }
}

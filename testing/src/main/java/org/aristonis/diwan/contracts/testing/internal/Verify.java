// --- about start ---
// desc: Generic assertion helpers shared by the check groups of the kit, including the coded
// exception check, the same-object throw check, the thrown-value probe and the factory null
// guard; a failure is an AssertionError.
// outline: Verify, failure, fail, isTrue, noProblems, same, expectNpe, expectCoded, expectSame,
// built, valueFree, entries, thrownBy
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorCode;

/**
 * The generic assertion helpers of the kits: plain methods that throw {@link AssertionError}, so a
 * kit needs no test framework.
 *
 * <p>Every check group uses these helpers and none repeats one. A helper message names the thing
 * checked and never repeats the message of an unexpected exception, because that message can quote
 * a configuration value. An unexpected exception is replaced by a placeholder with its class name
 * and its stack trace. {@code ConfigVerify} adds the helpers for the config types.
 *
 * <p>This class is internal to the kit: it sits in a package the module does not export, and no
 * client reads it.
 */
public final class Verify {

    /** The most problems {@link #noProblems} lists in one message; the rest are counted. */
    private static final int MAX_LISTED_PROBLEMS = 20;

    private Verify() {}

    /**
     * Builds the failure of the current check without throwing it, so a caller can write
     * {@code throw Verify.failure(...)} and the compiler sees the path end.
     *
     * @param message the reason, naming what was checked
     * @return the failure to throw; never null
     */
    public static AssertionError failure(String message) {
        return new AssertionError(message);
    }

    /**
     * Fails the current check.
     *
     * @param message the reason, naming what was checked
     * @throws AssertionError always
     */
    public static void fail(String message) {
        throw failure(message);
    }

    /**
     * Fails the current check and keeps the cause.
     *
     * @param message the reason, naming what was checked
     * @param cause the failure that led here, kept as the cause
     * @throws AssertionError always
     */
    public static void fail(String message, Throwable cause) {
        throw new AssertionError(message, cause);
    }

    /**
     * Fails the current check unless a condition holds.
     *
     * @param condition the condition that must be true
     * @param message the reason given when it is false, naming what was checked
     * @throws AssertionError if {@code condition} is false
     */
    public static void isTrue(boolean condition, String message) {
        if (!condition) {
            fail(message);
        }
    }

    /**
     * Fails the current check once, with every problem in one message, unless the list is empty.
     *
     * <p>The problems are joined with {@code "; "}. At most {@code MAX_LISTED_PROBLEMS} are
     * listed, and the rest are counted as {@code "and N more"}.
     *
     * @param problems the problems found by a check, each one a message that carries no value; not
     *     null
     * @throws NullPointerException if {@code problems} is {@code null}
     * @throws AssertionError if {@code problems} is not empty
     */
    public static void noProblems(List<String> problems) {
        if (problems == null) {
            throw new NullPointerException("problems");
        }
        if (problems.isEmpty()) {
            return;
        }
        int listed = Math.min(problems.size(), MAX_LISTED_PROBLEMS);
        StringBuilder message = new StringBuilder(String.join("; ", problems.subList(0, listed)));
        if (problems.size() > listed) {
            message.append("; and ").append(problems.size() - listed).append(" more");
        }
        fail(message.toString());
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
    public static void same(Object expected, Object actual, String what) {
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
    public static void expectNpe(Runnable action) {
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
     * Runs an action that must throw an exception of a given type with a given error code.
     *
     * <p>The code and its kind are both checked, and the code is written once for every kit. The
     * failure messages name the type and the code only and never repeat the message of an
     * unexpected exception, because that message can quote a value.
     *
     * @param <E> the exception type the action must throw
     * @param type the exception class the action must throw; not null
     * @param code the error code the exception must carry, with its kind; not null
     * @param action the action expected to throw; not null
     * @return the exception thrown, so the caller can check it further; never null
     * @throws NullPointerException if an argument is {@code null}
     * @throws AssertionError if the action does not throw, throws an exception of another type, or
     *     throws one of {@code type} with another code or kind
     */
    public static <E extends DiwanException> E expectCoded(
            Class<E> type, ErrorCode code, Runnable action) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(action, "action");
        String name = type.getSimpleName();
        try {
            action.run();
        } catch (RuntimeException error) {
            if (!type.isInstance(error)) {
                throw new AssertionError(
                        "expected a " + name + " with " + code.caseName() + " but got "
                                + error.getClass().getName(), valueFree(error));
            }
            E coded = type.cast(error);
            isTrue(code.equals(coded.errorCode()),
                    "expected error code " + code.caseName() + " but was "
                            + coded.errorCode().caseName());
            isTrue(code.kind() == coded.errorCode().kind(),
                    "expected error kind " + code.kind() + " but was " + coded.errorCode().kind());
            return coded;
        }
        throw new AssertionError(
                "expected a " + name + " with " + code.caseName() + " but nothing was thrown");
    }

    /**
     * Runs an action that must throw exactly the given object.
     *
     * <p>Unlike {@link #expectCoded}, this catches every {@link Throwable}, an {@link Error}
     * included. The thrown object is compared by identity, never by {@code equals}, so a different
     * instance with the same type and text fails. The failure messages name the class only and
     * never repeat the message of an unexpected throwable, because that message can quote a value.
     *
     * @param expected the object the action must throw; not null
     * @param action the action expected to throw; not null
     * @throws NullPointerException if an argument is {@code null}
     * @throws AssertionError if the action does not throw, or throws any object other than
     *     {@code expected}
     */
    public static void expectSame(Throwable expected, Runnable action) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(action, "action");
        Throwable thrown = null;
        try {
            action.run();
        } catch (Throwable error) {
            thrown = error;
        }
        if (thrown == null) {
            throw new AssertionError("expected the same throwable object but nothing was thrown");
        }
        if (thrown != expected) {
            throw new AssertionError(
                    "expected the same throwable object but got " + thrown.getClass().getName(),
                    valueFree(thrown));
        }
    }

    /**
     * Builds one object from the factory of the implementation under test and rejects null.
     *
     * @param <T> the type the factory builds
     * @param factory the implementation's factory; not null
     * @param what the thing built, named in the failure message
     * @return the object the factory returned; never null
     * @throws NullPointerException if {@code factory} is {@code null}
     * @throws AssertionError if the factory returns {@code null}
     */
    public static <T> T built(Supplier<? extends T> factory, String what) {
        T result = Objects.requireNonNull(factory, "factory").get();
        if (result == null) {
            fail("the factory returned null instead of a " + what);
        }
        return result;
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
    public static Throwable valueFree(Throwable original) {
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
     * Runs an action and returns whatever it throws, so a check body never lets an
     * {@link Error} escape.
     *
     * @param action the action to run; not null
     * @return the {@link Throwable} the action threw, or {@code null} when it returned normally
     * @throws NullPointerException if {@code action} is {@code null}
     */
    public static Throwable thrownBy(Runnable action) {
        Objects.requireNonNull(action, "action");
        try {
            action.run();
            return null;
        } catch (Throwable thrown) {
            return thrown;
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
    public static Map<String, String> entries(String... keysAndValues) {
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

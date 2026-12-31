// --- about start ---
// desc: A chain of hop commands that nest through the kernel until its depth limit refuses one,
// run on a large-stack thread, with the guard that refuses a limit the kit will not recurse to.
// outline: KernelDepthChain, Result, MAX_LIMIT, readLimit, requireLimit, hop, run, expectRefused,
// namesNumber, nest, tokens
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * One chain of hop commands for the depth checks: each hop nests one more call, through
 * {@code call} or through {@code handle}, until the kernel refuses the call past its limit.
 *
 * <p>The limit n is {@link ConsoleKernel#maxCallDepth()}. The top-level call is level 1, so the
 * hops reach level n and the nested call of the hop at level n is the call past the limit. The hop
 * that makes that call keeps what it saw: the exception a {@code call} throws, or the status a
 * {@code handle} reports. A hop stops by itself at level n + 2, so a kernel that has no limit ends
 * the chain instead of recursing.
 *
 * <p>The chain runs on a {@link KernelThreads} thread, because up to {@link #MAX_LIMIT} nested
 * calls overflow a default stack. A limit outside 1 to {@link #MAX_LIMIT} fails the check with a
 * fixed message before any hop runs.
 *
 * <p>Thread safety: not thread-safe; one chain serves one check on one thread at a time. The hop
 * runs on the pool thread of one {@link #run} and its counters are atomic, so the caller reads
 * them safely after {@code run} returns.
 */
final class KernelDepthChain {

    /** The deepest limit the kit runs a chain for; a kernel that reports more fails the check. */
    static final int MAX_LIMIT = 1024;

    private static final int PAST_LIMIT_EXTRA = 2;

    private final KernelScene scene;
    private final String name;
    private final boolean viaHandle;
    private final AtomicInteger limit = new AtomicInteger();
    private final AtomicInteger entered = new AtomicInteger();
    private final AtomicInteger attemptStatus = new AtomicInteger();
    private final AtomicReference<Boolean> attempted = new AtomicReference<>(Boolean.FALSE);
    private final AtomicReference<RuntimeException> attemptFailure = new AtomicReference<>();

    /**
     * What one chain reached.
     *
     * <p>Thread safety: immutable, so safe to read from any thread.
     */
    static final class Result {

        private final int levels;
        private final boolean attempted;
        private final RuntimeException failure;
        private final int status;

        private Result(int levels, boolean attempted, RuntimeException failure, int status) {
            this.levels = levels;
            this.attempted = attempted;
            this.failure = failure;
            this.status = status;
        }

        /**
         * Returns the levels the chain ran, counted by the hops that were entered.
         *
         * @return the levels reached, at least 0
         */
        int levels() {
            return levels;
        }

        /**
         * Tells whether a hop made the call at level n + 1.
         *
         * @return {@code true} if the call past the limit was made
         */
        boolean attempted() {
            return attempted;
        }

        /**
         * Returns the exception the call at level n + 1 threw.
         *
         * @return the exception, or {@code null} if that call did not throw or was not made
         */
        RuntimeException failure() {
            return failure;
        }

        /**
         * Returns the status the call at level n + 1 returned, such as the failure status a
         * {@code handle} reports.
         *
         * @return the status, or 0 if that call threw or was not made
         */
        int status() {
            return status;
        }
    }

    /**
     * Creates a chain for one scene.
     *
     * @param scene the scene whose kernel the hops call; not null
     * @param name the name the hop is registered under; not null
     * @param viaHandle {@code true} to nest through {@code handle}, {@code false} through
     *     {@code call}
     * @throws NullPointerException if {@code scene} or {@code name} is {@code null}
     */
    KernelDepthChain(KernelScene scene, String name, boolean viaHandle) {
        this.scene = Objects.requireNonNull(scene, "scene");
        this.name = Objects.requireNonNull(name, "name");
        this.viaHandle = viaHandle;
    }

    /**
     * Bootstraps a kernel and reads the limit it really uses.
     *
     * <p>The bootstrap comes first because the limit before it is the default unless the
     * implementation read its key at construction.
     *
     * @param kernel the kernel under test; not null
     * @return the limit in levels, checked by {@link #requireLimit(int)}
     * @throws NullPointerException if {@code kernel} is {@code null}
     * @throws AssertionError if the limit is below 1 or above {@link #MAX_LIMIT}
     */
    static int readLimit(ConsoleKernel kernel) {
        Objects.requireNonNull(kernel, "kernel");
        kernel.bootstrap();
        int value = kernel.maxCallDepth();
        requireLimit(value);
        return value;
    }

    /**
     * Fails the check when a limit is one the kit will not run a chain for.
     *
     * <p>The message names the cap and never the value the kernel returned.
     *
     * @param value the limit a kernel reported
     * @throws AssertionError if {@code value} is below 1 or above {@link #MAX_LIMIT}
     */
    static void requireLimit(int value) {
        Verify.isTrue(value >= 1 && value <= MAX_LIMIT,
                "maxCallDepth() is outside 1 to " + MAX_LIMIT
                        + ", so the depth chain is not run");
    }

    /**
     * Returns the hop body to register on the scene under the name given to the constructor.
     *
     * @return the body; never null
     */
    KitCommand hop() {
        return (arguments, output, errors) -> {
            int level = entered.incrementAndGet();
            int cap = limit.get();
            if (level >= cap + PAST_LIMIT_EXTRA) {
                return 0;
            }
            if (level == cap) {
                return attemptPastLimit(arguments, output, errors);
            }
            return nest(arguments, output, errors);
        };
    }

    /**
     * Runs the chain once from the top, on a large-stack thread, and reports what it reached.
     *
     * <p>The counters start from zero on every run, so a second run after a failed one counts
     * its own levels. An exception thrown at any level but n + 1 fails the check with a
     * value-free error.
     *
     * @param kernel the kernel under test, already started from the scene; not null
     * @param levelLimit the limit read by {@link #readLimit}; from 1 to {@link #MAX_LIMIT}
     * @param output the output writer the chain gives the kernel; not null
     * @param errors the error writer the chain gives the kernel; not null
     * @return what the chain reached; never null
     * @throws NullPointerException if {@code kernel}, {@code output} or {@code errors} is
     *     {@code null}
     * @throws AssertionError if the limit is outside the range, or a level other than n + 1
     *     throws, or the thread does not finish within its bound
     */
    Result run(ConsoleKernel kernel, int levelLimit, PrintWriter output, PrintWriter errors) {
        Objects.requireNonNull(kernel, "kernel");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(errors, "errors");
        requireLimit(levelLimit);
        limit.set(levelLimit);
        entered.set(0);
        attemptStatus.set(0);
        attempted.set(Boolean.FALSE);
        attemptFailure.set(null);
        KernelThreads.run(() -> top(kernel, output, errors));
        return new Result(entered.get(), attempted.get().booleanValue(), attemptFailure.get(),
                attemptStatus.get());
    }

    /**
     * Checks that the call past the limit threw a usage error that names the limit.
     *
     * @param result what a chain reached; not null
     * @param levelLimit the limit the chain ran with
     * @return the exception, so a caller can check it further; never null
     * @throws NullPointerException if {@code result} is {@code null}
     * @throws AssertionError if no call was made past the limit, it did not throw a usage error
     *     with only Diwan causes, or its message does not hold the limit as a whole number
     */
    static DiwanException expectRefused(Result result, int levelLimit) {
        Objects.requireNonNull(result, "result");
        Verify.isTrue(result.attempted(), "the chain never made the call past the limit");
        DiwanException error = KernelExpect.expectUsage(() -> {
            if (result.failure() != null) {
                throw result.failure();
            }
        });
        Verify.isTrue(namesNumber(String.valueOf(error.getMessage()), levelLimit),
                "the error past the limit does not name the effective limit");
        return error;
    }

    private static boolean namesNumber(String message, int number) {
        String digits = String.valueOf(number);
        int from = message.indexOf(digits);
        while (from >= 0) {
            int end = from + digits.length();
            boolean startsClean = from == 0 || !Character.isDigit(message.charAt(from - 1));
            boolean endsClean = end == message.length() || !Character.isDigit(message.charAt(end));
            if (startsClean && endsClean) {
                return true;
            }
            from = message.indexOf(digits, from + 1);
        }
        return false;
    }

    private void top(ConsoleKernel kernel, PrintWriter output, PrintWriter errors) {
        if (viaHandle) {
            kernel.handle(tokens(Collections.<String>emptyList()), output, errors);
        } else {
            kernel.call(name, Collections.<String>emptyList(), output, errors);
        }
    }

    private int attemptPastLimit(
            List<String> arguments, PrintWriter output, PrintWriter errors) {
        attempted.set(Boolean.TRUE);
        try {
            int status = nest(arguments, output, errors);
            attemptStatus.set(status);
            return status;
        } catch (DiwanException refused) {
            attemptFailure.set(refused);
            return 0;
        }
    }

    private int nest(List<String> arguments, PrintWriter output, PrintWriter errors) {
        ConsoleKernel kernel = scene.kernel();
        if (viaHandle) {
            return kernel.handle(tokens(arguments), output, errors);
        }
        return kernel.call(name, arguments, output, errors);
    }

    private List<String> tokens(List<String> arguments) {
        List<String> tokens = new ArrayList<>();
        tokens.add(name);
        tokens.addAll(arguments);
        return tokens;
    }
}

// --- about start ---
// desc: A correct once-only bootstrap guard that the console checks use as the reference, with
// seams for broken variants.
// outline: ReferenceBootstrap, BootstrapError, BootstrapCode
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;

/**
 * A reference implementation of the bootstrap rules of {@link ConsoleKernel#bootstrap()}.
 *
 * <p>The step runs once. A second caller on another thread waits until the first has finished
 * and then sees the same outcome. A failure is final: every later caller gets the same
 * {@link DiwanException}, or the same {@code Error}, and the step never runs again. A call made
 * by the thread that is running the step throws a {@code USAGE} error at once and never waits.
 *
 * <p>The package-private methods {@link #readyBeforeFinished()}, {@link #retryAfterFailure()},
 * {@link #runPerEntry()} and {@link #waitOnSelf()} are seams: a subclass overrides one to build a
 * broken variant that a check must catch. This class itself keeps all four rules.
 */
class ReferenceBootstrap {

    private enum State { NEW, RUNNING, DONE, FAILED }

    private final Object lock = new Object();
    private final Runnable step;
    private final AtomicInteger runs = new AtomicInteger();
    private State state = State.NEW;
    private Thread runner;
    private Throwable failure;
    private volatile boolean ready;

    /**
     * Creates a guard around one bootstrap step.
     *
     * @param step the bootstrap step to run once
     * @throws NullPointerException if {@code step} is null
     */
    ReferenceBootstrap(Runnable step) {
        this.step = Objects.requireNonNull(step, "step");
    }

    /**
     * Runs the step if no caller has run it, or waits for the caller that is running it.
     *
     * @throws DiwanException if the step failed, with the same failure for every caller; of kind
     *     {@code USAGE} when the thread that is running the step calls again
     * @throws Error if the step threw an {@code Error}, the same object for every caller
     */
    void bootstrap() {
        if (runPerEntry()) {
            runStep();
            return;
        }
        if (isRunner()) {
            // The hook runs outside the lock because a broken variant may block in it.
            waitOnSelf();
            throw usage();
        }
        if (claimOrWait()) {
            execute();
        }
    }

    /**
     * Tells whether the step has succeeded.
     *
     * @return {@code true} once the step succeeded; never {@code true} after a failure unless a
     *     broken variant says so
     */
    boolean isReady() {
        return ready;
    }

    /**
     * Counts how often the step was started.
     *
     * @return the number of started runs of the step
     */
    int runs() {
        return runs.get();
    }

    /**
     * Tells whether the guard marks itself ready before the step has finished.
     *
     * @return {@code false} here; a broken variant returns {@code true}
     */
    boolean readyBeforeFinished() {
        return false;
    }

    /**
     * Tells whether a failed step may run again on the next call.
     *
     * @return {@code false} here, because a failure is final; a broken variant returns
     *     {@code true}
     */
    boolean retryAfterFailure() {
        return false;
    }

    /**
     * Tells whether every call runs the step again instead of once.
     *
     * @return {@code false} here; a broken variant returns {@code true}
     */
    boolean runPerEntry() {
        return false;
    }

    /**
     * Runs before a re-entering call throws, outside the lock.
     *
     * <p>Here it does nothing. A broken variant blocks in it, which is a wait on itself.
     */
    void waitOnSelf() {
        // Intentionally empty: the reference never waits for itself.
    }

    /**
     * Decides this caller's role.
     *
     * @return {@code true} when this caller must run the step; {@code false} when the step is
     *     already done
     */
    private boolean claimOrWait() {
        Thread current = Thread.currentThread();
        synchronized (lock) {
            awaitEnd();
            if (state == State.FAILED && !retryAfterFailure()) {
                throw rethrown(failure);
            }
            if (state == State.DONE) {
                return false;
            }
            state = State.RUNNING;
            runner = current;
            return true;
        }
    }

    private boolean isRunner() {
        synchronized (lock) {
            return runner == Thread.currentThread();
        }
    }

    private void awaitEnd() {
        while (state == State.RUNNING) {
            try {
                lock.wait();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while waiting for the bootstrap");
            }
        }
    }

    private void execute() {
        if (readyBeforeFinished()) {
            ready = true;
        }
        State outcome = State.DONE;
        Throwable caught = null;
        try {
            runStep();
        } catch (DiwanException error) {
            outcome = State.FAILED;
            caught = error;
            throw error;
        } catch (RuntimeException error) {
            outcome = State.FAILED;
            DiwanException wrapper = wrapped(error);
            caught = wrapper;
            throw wrapper;
        } catch (Error error) {
            outcome = State.FAILED;
            caught = error;
            throw error;
        } finally {
            finish(outcome, caught);
        }
    }

    private void finish(State outcome, Throwable caught) {
        synchronized (lock) {
            state = outcome;
            failure = caught;
            runner = null;
            if (outcome == State.DONE) {
                ready = true;
            }
            lock.notifyAll();
        }
    }

    private void runStep() {
        runs.incrementAndGet();
        step.run();
    }

    private static RuntimeException rethrown(Throwable stored) {
        if (stored instanceof Error) {
            throw (Error) stored;
        }
        return (DiwanException) stored;
    }

    private static DiwanException wrapped(Throwable cause) {
        return new BootstrapError(
                DiwanCoreErrorCode.UNKNOWN,
                "the bootstrap step failed",
                Collections.singletonMap("causeType", cause.getClass().getName()),
                cause);
    }

    private static DiwanException usage() {
        return new BootstrapError(
                BootstrapCode.REENTERED,
                "bootstrap was called by the thread that is running it",
                Collections.<String, Object>emptyMap(),
                null);
    }

    /** The code of the error the reference throws for a re-entering call. */
    private enum BootstrapCode implements ErrorCode {

        /** A call from the thread that is running the bootstrap. */
        REENTERED;

        @Override
        public String namespace() {
            return "diwan.test";
        }

        @Override
        public String caseName() {
            return name();
        }

        @Override
        public ErrorKind kind() {
            return ErrorKind.USAGE;
        }

        @Override
        public Set<String> contextKeys() {
            return Collections.emptySet();
        }
    }

    /** The error the reference throws, with a cause only when it wraps a step failure. */
    private static final class BootstrapError extends DiwanException {

        private static final long serialVersionUID = 1L;

        BootstrapError(
                ErrorCode code,
                String message,
                Map<String, Object> context,
                Throwable cause) {
            super(code, message, context, cause);
        }
    }
}

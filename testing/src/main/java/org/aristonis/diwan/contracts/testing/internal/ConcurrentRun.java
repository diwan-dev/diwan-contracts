// --- about start ---
// desc: The shared scaffolding of the concurrency checks: daemon pool, start latch, bounded join,
// and a run on a thread with a large stack.
// outline: ConcurrentRun, daemonPool, awaitStart, awaitLatch, awaitBlocked, joinAll,
// onLargeStack, spinWait
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The shared scaffolding of the kit's concurrency checks: a daemon thread pool, a latch that
 * starts all threads together, and a bounded join that maps every thread failure to an
 * {@link AssertionError}.
 *
 * <p>The pool threads are daemon threads, so an implementation that blocks forever cannot keep the
 * test process alive. The waits are fixed bounds that never change once shipped; only
 * {@link #onLargeStack} waits without a bound, as a run on the calling thread would.
 */
public final class ConcurrentRun {

    /** The longest wait, in seconds, for all threads to start and be released. */
    public static final long START_WAIT_SECONDS = 30;

    /** The longest wait, in seconds, for a probe thread that must finish meanwhile. */
    public static final long PROBE_WAIT_SECONDS = 5;

    /** The longest wait, in seconds, for all threads to finish once released. */
    public static final long JOIN_WAIT_SECONDS = 120;

    /**
     * The stack size, in bytes, of every pool thread: 16 MiB. The deep and re-entrant JSON checks
     * nest hundreds of encoder calls on one thread, and an adapter adds several frames per level,
     * so the default stack of a pool thread can end before the check does. The size is a request
     * to the virtual machine, which may round it or ignore it.
     */
    public static final long THREAD_STACK_BYTES = 16L * 1024 * 1024;

    private ConcurrentRun() {}

    /**
     * Builds a fixed pool whose threads are daemon threads with a large stack of
     * {@link #THREAD_STACK_BYTES} bytes.
     *
     * @param size the number of threads
     * @param threadName the name given to every thread
     * @return the pool; never null; the caller shuts it down
     */
    public static ExecutorService daemonPool(int size, String threadName) {
        return Executors.newFixedThreadPool(size, task -> {
            Thread thread = new Thread(null, task, threadName, THREAD_STACK_BYTES);
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Signals that the calling thread is ready, then waits until the start latch is released.
     *
     * @param ready the latch each thread counts down once it runs
     * @param start the latch the controlling thread releases to start all threads together
     * @param thread the thread's description for the failure message, such as
     *     {@code "reader thread"}
     * @throws InterruptedException when the calling thread is interrupted while waiting
     */
    public static void awaitStart(CountDownLatch ready, CountDownLatch start, String thread)
            throws InterruptedException {
        ready.countDown();
        if (!start.await(START_WAIT_SECONDS, TimeUnit.SECONDS)) {
            Verify.fail("a " + thread + " was not released in time");
        }
    }

    /**
     * Waits for a latch within the start bound and fails the check when it does not open.
     *
     * @param latch the latch to wait for
     * @param timeoutMessage the failure message when the bound passes
     * @param threads the threads' plural description for the interrupt message, such as
     *     {@code "readers"}
     */
    public static void awaitLatch(CountDownLatch latch, String timeoutMessage, String threads) {
        awaitLatch(latch, START_WAIT_SECONDS, timeoutMessage, threads);
    }

    /**
     * Waits for a latch within a given bound and fails the check when it does not open.
     *
     * @param latch the latch to wait for
     * @param seconds the longest wait, in seconds
     * @param timeoutMessage the failure message when the bound passes
     * @param threads the threads' plural description for the interrupt message, such as
     *     {@code "readers"}
     */
    public static void awaitLatch(CountDownLatch latch, long seconds, String timeoutMessage,
            String threads) {
        try {
            if (!latch.await(seconds, TimeUnit.SECONDS)) {
                Verify.fail(timeoutMessage);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            Verify.fail("the check was interrupted while waiting for the " + threads, interrupted);
        }
    }

    /**
     * Waits until a thread is parked, waiting or blocked, so a check knows the thread reached the
     * point it must wait at before the check releases it. Fails the check when the future is
     * already done, because then the thread never waited, and when the thread is still running
     * after {@link #PROBE_WAIT_SECONDS} seconds. Once the thread is seen waiting, the method
     * yields one more round and confirms the future is still not done before it returns.
     *
     * <p>The thread state is only a proxy for "waits on the kernel": a waiter that spins and
     * stays runnable is never seen as waiting, so the check fails for an implementation whose
     * second caller busy-waits instead of parking.
     *
     * @param thread the thread to watch
     * @param future the future of the task running on the thread
     * @param what the description of the wait for the failure message, such as
     *     {@code "the second caller"}
     */
    public static void awaitBlocked(Thread thread, Future<?> future, String what) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(PROBE_WAIT_SECONDS);
        while (true) {
            if (future.isDone()) {
                Verify.fail(what + " finished instead of waiting");
            }
            Thread.State state = thread.getState();
            if (state == Thread.State.WAITING || state == Thread.State.BLOCKED
                    || state == Thread.State.TIMED_WAITING) {
                spinWait();
                if (future.isDone()) {
                    Verify.fail(what + " finished instead of waiting");
                }
                return;
            }
            if (System.nanoTime() - deadline >= 0) {
                Verify.fail(what + " did not wait within " + PROBE_WAIT_SECONDS + " seconds");
            }
            spinWait();
        }
    }

    /**
     * Waits for every future within one shared bound and fails the check on the first timeout,
     * thread failure or interrupt.
     *
     * @param futures the futures of the started threads
     * @param thread the thread's description for failure messages, such as {@code "reader thread"}
     * @param threads the threads' plural description for the interrupt message, such as
     *     {@code "readers"}
     */
    public static void joinAll(List<Future<Boolean>> futures, String thread, String threads) {
        joinAll(futures, JOIN_WAIT_SECONDS, thread, threads);
    }

    /**
     * Waits for every future within one shared bound given in seconds and fails the check on the
     * first timeout, thread failure or interrupt.
     *
     * @param futures the futures of the started threads
     * @param seconds the longest wait, in seconds, shared by all futures
     * @param thread the thread's description for failure messages, such as {@code "reader thread"}
     * @param threads the threads' plural description for the interrupt message, such as
     *     {@code "readers"}
     */
    public static void joinAll(List<Future<Boolean>> futures, long seconds, String thread,
            String threads) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        for (Future<Boolean> future : futures) {
            long left = Math.max(0, deadline - System.nanoTime());
            try {
                future.get(left, TimeUnit.NANOSECONDS);
            } catch (TimeoutException late) {
                Verify.fail("a " + thread + " did not finish within " + seconds
                        + " seconds");
            } catch (ExecutionException failed) {
                Throwable cause = failed.getCause();
                Verify.fail("a " + thread + " failed with " + cause.getClass().getName()
                        + (cause instanceof AssertionError ? ": " + cause.getMessage() : ""),
                        Verify.valueFree(cause));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                Verify.fail("the check was interrupted while joining the " + threads, interrupted);
            }
        }
    }

    /**
     * Runs a body on one pool thread with the large stack of {@link #THREAD_STACK_BYTES} bytes and
     * waits until it ends. What the body throws reaches the caller as the same object, so a check
     * fails in the same way as on the calling thread.
     *
     * <p>For a check that nests hundreds of calls on one thread. How much stack a call takes
     * depends on what the virtual machine has compiled so far, so such a check can overflow the
     * default stack in some runs only.
     *
     * @param body the code to run on the thread
     * @param threadName the name given to the thread
     */
    public static void onLargeStack(Runnable body, String threadName) {
        ExecutorService pool = daemonPool(1, threadName);
        try {
            pool.submit(body).get();
        } catch (ExecutionException failed) {
            Throwable cause = failed.getCause();
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw (RuntimeException) cause;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            Verify.fail("the check was interrupted while waiting for its thread", interrupted);
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Yields the processor while a reader loop waits for a writer; used only in loops that wait
     * for another thread. The pause has no fixed length, so the readers keep overlapping the
     * writer on every operating system.
     */
    public static void spinWait() {
        Thread.yield();
    }
}

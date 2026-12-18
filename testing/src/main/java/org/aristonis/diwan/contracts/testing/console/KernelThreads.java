// --- about start ---
// desc: Runs the body of a kernel check on one large-stack daemon thread with a bounded join, so a
// deep chain of nested calls cannot overflow the stack of the calling thread.
// outline: KernelThreads, run, runWithin, startAndJoin
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;

/**
 * Runs the body of a kernel check on one pool thread of {@link ConcurrentRun} with its large stack
 * and waits for it within a fixed bound.
 *
 * <p>The depth checks nest up to 1024 calls on one thread, which a default stack cannot hold, and
 * a check that probes a wait uses the short probe bound. A timeout failure names the thread by
 * its fixed name, so a thread that does not stop can be found. A throwable thrown in the body is
 * kept by the future and rethrown at the join as an {@link AssertionError} that names the class
 * and never carries a value, so it is never dropped. The pool is shut down in every case. No
 * wait sleeps or measures elapsed time here.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class KernelThreads {

    private static final String THREAD = "kernel check thread named kernel-check";
    private static final String THREADS = "kernel check threads";
    private static final String POOL_NAME = "kernel-check";

    private KernelThreads() {}

    /**
     * Runs a body on one large-stack daemon thread and waits for it within the default join bound
     * of {@link ConcurrentRun#START_WAIT_SECONDS} seconds.
     *
     * @param body the code to run on the thread; not null
     * @throws AssertionError if the body throws, or does not finish within the bound
     */
    static void run(Runnable body) {
        runWithin(body, ConcurrentRun.START_WAIT_SECONDS);
    }

    /**
     * Runs a body on one large-stack daemon thread and waits for it within a given bound, such as
     * {@link ConcurrentRun#PROBE_WAIT_SECONDS} for a probe that must finish while the caller
     * waits.
     *
     * @param body the code to run on the thread; not null
     * @param seconds the longest wait for the body, in seconds
     * @throws AssertionError if the body throws, or does not finish within the bound
     */
    static void runWithin(Runnable body, long seconds) {
        ExecutorService pool = ConcurrentRun.daemonPool(1, POOL_NAME);
        try {
            startAndJoin(pool, body, seconds);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void startAndJoin(ExecutorService pool, Runnable body, long seconds) {
        Future<Boolean> future = pool.submit(() -> {
            body.run();
            return Boolean.TRUE;
        });
        List<Future<Boolean>> futures = new ArrayList<>();
        futures.add(future);
        ConcurrentRun.joinAll(futures, seconds, THREAD, THREADS);
    }
}

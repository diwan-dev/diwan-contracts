// --- about start ---
// desc: A step blocked on two latches so a check can hold one kernel call while another acts.
// outline: KernelHold, step, command, awaitEntered, release, entries, isReleased
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;

/**
 * The latch pair that a bootstrap step or a command body blocks on, so a check can hold one call
 * while another thread acts.
 *
 * <p>The held step counts down {@code entered} when it starts, counts the entry, then waits for
 * {@code release} within the start bound it was given. When the hold was built with a fault, the
 * step throws that fault after the release; otherwise it returns. A check releases the hold in
 * the same {@code finally} block that shuts its pool down, so a failing check never leaves a step
 * held.
 *
 * <p>Thread safety: every member is safe to call from any thread.
 */
final class KernelHold {

    private static final String NEVER_ENTERED = "the held step never started";
    private static final String NEVER_RELEASED = "the held step was never released";
    private static final String THREADS = "held step";

    private final CountDownLatch entered = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);
    private final AtomicInteger entries = new AtomicInteger();
    private final KernelWaits waits;
    private final KernelFaults.PlainFault afterRelease;

    /**
     * Creates a hold whose step returns normally once it is released.
     *
     * @param waits the wait limits of the check; its start limit bounds both waits of the hold
     */
    KernelHold(KernelWaits waits) {
        this(waits, null);
    }

    /**
     * Creates a hold whose step throws one fault once it is released.
     *
     * @param waits the wait limits of the check; its start limit bounds both waits of the hold
     * @param afterRelease the fault the step throws after the release; null for a step that
     *     returns normally
     */
    KernelHold(KernelWaits waits, KernelFaults.PlainFault afterRelease) {
        this.waits = waits;
        this.afterRelease = afterRelease;
    }

    /**
     * The held step: it marks its entry, waits for the release and then returns or throws the
     * given fault. A wait that passes the bound fails the check with a fixed message.
     *
     * @return the step, ready to be given to a scene as the bootstrap step
     */
    Runnable step() {
        return this::hold;
    }

    /**
     * The held step as a kit command body: it holds like {@link #step()}, then returns a status.
     *
     * @param status the status the command returns once the hold is released and no fault is set
     * @return the command body; never null
     */
    KitCommand command(int status) {
        return (List<String> arguments, PrintWriter output, PrintWriter errors) -> {
            hold();
            return status;
        };
    }

    /** Marks the entry, then waits for the release and throws the fault when one was given. */
    private void hold() {
        entries.incrementAndGet();
        entered.countDown();
        ConcurrentRun.awaitLatch(release, waits.startSeconds(), NEVER_RELEASED, THREADS);
        if (afterRelease != null) {
            throw afterRelease;
        }
    }

    /**
     * Waits until a thread has started the held step, within the start bound, and fails the check
     * when none did.
     */
    void awaitEntered() {
        ConcurrentRun.awaitLatch(entered, waits.startSeconds(), NEVER_ENTERED, THREADS);
    }

    /** Lets every held step go on; safe to call more than once. */
    void release() {
        release.countDown();
    }

    /**
     * Counts the times the held step started.
     *
     * @return the number of entries so far
     */
    int entries() {
        return entries.get();
    }

    /**
     * Tells whether the hold was released.
     *
     * @return true once {@link #release()} was called
     */
    boolean isReleased() {
        return release.getCount() == 0;
    }
}

// --- about start ---
// desc: The two wait limits of the kernel checks that hold a thread, so the kit's own tests of
// hanging kernels can use shorter ones.
// outline: KernelWaits, STANDARD, startSeconds, probeSeconds
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;

/**
 * The wait limits of the kernel checks that hold one thread while another acts.
 *
 * <p>Clients always get {@link #STANDARD}. Its limits are long on purpose, so a correct kernel on
 * a slow or loaded machine never fails a check. A kernel that hangs uses up the whole limit, so
 * the kit's own tests of such kernels pass shorter limits.
 *
 * <p>Thread safety: immutable and safe to use from any thread.
 */
final class KernelWaits {

    /** The limits every client gets. */
    static final KernelWaits STANDARD = new KernelWaits(
            ConcurrentRun.START_WAIT_SECONDS, ConcurrentRun.PROBE_WAIT_SECONDS);

    private final long startSeconds;
    private final long probeSeconds;

    /**
     * Creates a pair of limits.
     *
     * @param startSeconds the longest wait, in seconds, for a thread to start, to be released or
     *     to finish
     * @param probeSeconds the longest wait, in seconds, for a second unit that must run at the
     *     same time as the first
     */
    KernelWaits(long startSeconds, long probeSeconds) {
        this.startSeconds = startSeconds;
        this.probeSeconds = probeSeconds;
    }

    /**
     * Returns the limit for a thread to start, to be released or to finish.
     *
     * @return the limit in seconds
     */
    long startSeconds() {
        return startSeconds;
    }

    /**
     * Returns the limit for a second unit that must run at the same time as the first.
     *
     * @return the limit in seconds
     */
    long probeSeconds() {
        return probeSeconds;
    }
}

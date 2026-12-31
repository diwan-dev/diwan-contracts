// --- about start ---
// desc: Prints a failure with every cause and suppressed exception, and fails a check when a
// marker text appears in that printed trace, without printing the marker itself.
// outline: KitTrace, full, markerFree
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Objects;

/**
 * The trace printer of the kit: it prints a failure the way a test runner does, with every cause
 * and suppressed exception, so a value-leak check can search the whole trace.
 *
 * <p>A failure message names the check and what was searched, and never repeats the marker, so the
 * marker text cannot leak through the failure itself.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
public final class KitTrace {

    private KitTrace() {}

    /**
     * Prints a failure with its causes and suppressed exceptions, as a test runner shows it.
     *
     * @param failure the failure to print; not null
     * @return the full printed trace; never null
     * @throws NullPointerException if {@code failure} is {@code null}
     */
    public static String full(Throwable failure) {
        Objects.requireNonNull(failure, "failure");
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    /**
     * Fails the current check when the marker text appears anywhere in the full trace of a
     * failure.
     *
     * @param what the thing searched, named in the failure message; not null
     * @param failure the failure whose full trace is searched; not null
     * @param marker the text that must not appear in the trace; not null
     * @throws NullPointerException if any argument is {@code null}
     * @throws AssertionError if the marker appears in the full trace
     */
    public static void markerFree(String what, Throwable failure, String marker) {
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(marker, "marker");
        if (full(failure).contains(marker)) {
            Verify.fail(what + ": the failure trace carries a value it must not");
        }
    }
}

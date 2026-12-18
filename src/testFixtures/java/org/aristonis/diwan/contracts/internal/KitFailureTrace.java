// --- about start ---
// desc: Test helper that prints a failure with every cause and suppressed exception, to check
// that a value stays out of the whole trace.
// outline: KitFailureTrace, fullTrace, assertNoValue
// --- about end ---
package org.aristonis.diwan.contracts.internal;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Prints a failure with every cause and suppressed exception, to check that a value stays out of
 * the whole trace.
 *
 * <p>Thread safety: stateless; every method may be called from any thread.
 */
public final class KitFailureTrace {

    private KitFailureTrace() {}

    /**
     * Prints a failure the way a test runner does, with the causes and the suppressed exceptions.
     *
     * @param failure the failure to print
     * @return the full printed trace; never null
     */
    public static String fullTrace(Throwable failure) {
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    /**
     * Fails the test when a value appears anywhere in the full trace of a failure.
     *
     * @param failure the failure to search
     * @param value the text that must not appear
     */
    public static void assertNoValue(Throwable failure, String value) {
        assertFalse(fullTrace(failure).contains(value), "the trace carries a value it must not");
    }
}

// --- about start ---
// desc: Test-only reference failure policy of a console kernel: turns an Exception into a
// DiwanException, builds the failure line and sets the interrupt flag.
// outline: ReferenceFailures, exceptionPolicy, unknownCause, failureLine, foreignMessageInLine,
// interruptPolicy, errorPolicy
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.Collections;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;

/**
 * Test-only reference of how a console kernel turns a command failure into its result.
 *
 * <p>A kit kernel calls these steps from {@code call} and {@code handle}. Each step is a
 * package-private method that is not final, so a test can build a kernel with one defect: a
 * subclass overrides the step it breaks. The default of every step is the correct behaviour.
 *
 * <p>Errors are not handled by the failure steps.
 * {@link #errorPolicy(Error, PrintWriter, PrintWriter)} only flushes both writers and rethrows
 * the Error.
 *
 * <p>Thread safety: stateless; a test may share one instance.
 */
class ReferenceFailures {

    private static final String CAUSE_TYPE_KEY = "causeType";
    private static final String UNKNOWN_MESSAGE = "the command failed with an outside error";

    /**
     * Returns the DiwanException that {@code call} throws for a failure.
     *
     * <p>A DiwanException is returned as the same object. Any other Exception goes through
     * {@link #unknownCause(Exception)}.
     *
     * @param failure the Exception the command or bootstrap threw; never null
     * @return the DiwanException to throw; the same object when {@code failure} already is one
     */
    DiwanException exceptionPolicy(Exception failure) {
        if (failure instanceof DiwanException) {
            return (DiwanException) failure;
        }
        return unknownCause(failure);
    }

    /**
     * Wraps a foreign Exception as an UNKNOWN DiwanException that keeps it as the cause.
     *
     * @param cause the foreign Exception; never null
     * @return the UNKNOWN exception whose cause is {@code cause} and whose message holds no value
     */
    DiwanException unknownCause(Exception cause) {
        return new UnknownFailure(cause);
    }

    /**
     * Builds the one failure line that {@code handle} writes for a failure. Each line break of a
     * DiwanException message becomes one space.
     *
     * @param failure the Exception that ended the command; never null
     * @return the DiwanException message, or the foreign class name for any other Exception
     */
    String failureLine(Exception failure) {
        if (failure instanceof DiwanException) {
            return onOneLine(failure.getMessage());
        }
        return foreignMessageInLine(failure);
    }

    /**
     * Writes each line break of a message as one space.
     *
     * @param message the message of a DiwanException; never null
     * @return the message without a line break
     */
    String onOneLine(String message) {
        return message.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ');
    }

    /**
     * Returns the text a foreign Exception contributes to the failure line.
     *
     * @param failure the foreign Exception; never null
     * @return the class name of {@code failure}, never its message or any argument
     */
    String foreignMessageInLine(Exception failure) {
        return failure.getClass().getName();
    }

    /**
     * Sets the interrupt flag of the current thread when the failure is an InterruptedException.
     *
     * @param failure the Exception that ended the command; never null
     */
    void interruptPolicy(Exception failure) {
        if (failure instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Flushes both writers and rethrows the Error unchanged.
     *
     * @param error the Error that left the command; never null
     * @param output the output writer of the run; never null
     * @param errors the error writer of the run; never null
     * @throws Error always, the same {@code error}
     */
    void errorPolicy(Error error, PrintWriter output, PrintWriter errors) {
        output.flush();
        errors.flush();
        throw error;
    }

    private static final class UnknownFailure extends DiwanException {

        private static final long serialVersionUID = 1L;

        UnknownFailure(Exception cause) {
            super(DiwanCoreErrorCode.UNKNOWN, UNKNOWN_MESSAGE, causeType(cause), cause);
        }

        private static Map<String, Object> causeType(Exception cause) {
            return Collections.<String, Object>singletonMap(
                    CAUSE_TYPE_KEY, cause.getClass().getName());
        }
    }
}

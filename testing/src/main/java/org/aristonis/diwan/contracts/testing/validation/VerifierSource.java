// --- about start ---
// desc: The kit-controlled source of sighting counts that the verifier under test asks, with the
// two failure signals it must turn into the unavailable error.
// outline: timesSeen, Unreachable, ErrorAnswer
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

/**
 * The source of compromised values that the verifier under test asks, controlled by the kit.
 *
 * <p>The client's factory receives one source for each check and builds a verifier that asks it
 * for the count of a value. The kit decides what the source answers: a count, or one of the two
 * failure signals {@link Unreachable} and {@link ErrorAnswer}. The verifier must turn each signal
 * into a {@code DiwanContractsValidationVerifierUnavailableException} with the code
 * {@code VALIDATION_VERIFIER_UNAVAILABLE}, and
 * the new exception must carry nothing of the signal: no cause, no text and no value.
 *
 * <p>Both signals carry a marker text in their message and in their cause, so a verifier that
 * copies either one into its error is caught by the kit.
 *
 * <p>Thread safety: the kit uses a source from the thread that runs the check only; an
 * implementation of the verifier under test need not make the source safe to share.
 */
public interface VerifierSource {

    /**
     * Returns how many times the source has seen the value.
     *
     * @param value the candidate value, never {@code null}
     * @return the count of sightings, never negative
     * @throws Unreachable when the source cannot be reached
     * @throws ErrorAnswer when the source answers with an error
     */
    int timesSeen(CharSequence value);

    /**
     * The signal that the source cannot be reached, such as a refused connection or a timeout.
     *
     * <p>Thread safety: immutable after construction, safe to throw across threads.
     */
    final class Unreachable extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the signal with a marker in its message and in its cause.
         *
         * @param marker the text the verifier under test must never repeat
         */
        Unreachable(String marker) {
            super(marker, new IllegalStateException(marker));
        }
    }

    /**
     * The signal that the source answered with an error, such as an HTTP error status.
     *
     * <p>Thread safety: immutable after construction, safe to throw across threads.
     */
    final class ErrorAnswer extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /**
         * Creates the signal with a marker in its message and in its cause.
         *
         * @param marker the text the verifier under test must never repeat
         */
        ErrorAnswer(String marker) {
            super(marker, new IllegalStateException(marker));
        }
    }
}

// --- about start ---
// desc: Test-only signal that a hit source could not answer, raised by a fake source.
// outline: HitSourceUnreachable
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;

/**
 * Signals that a {@link HitSource} could not be reached or answered with an error.
 *
 * <p>The reference verifier turns this signal into a
 * {@link DiwanContractsValidationVerifierUnavailableException} with code
 * {@code VALIDATION_VERIFIER_UNAVAILABLE}. Any other runtime exception passes through unchanged.
 *
 * <p>Thread safety: immutable after construction (suppressed exceptions are added only before
 * it is thrown), safe to share and to throw across threads.
 */
public final class HitSourceUnreachable extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the signal without a message or a cause, so no detail can leak into a test failure.
     */
    public HitSourceUnreachable() {
        super();
    }

    /**
     * Creates the signal with a message and a cause, to prove that the verifier drops both.
     *
     * @param message the detail text a leaky source would carry
     * @param cause the underlying failure a leaky source would carry
     */
    public HitSourceUnreachable(String message, Throwable cause) {
        super(message, cause);
    }
}

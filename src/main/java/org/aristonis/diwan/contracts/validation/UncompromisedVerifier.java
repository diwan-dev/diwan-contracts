// --- about start ---
// desc: Hook that checks a value against a source of known compromised values.
// outline: verify
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;

/**
 * Checks whether a value has appeared in a source of compromised values too often.
 *
 * <p>A source is typically a breach corpus that counts how many times a value has leaked. The
 * contract does not say how the source is reached or how many times a value may appear; the
 * implementation decides that and reports only the answer.
 *
 * <ol>
 *   <li>{@code verify} returns {@code true} when the source has seen the value at most
 *       {@code threshold} times, and {@code false} when it has seen the value more often. Exactly
 *       {@code threshold} passes and {@code threshold + 1} fails.
 *   <li>A value of length 0 returns {@code false} without asking the source. The value {@code "0"}
 *       has length 1 and is asked like any other value.
 *   <li>A source that cannot be reached, or that answers with an error, makes the call throw
 *       {@link DiwanContractsValidationVerifierUnavailableException} with the code
 *       {@code VALIDATION_VERIFIER_UNAVAILABLE}. Every
 *       lookup failure (I/O, HTTP, timeout, error answer) maps to this one error; only a
 *       programmer error ({@link NullPointerException}, {@link IllegalArgumentException})
 *       propagates as itself. The exception carries no cause and no URL. The verifier never
 *       returns {@code true} in this case: a silent pass would accept a leaked password, so the
 *       implementation fails closed. A caller treats any exception from {@code verify} as a failed
 *       check, never as a pass, and never logs it or wraps it with a cause.
 *   <li>The implementation never keeps or logs the value, and it never sends the whole value to
 *       the source. Only the part the source needs leaves the process.
 * </ol>
 *
 * <p>This interface is a hook only. The contracts package holds no hashing and no network code;
 * an implementation in another package supplies both.
 *
 * <p>Thread safety: an implementation is safe for concurrent calls, so one instance can be a
 * shared singleton. Each call is independent. An implementation may cache answers if the cache is internally
 * synchronised.
 */
public interface UncompromisedVerifier {

    /**
     * Reports whether the value has been seen in the source at most {@code threshold} times.
     *
     * <p>The value is checked as given; no trimming or case folding happens here.
     *
     * @param value the candidate value, never {@code null}; a value of length 0 returns
     *     {@code false} without a source lookup
     * @param threshold the highest count that still passes, never negative
     * @return {@code true} when the source count is at most {@code threshold}, {@code false}
     *     when it is higher or the value is empty
     * @throws NullPointerException if {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code threshold} is negative
     * @throws DiwanContractsValidationVerifierUnavailableException with code
     *     {@code VALIDATION_VERIFIER_UNAVAILABLE} if the source
     *     cannot be reached or answers with an error, carrying no cause and no URL
     */
    boolean verify(CharSequence value, int threshold);
}

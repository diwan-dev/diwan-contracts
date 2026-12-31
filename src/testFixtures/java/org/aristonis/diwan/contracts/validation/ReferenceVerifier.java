// --- about start ---
// desc: Test verifier that applies the threshold rules of UncompromisedVerifier to a HitSource.
// outline: verify
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Objects;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;

/**
 * Reference implementation of {@link UncompromisedVerifier} for the contract tests.
 *
 * <p>The verifier asks its {@link HitSource} for a count and compares it with the threshold. It
 * never keeps or prints the value. Only {@link HitSourceUnreachable} is translated into a
 * {@link DiwanContractsValidationVerifierUnavailableException}; other runtime exceptions
 * propagate unchanged.
 *
 * <p>Thread safety: stateless apart from the final source reference; safe for concurrent calls
 * when the source is.
 */
public final class ReferenceVerifier implements UncompromisedVerifier {

    private final HitSource source;

    /**
     * Creates a verifier that asks the given source for counts.
     *
     * @param source the source of sighting counts, never {@code null}
     * @throws NullPointerException if {@code source} is {@code null}
     */
    public ReferenceVerifier(HitSource source) {
        this.source = Objects.requireNonNull(source, "source");
    }

    /**
     * Reports whether the value has been seen at most {@code threshold} times.
     *
     * @param value the candidate value, never {@code null}
     * @param threshold the highest count that still passes, never negative
     * @return {@code true} when the count is at most {@code threshold}, {@code false} otherwise
     *     or when the value is empty
     * @throws NullPointerException if {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code threshold} is negative
     * @throws DiwanContractsValidationVerifierUnavailableException with code
     *     {@code VALIDATION_VERIFIER_UNAVAILABLE} when the
     *     source is unreachable
     */
    @Override
    public boolean verify(CharSequence value, int threshold) {
        Objects.requireNonNull(value, "value");
        if (threshold < 0) {
            throw new IllegalArgumentException("threshold must not be negative");
        }
        if (value.length() == 0) {
            return false;
        }
        return isAtMost(countOf(value), threshold);
    }

    private int countOf(CharSequence value) {
        try {
            return source.timesSeen(value);
        } catch (HitSourceUnreachable unreachable) {
            throw new DiwanContractsValidationVerifierUnavailableException();
        }
    }

    private static boolean isAtMost(int count, int threshold) {
        return count <= threshold;
    }
}

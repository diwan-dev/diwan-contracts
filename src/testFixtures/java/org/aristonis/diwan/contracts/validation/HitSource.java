// --- about start ---
// desc: Test seam for the count of a value in a source of compromised values.
// outline: timesSeen
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Test seam that stands in for a source of compromised values, such as a breach corpus.
 *
 * <p>A test supplies a fake implementation that returns fixed counts or throws
 * {@link HitSourceUnreachable}, so the reference verifier runs without a network or a corpus.
 *
 * <p>Thread safety: the interface holds no state; each implementation documents its own thread
 * safety.
 */
public interface HitSource {

    /**
     * Returns how many times the source has seen the value.
     *
     * @param value the candidate value, never {@code null}
     * @return the count of sightings, never negative
     * @throws HitSourceUnreachable when the source cannot be reached or answers with an error
     */
    int timesSeen(CharSequence value);
}

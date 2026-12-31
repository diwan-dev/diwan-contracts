// --- about start ---
// desc: Keys and limit checks shared by the source and repository depth groups of the config kit.
// outline: requireLimitInRange, key, segment
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * Builds the keys of the depth checks and checks the limit an implementation reports, so the
 * source and repository depth groups use the same keys and the same range.
 *
 * <p>The first three segments are {@code a+b}, {@code x(1)} and {@code $1}, which a key check
 * built on a regular expression might count wrongly; the later ones are {@code s4}, {@code s5}
 * and so on.
 */
final class DepthKeys {

    private static final int MIN_LIMIT = 3;
    private static final int MAX_LIMIT = 1024;
    private static final String LIMIT_MESSAGE = "maxKeyDepth() is outside 3 to 1024";

    private DepthKeys() {}

    /**
     * Fails when a limit is outside the range the contract allows, before any key of that length
     * is built.
     *
     * @param limit the {@code maxKeyDepth()} of the implementation under test
     * @return the same {@code limit}
     * @throws AssertionError if {@code limit} is below 3 or above 1024
     */
    static int requireLimitInRange(int limit) {
        Verify.isTrue(limit >= MIN_LIMIT && limit <= MAX_LIMIT, LIMIT_MESSAGE);
        return limit;
    }

    /**
     * Builds a key of the given number of segments.
     *
     * @param segments the number of segments, at least 1
     * @return the dotted key, never {@code null}
     */
    static String key(int segments) {
        return key(segments, 0);
    }

    /**
     * Builds a key of the given number of segments with one empty segment.
     *
     * @param segments the number of segments, at least 1
     * @param emptyPosition the 1-based position left empty, or 0 for none
     * @return the dotted key, never {@code null}
     */
    static String key(int segments, int emptyPosition) {
        StringBuilder text = new StringBuilder();
        for (int position = 1; position <= segments; position++) {
            if (position > 1) {
                text.append('.');
            }
            text.append(position == emptyPosition ? "" : segment(position));
        }
        return text.toString();
    }

    /**
     * Gives the segment a key holds at one position.
     *
     * @param position the 1-based position
     * @return the segment text, never empty
     */
    static String segment(int position) {
        switch (position) {
            case 1:
                return "a+b";
            case 2:
                return "x(1)";
            case 3:
                return "$1";
            default:
                return "s" + position;
        }
    }
}

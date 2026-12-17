// --- about start ---
// desc: Key and list-shape rules every config implementation calls: key checks and segments.
// outline: requireKey, requirePrefix, segments, listSize
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;

/**
 * Checks configuration keys and prefixes and tests whether child names form a list.
 *
 * <p>This is the helper every implementation calls so the key and list rules stay one rule. The
 * dot is the only separator and a segment never contains a dot. A key with dots is always walked as
 * segments, one lookup per segment, and is never taken as a flat literal key. An empty segment is
 * rejected: the empty key, {@code a..b}, {@code .a} and {@code a.} are all malformed, and so is a
 * lone {@code .}, which holds two empty segments. A prefix follows the same rule, except that the
 * empty prefix is valid and names the top level.
 *
 * <p>The class holds no state and every method is safe to call from any thread.
 */
public final class ConfigKeys {

    private static final char SEPARATOR = '.';
    private static final String KEY = "key";
    private static final String PREFIX = "prefix";
    private static final String CHILD_NAMES = "childNames";

    private ConfigKeys() {
    }

    /**
     * Checks that a key is not empty and has no empty segment.
     *
     * @param key the key to check
     * @return the same {@code key}, unchanged
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     */
    public static String requireKey(String key) {
        Objects.requireNonNull(key, KEY);
        split(key);
        return key;
    }

    /**
     * Checks that a prefix is either empty or a key without an empty segment.
     *
     * @param prefix the prefix to check; the empty prefix names the top level
     * @return the same {@code prefix}, unchanged
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code prefix} is not empty and has an empty segment
     */
    public static String requirePrefix(String prefix) {
        Objects.requireNonNull(prefix, PREFIX);
        if (!prefix.isEmpty()) {
            split(prefix);
        }
        return prefix;
    }

    /**
     * Splits a checked key into its segments, in order.
     *
     * @param key the key to split
     * @return the segments of {@code key}, never empty, in an unmodifiable list
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     */
    public static List<String> segments(String key) {
        Objects.requireNonNull(key, KEY);
        return Collections.unmodifiableList(split(key));
    }

    /**
     * Tests whether child names are exactly the canonical indexes of a list and returns its size.
     *
     * <p>The names form a list when the set holds exactly {@code "0"} up to {@code "n-1"}, each
     * written as {@link Integer#toString(int)} writes it. A gap, a leading zero such as {@code
     * "01"}, a negative index, a non-numeric name and a non-ASCII digit all make the answer empty.
     * The empty set is a list of size 0. No name is parsed: the expected names are written out and
     * looked up, so a name that only looks like a number never matches.
     *
     * @param childNames the direct child names under one key
     * @return the number of elements, or empty when the names are not a list
     * @throws NullPointerException if {@code childNames} is {@code null}
     */
    public static OptionalInt listSize(Set<String> childNames) {
        Objects.requireNonNull(childNames, CHILD_NAMES);
        int size = childNames.size();
        for (int index = 0; index < size; index++) {
            if (!childNames.contains(Integer.toString(index))) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.of(size);
    }

    private static List<String> split(String key) {
        if (key.isEmpty()) {
            throw new DiwanContractsConfigKeyMalformedException(key);
        }
        List<String> parts = new ArrayList<>();
        int start = 0;
        while (true) {
            int separator = key.indexOf(SEPARATOR, start);
            int end = separator < 0 ? key.length() : separator;
            if (end == start) {
                throw new DiwanContractsConfigKeyMalformedException(key);
            }
            parts.add(key.substring(start, end));
            if (separator < 0) {
                return parts;
            }
            start = separator + 1;
        }
    }
}

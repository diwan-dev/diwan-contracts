// --- about start ---
// desc: Key and list-shape rules every config implementation calls: checks, depth, joins.
// outline: requireKey, requirePrefix, join, joinPrefix, segments, listSize, countSegments
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;

/**
 * Checks configuration keys and prefixes and tests whether child names form a list.
 *
 * <p>This is the helper every implementation calls so the key and list rules stay one rule. The
 * dot is the only separator and a segment never contains a dot. A key with dots is always walked as
 * segments, one lookup per segment, and is never taken as a flat literal key. An empty segment is
 * rejected: the empty key, {@code a..b}, {@code .a} and {@code a.} are all malformed, and so is a
 * lone {@code .}, which holds two empty segments. A prefix follows the same rule, except that the
 * empty prefix is valid and names the top level. A key or prefix also has a depth limit, the most
 * segments it may have: {@link ConfigSource#DEFAULT_MAX_KEY_DEPTH} for the one-argument checks and
 * the limit given for the two-argument checks. A key that is both malformed and too deep is
 * reported as malformed.
 *
 * <p>The class holds no state and every method is safe to call from any thread.
 */
public final class ConfigKeys {

    private static final char SEPARATOR = '.';
    private static final String KEY = "key";
    private static final String PREFIX = "prefix";
    private static final String CHILD = "child";
    private static final String CHILD_NAMES = "childNames";
    private static final String MAX_DEPTH = "maxDepth";

    /** The smallest limit of key segments a source may use; shared with {@link ConfigValues}. */
    static final int MIN_KEY_DEPTH = 3;

    /** The largest limit of key segments a source may use; shared with {@link ConfigValues}. */
    static final int MAX_KEY_DEPTH = 1024;

    private ConfigKeys() {
    }

    /**
     * Checks that a key is not empty, has no empty segment and is at most
     * {@link ConfigSource#DEFAULT_MAX_KEY_DEPTH} segments deep.
     *
     * @param key the key to check
     * @return the same {@code key}, unchanged
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if
     *     {@code key} has more segments than {@link ConfigSource#DEFAULT_MAX_KEY_DEPTH}
     */
    public static String requireKey(String key) {
        return requireKey(key, ConfigSource.DEFAULT_MAX_KEY_DEPTH);
    }

    /**
     * Checks that a key is not empty, has no empty segment and has at most {@code maxDepth}
     * segments.
     *
     * <p>One pass over the key refuses an empty segment and counts the segments without building
     * a list. The whole key is scanned for an empty segment before its depth is judged, so a key
     * that is both malformed and too deep is reported as malformed.
     *
     * @param key the key to check
     * @param maxDepth the most segments the key may have, from 3 to 1024
     * @return the same {@code key}, unchanged
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code maxDepth} is below 3 or above 1024
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if
     *     {@code key} has more segments than {@code maxDepth}
     */
    public static String requireKey(String key, int maxDepth) {
        Objects.requireNonNull(key, KEY);
        requireDepthLimit(maxDepth);
        requireDepth(countSegments(key), maxDepth);
        return key;
    }

    /**
     * Checks that a prefix is either empty or a key without an empty segment and at most
     * {@link ConfigSource#DEFAULT_MAX_KEY_DEPTH} segments deep.
     *
     * @param prefix the prefix to check; the empty prefix names the top level
     * @return the same {@code prefix}, unchanged
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code prefix} is not empty and has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if
     *     {@code prefix} has more segments than {@link ConfigSource#DEFAULT_MAX_KEY_DEPTH}
     */
    public static String requirePrefix(String prefix) {
        return requirePrefix(prefix, ConfigSource.DEFAULT_MAX_KEY_DEPTH);
    }

    /**
     * Checks that a prefix is either empty or a key without an empty segment and with at most
     * {@code maxDepth} segments.
     *
     * <p>The rules are those of {@link #requireKey(String, int)}, except that the empty prefix is
     * valid.
     *
     * @param prefix the prefix to check; the empty prefix names the top level
     * @param maxDepth the most segments the prefix may have, from 3 to 1024
     * @return the same {@code prefix}, unchanged
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws IllegalArgumentException if {@code maxDepth} is below 3 or above 1024
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code prefix} is not empty and has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if
     *     {@code prefix} has more segments than {@code maxDepth}
     */
    public static String requirePrefix(String prefix, int maxDepth) {
        Objects.requireNonNull(prefix, PREFIX);
        requireDepthLimit(maxDepth);
        if (!prefix.isEmpty()) {
            requireDepth(countSegments(prefix), maxDepth);
        }
        return prefix;
    }

    /**
     * Joins a snapshot prefix and a key into the full key.
     *
     * <p>The result is the key itself when the prefix is empty, else the prefix, a dot, the key.
     * No rule is checked here: an empty key under a non-empty prefix gives a key such as
     * {@code a.b.}, which {@link #requireKey(String)} reports as malformed.
     *
     * @param prefix the prefix of a snapshot; the empty prefix names the top level
     * @param key the key relative to the prefix
     * @return the full key
     * @throws NullPointerException if {@code prefix} or {@code key} is {@code null}
     */
    public static String join(String prefix, String key) {
        Objects.requireNonNull(prefix, PREFIX);
        Objects.requireNonNull(key, KEY);
        return prefix.isEmpty() ? key : prefix + SEPARATOR + key;
    }

    /**
     * Joins a snapshot prefix and a child prefix into the full prefix.
     *
     * <p>It works like {@link #join(String, String)}, but an empty child returns the prefix
     * itself, so asking a snapshot for the empty prefix gives the same prefix back. No rule is
     * checked here.
     *
     * @param prefix the prefix of a snapshot; the empty prefix names the top level
     * @param child the prefix relative to {@code prefix}; the empty child names the same level
     * @return the full prefix
     * @throws NullPointerException if {@code prefix} or {@code child} is {@code null}
     */
    public static String joinPrefix(String prefix, String child) {
        Objects.requireNonNull(prefix, PREFIX);
        Objects.requireNonNull(child, CHILD);
        if (child.isEmpty()) {
            return prefix;
        }
        return prefix.isEmpty() ? child : prefix + SEPARATOR + child;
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

    private static void requireDepthLimit(int maxDepth) {
        if (maxDepth < MIN_KEY_DEPTH || maxDepth > MAX_KEY_DEPTH) {
            throw new IllegalArgumentException(
                    MAX_DEPTH + " must be from " + MIN_KEY_DEPTH + " to " + MAX_KEY_DEPTH);
        }
    }

    private static void requireDepth(int segments, int maxDepth) {
        if (segments > maxDepth) {
            throw new DiwanContractsConfigKeyTooDeepException(maxDepth, segments);
        }
    }

    private static int countSegments(String key) {
        if (key.isEmpty()) {
            throw new DiwanContractsConfigKeyMalformedException(key);
        }
        int count = 0;
        int start = 0;
        while (true) {
            int separator = key.indexOf(SEPARATOR, start);
            int end = separator < 0 ? key.length() : separator;
            if (end == start) {
                throw new DiwanContractsConfigKeyMalformedException(key);
            }
            count++;
            if (separator < 0) {
                return count;
            }
            start = separator + 1;
        }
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

// --- about start ---
// desc: Test helpers for dotted data paths, list indexes, kept-list writes and map copies.
// outline: deepCopy, deepCopyMap, unmodifiableDeep, freeze, isConcrete, present, lookup, expand,
// indexOf, put, settle
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

/**
 * Path and copy helpers for the validation contract tests.
 *
 * <p>A path is a dotted string such as {@code tags.1.name}. Each segment is a map key or a list
 * index. A {@code *} segment in a rule key stands for each existing list item or map value at
 * that place, and {@link #expand} turns it into the concrete paths.
 *
 * <p>Thread safety: stateless; safe to call from any thread.
 */
public final class ReferencePaths {

    private static final String WILDCARD = "*";

    private static final String SEPARATOR_REGEX = "\\.";

    private static final char SEPARATOR = '.';

    private ReferencePaths() {
    }

    /**
     * Copies a value deeply: nested maps and lists are rebuilt, other values are shared.
     *
     * @param value the value to copy, may be null
     * @return the copy, null when the value is null
     */
    public static Object deepCopy(Object value) {
        if (value instanceof Map<?, ?>) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?>) {
            List<Object> copy = new ArrayList<>();
            for (Object item : (List<?>) value) {
                copy.add(deepCopy(item));
            }
            return copy;
        }
        return value;
    }

    /**
     * Copies a data map deeply.
     *
     * @param data the map to copy
     * @return the copy, never null
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> deepCopyMap(Map<String, Object> data) {
        Objects.requireNonNull(data, "data");
        return (Map<String, Object>) deepCopy(data);
    }

    /**
     * Copies a data map deeply and wraps every nested map and list as unmodifiable.
     *
     * @param data the map to copy
     * @return the unmodifiable copy, never null
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> unmodifiableDeep(Map<String, Object> data) {
        Objects.requireNonNull(data, "data");
        return (Map<String, Object>) freeze(deepCopy(data));
    }

    /**
     * Copies a value into unmodifiable maps and lists, keys and order kept; other values are
     * shared.
     *
     * @param value the value to copy, may be null
     * @return the unmodifiable copy, null when the value is null
     */
    static Object freeze(Object value) {
        if (value instanceof Map<?, ?>) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                copy.put(entry.getKey(), freeze(entry.getValue()));
            }
            return Collections.unmodifiableMap(copy);
        }
        if (value instanceof List<?>) {
            List<Object> copy = new ArrayList<>();
            for (Object item : (List<?>) value) {
                copy.add(freeze(item));
            }
            return Collections.unmodifiableList(copy);
        }
        return value;
    }

    /**
     * Tells whether a path names one field: no empty segment, a trailing dot included, and no
     * {@code *} segment.
     *
     * @param path the dotted path
     * @return true when the path is concrete
     */
    static boolean isConcrete(String path) {
        // The limit keeps trailing empty segments, which split drops by default.
        for (String segment : path.split(SEPARATOR_REGEX, -1)) {
            if (segment.isEmpty() || WILDCARD.equals(segment)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Tells whether a path leads to an existing entry, even one whose value is null.
     *
     * @param data the input data
     * @param path the dotted path
     * @return true when the path exists
     */
    public static boolean present(Map<String, Object> data, String path) {
        return present(data, path, ReferencePaths::indexOf);
    }

    /**
     * Tells whether a path leads to an existing entry, reading list indexes with the given reader.
     *
     * @param data the input data
     * @param path the dotted path
     * @param index the reader that turns a list segment into an index, negative when it is not one
     * @return true when the path exists
     */
    public static boolean present(Map<String, Object> data, String path,
            ToIntFunction<String> index) {
        Object current = data;
        for (String segment : path.split(SEPARATOR_REGEX)) {
            if (current instanceof Map<?, ?>) {
                Map<?, ?> map = (Map<?, ?>) current;
                if (!map.containsKey(segment)) {
                    return false;
                }
                current = map.get(segment);
            } else if (current instanceof List<?>) {
                List<?> list = (List<?>) current;
                int position = index.applyAsInt(segment);
                if (position < 0 || position >= list.size()) {
                    return false;
                }
                current = list.get(position);
            } else {
                return false;
            }
        }
        return true;
    }

    /**
     * Reads the value at a path.
     *
     * @param data the input data
     * @param path the dotted path
     * @return the value, null when the path is missing
     */
    public static Object lookup(Map<String, Object> data, String path) {
        return lookup(data, path, ReferencePaths::indexOf);
    }

    /**
     * Reads the value at a path, reading list indexes with the given reader.
     *
     * @param data the input data
     * @param path the dotted path
     * @param index the reader that turns a list segment into an index, negative when it is not one
     * @return the value, null when the path is missing
     */
    public static Object lookup(Map<String, Object> data, String path,
            ToIntFunction<String> index) {
        if (!present(data, path, index)) {
            return null;
        }
        Object current = data;
        for (String segment : path.split(SEPARATOR_REGEX)) {
            if (current instanceof Map<?, ?>) {
                current = ((Map<?, ?>) current).get(segment);
            } else {
                current = ((List<?>) current).get(index.applyAsInt(segment));
            }
        }
        return current;
    }

    /**
     * Expands each {@code *} segment of a rule key over the existing items.
     *
     * @param data the input data
     * @param ruleKey the rule key, may hold {@code *} segments
     * @return the concrete paths, empty when a wildcard has no item, the key itself when it has
     *     no wildcard; a path whose segments after a wildcard are missing is still returned
     */
    public static List<String> expand(Map<String, Object> data, String ruleKey) {
        return expand(data, ruleKey, ReferencePaths::indexOf);
    }

    /**
     * Expands each {@code *} segment of a rule key over the existing items, reading list indexes
     * with the given reader.
     *
     * @param data the input data
     * @param ruleKey the rule key, may hold {@code *} segments
     * @param index the reader that turns a list segment into an index, negative when it is not one
     * @return the concrete paths, empty when a wildcard has no item, the key itself when it has
     *     no wildcard; a path whose segments after a wildcard are missing is still returned
     */
    public static List<String> expand(Map<String, Object> data, String ruleKey,
            ToIntFunction<String> index) {
        List<String> segments = new ArrayList<>();
        Collections.addAll(segments, ruleKey.split(SEPARATOR_REGEX));
        List<String> result = new ArrayList<>();
        if (!segments.contains(WILDCARD)) {
            result.add(ruleKey);
            return result;
        }
        expandFrom(segments, 0, "", data, result, index);
        return result;
    }

    private static void expandFrom(List<String> segments, int position, String prefix,
            Object current, List<String> result, ToIntFunction<String> index) {
        if (position == segments.size()) {
            result.add(prefix);
            return;
        }
        String segment = segments.get(position);
        if (!WILDCARD.equals(segment)) {
            // A missing child still names a path: under items.*.x a scalar item gives a missing
            // items.0.x, which only implicit rules see; a later * over it expands to nothing.
            Object next = child(current, segment, index);
            expandFrom(segments, position + 1, join(prefix, segment), next, result, index);
            return;
        }
        if (current instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) current).entrySet()) {
                String key = String.valueOf(entry.getKey());
                expandFrom(segments, position + 1, join(prefix, key), entry.getValue(), result,
                        index);
            }
        } else if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            for (int item = 0; item < list.size(); item++) {
                expandFrom(segments, position + 1, join(prefix, String.valueOf(item)),
                        list.get(item), result, index);
            }
        }
    }

    private static final Object MISSING = new Object();

    private static Object child(Object current, String segment, ToIntFunction<String> index) {
        if (current instanceof Map<?, ?>) {
            Map<?, ?> map = (Map<?, ?>) current;
            return map.containsKey(segment) ? map.get(segment) : MISSING;
        }
        if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            int position = index.applyAsInt(segment);
            return position >= 0 && position < list.size() ? list.get(position) : MISSING;
        }
        return MISSING;
    }

    private static String join(String prefix, String segment) {
        return prefix.isEmpty() ? segment : prefix + SEPARATOR + segment;
    }

    /**
     * Reads a list index from a path segment: {@code 0} or digits without a leading zero.
     *
     * @param segment the path segment
     * @return the index, -1 when the segment is not plain digits or does not fit an int
     */
    public static int indexOf(String segment) {
        int length = segment.length();
        if (length == 0 || (length > 1 && segment.charAt(0) == '0')) {
            return -1;
        }
        for (int i = 0; i < length; i++) {
            char c = segment.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
        }
        try {
            return Integer.parseInt(segment);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Writes a value at a dotted path in the target, creating the missing parents. A parent that
     * is a list in the source becomes a private holder keyed by the original index, so items kept
     * from it stay in input order whatever the order of the writes; {@link #settle} turns each
     * holder into a list.
     *
     * @param source the input data the path was read from
     * @param target the tree to write into
     * @param path the dotted path
     * @param value the value to store
     * @throws IllegalArgumentException when a segment under a source list is not a list index
     */
    public static void put(Map<String, Object> source, Map<String, Object> target, String path,
            Object value) {
        String[] segments = path.split(SEPARATOR_REGEX);
        Object current = target;
        String prefix = "";
        for (int i = 0; i < segments.length; i++) {
            prefix = join(prefix, segments[i]);
            if (i == segments.length - 1) {
                store(current, segments[i], value);
                return;
            }
            Object next = fetch(current, segments[i]);
            if (!(next instanceof Map<?, ?>) && !(next instanceof KeptList)) {
                next = lookup(source, prefix) instanceof List<?>
                        ? new KeptList() : new LinkedHashMap<String, Object>();
                store(current, segments[i], next);
            }
            current = next;
        }
    }

    /**
     * Rebuilds a tree written with {@code put}, turning every kept list into a list of its
     * values in input order, so the kept items are numbered again from 0.
     *
     * @param tree the tree written with {@code put}
     * @return the rebuilt tree
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> settle(Map<String, Object> tree) {
        Objects.requireNonNull(tree, "tree");
        return (Map<String, Object>) settleNode(tree);
    }

    private static Object settleNode(Object node) {
        if (node instanceof KeptList) {
            List<Object> list = new ArrayList<>();
            for (Object item : ((KeptList) node).items.values()) {
                list.add(settleNode(item));
            }
            return list;
        }
        if (node instanceof Map<?, ?>) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) node).entrySet()) {
                copy.put(String.valueOf(entry.getKey()), settleNode(entry.getValue()));
            }
            return copy;
        }
        return node;
    }

    private static Object fetch(Object container, String segment) {
        if (container instanceof KeptList) {
            return ((KeptList) container).items.get(keptIndex(segment));
        }
        return ((Map<?, ?>) container).get(segment);
    }

    @SuppressWarnings("unchecked")
    private static void store(Object container, String segment, Object value) {
        if (container instanceof KeptList) {
            ((KeptList) container).items.put(keptIndex(segment), value);
            return;
        }
        ((Map<String, Object>) container).put(segment, value);
    }

    private static int keptIndex(String segment) {
        int position = indexOf(segment);
        if (position < 0) {
            throw new IllegalArgumentException("not a list index: " + segment);
        }
        return position;
    }

    /** Items kept from a source list, keyed by their original index. */
    private static final class KeptList {

        private final Map<Integer, Object> items = new TreeMap<>();
    }
}

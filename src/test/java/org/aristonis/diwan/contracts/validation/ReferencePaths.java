// --- about start ---
// desc: Test helpers for dotted data paths, wildcard expansion and deep copies of input maps.
// outline: deepCopy, deepCopyMap, unmodifiableDeep, present, lookup, expand, put
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Path and copy helpers for the validation contract tests.
 *
 * <p>A path is a dotted string such as {@code tags.1.name}. Each segment is a map key or a list
 * index. A {@code *} segment in a rule key stands for each existing list item or map value at
 * that place, and {@link #expand} turns it into the concrete paths.
 *
 * <p>Thread safety: stateless; safe to call from any thread.
 */
final class ReferencePaths {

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
    static Object deepCopy(Object value) {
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
    static Map<String, Object> deepCopyMap(Map<String, Object> data) {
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
    static Map<String, Object> unmodifiableDeep(Map<String, Object> data) {
        Objects.requireNonNull(data, "data");
        return (Map<String, Object>) freeze(data);
    }

    private static Object freeze(Object value) {
        if (value instanceof Map<?, ?>) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                copy.put(String.valueOf(entry.getKey()), freeze(entry.getValue()));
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
     * Tells whether a path leads to an existing entry, even one whose value is null.
     *
     * @param data the input data
     * @param path the dotted path
     * @return true when the path exists
     */
    static boolean present(Map<String, Object> data, String path) {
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
                int index = indexOf(segment);
                if (index < 0 || index >= list.size()) {
                    return false;
                }
                current = list.get(index);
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
    static Object lookup(Map<String, Object> data, String path) {
        if (!present(data, path)) {
            return null;
        }
        Object current = data;
        for (String segment : path.split(SEPARATOR_REGEX)) {
            if (current instanceof Map<?, ?>) {
                current = ((Map<?, ?>) current).get(segment);
            } else {
                current = ((List<?>) current).get(indexOf(segment));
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
     *     no wildcard
     */
    static List<String> expand(Map<String, Object> data, String ruleKey) {
        List<String> segments = new ArrayList<>();
        Collections.addAll(segments, ruleKey.split(SEPARATOR_REGEX));
        List<String> result = new ArrayList<>();
        if (!segments.contains(WILDCARD)) {
            result.add(ruleKey);
            return result;
        }
        expandFrom(data, segments, 0, "", data, result);
        return result;
    }

    private static void expandFrom(Map<String, Object> root, List<String> segments, int position,
            String prefix, Object current, List<String> result) {
        if (position == segments.size()) {
            result.add(prefix);
            return;
        }
        String segment = segments.get(position);
        if (!WILDCARD.equals(segment)) {
            Object next = child(current, segment);
            if (next == MISSING) {
                return;
            }
            expandFrom(root, segments, position + 1, join(prefix, segment), next, result);
            return;
        }
        if (current instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) current).entrySet()) {
                String key = String.valueOf(entry.getKey());
                expandFrom(root, segments, position + 1, join(prefix, key), entry.getValue(),
                        result);
            }
        } else if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            for (int index = 0; index < list.size(); index++) {
                expandFrom(root, segments, position + 1, join(prefix, String.valueOf(index)),
                        list.get(index), result);
            }
        }
    }

    private static final Object MISSING = new Object();

    private static Object child(Object current, String segment) {
        if (current instanceof Map<?, ?>) {
            Map<?, ?> map = (Map<?, ?>) current;
            return map.containsKey(segment) ? map.get(segment) : MISSING;
        }
        if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            int index = indexOf(segment);
            return index >= 0 && index < list.size() ? list.get(index) : MISSING;
        }
        return MISSING;
    }

    private static String join(String prefix, String segment) {
        return prefix.isEmpty() ? segment : prefix + SEPARATOR + segment;
    }

    private static int indexOf(String segment) {
        try {
            return Integer.parseInt(segment);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Writes a value at a dotted path, creating nested maps for the missing parents.
     *
     * @param target the map to write into
     * @param path the dotted path
     * @param value the value to store
     */
    @SuppressWarnings("unchecked")
    static void put(Map<String, Object> target, String path, Object value) {
        String[] segments = path.split(SEPARATOR_REGEX);
        Map<String, Object> current = target;
        for (int i = 0; i < segments.length - 1; i++) {
            Object next = current.get(segments[i]);
            if (!(next instanceof Map<?, ?>)) {
                next = new LinkedHashMap<String, Object>();
                current.put(segments[i], next);
            }
            current = (Map<String, Object>) next;
        }
        current.put(segments[segments.length - 1], value);
    }
}

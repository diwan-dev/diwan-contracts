// --- about start ---
// desc: An immutable nested tree of config values, replaced whole on each write, for test
// repositories.
// outline: ConfigTree, EMPTY, Kind, with, withList, textAt, childNames, has, kindAt, listValues,
// toMap
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;

/**
 * An immutable tree of config values, the shape a test repository keeps behind a volatile
 * reference.
 *
 * <p>A node is a branch (an unmodifiable map with keys in natural {@link String} order), a scalar,
 * a stored {@code null}, or a stored unmodifiable {@link List}. A write builds a new tree that
 * copies only the nodes along the path and shares every other node with the old tree, so a tree
 * already handed out never changes. A stored list reads as indexed children, the same as a branch
 * whose names are {@code "0"} up to {@code "n-1"}.
 */
final class ConfigTree {

    /** The tree that holds nothing. */
    static final ConfigTree EMPTY = new ConfigTree(Collections.emptyMap());

    private static final Object ABSENT = new Object();

    private final Map<String, Object> root;

    private ConfigTree(Map<String, Object> root) {
        this.root = root;
    }

    /** What a key holds. */
    enum Kind {
        /** Nothing is stored at the key. */
        MISSING,
        /** A single non-null value. */
        SCALAR,
        /** A stored {@code null}. */
        NULL_VALUE,
        /** A stored list, or a branch whose children are the indexes 0 to n-1 holding scalars. */
        LIST,
        /** A key with other children. */
        BRANCH
    }

    /**
     * Builds the tree that results from storing a value at a path.
     *
     * @param segments the path, never empty
     * @param value the value to store; already validated and immutable, or {@code null}
     * @return a new tree; this tree is not changed
     * @throws DiwanContractsConfigSetConflictException if a single value, a stored
     *     {@code null} or a stored list lies on the path above the last segment, or the last
     *     segment is a key that has children
     */
    ConfigTree with(List<String> segments, Object value) {
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("segments must not be empty");
        }
        return new ConfigTree(put(root, segments, 0, value, false));
    }

    /**
     * Builds the tree that results from storing a list at a path, replacing a branch of indexed
     * scalars that already lies there.
     *
     * @param segments the path, never empty
     * @param elements the list to store; already validated and immutable
     * @return a new tree; this tree is not changed
     * @throws DiwanContractsConfigSetConflictException if a single value, a stored
     *     {@code null} or a stored list lies on the path above the last segment, or the last
     *     segment is a branch that does not read as a list
     */
    ConfigTree withList(List<String> segments, List<Object> elements) {
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("segments must not be empty");
        }
        return new ConfigTree(put(root, segments, 0, elements, true));
    }

    /**
     * Reads the text of a scalar.
     *
     * @param segments the path; empty means the root
     * @return the text, or empty for a missing key, a stored {@code null}, a list or a branch
     */
    Optional<String> textAt(List<String> segments) {
        Object found = find(segments);
        if (found == ABSENT || found == null || found instanceof Map || found instanceof List) {
            return Optional.empty();
        }
        return Optional.of(ConfigValues.nativeText(String.join(".", segments), found));
    }

    /**
     * Lists the direct child names of a key.
     *
     * @param segments the path; empty means the root
     * @return the keys of a branch in sorted order, {@code "0"} to {@code "n-1"} for a stored list,
     *     otherwise an empty set; unmodifiable
     */
    Set<String> childNames(List<String> segments) {
        Object found = find(segments);
        if (found instanceof Map<?, ?> branch) {
            return Collections.unmodifiableSet(new LinkedHashSet<>(keysOf(branch)));
        }
        if (found instanceof List<?> list) {
            Set<String> names = new LinkedHashSet<>();
            for (int index = 0; index < list.size(); index++) {
                names.add(Integer.toString(index));
            }
            return Collections.unmodifiableSet(names);
        }
        return Collections.emptySet();
    }

    /**
     * Tests whether a key holds anything.
     *
     * @param segments the path; empty means the root
     * @return {@code true} for a branch, a list, a scalar and a stored {@code null}
     */
    boolean has(List<String> segments) {
        return find(segments) != ABSENT;
    }

    /**
     * Tells what a key holds.
     *
     * @param segments the path; empty means the root
     * @return the kind of the node
     */
    Kind kindAt(List<String> segments) {
        Object found = find(segments);
        if (found == ABSENT) {
            return Kind.MISSING;
        }
        if (found == null) {
            return Kind.NULL_VALUE;
        }
        if (found instanceof List) {
            return Kind.LIST;
        }
        if (found instanceof Map<?, ?> branch) {
            return isIndexedScalars(branch) ? Kind.LIST : Kind.BRANCH;
        }
        return Kind.SCALAR;
    }

    /**
     * Reads the elements of a list.
     *
     * @param segments the path of a key whose kind is {@link Kind#LIST}
     * @return the elements in index order, in an unmodifiable list
     * @throws IllegalArgumentException if the key is not a list
     */
    List<Object> listValues(List<String> segments) {
        Object found = find(segments);
        if (found instanceof List<?> list) {
            return Collections.unmodifiableList(new ArrayList<Object>(list));
        }
        if (found instanceof Map<?, ?> branch && isIndexedScalars(branch)) {
            List<Object> values = new ArrayList<>();
            for (int index = 0; index < branch.size(); index++) {
                values.add(branch.get(Integer.toString(index)));
            }
            return Collections.unmodifiableList(values);
        }
        throw new IllegalArgumentException("not a list: " + String.join(".", segments));
    }

    /**
     * Returns the whole tree as nested data.
     *
     * @return the nested map with keys in sorted order, stored nulls present, scalars as stored and
     *     lists as unmodifiable lists; unmodifiable at every level
     */
    Map<String, Object> toMap() {
        return root;
    }

    private static Map<String, Object> put(
            Map<String, Object> node,
            List<String> segments,
            int depth,
            Object value,
            boolean isListReplace) {
        String name = segments.get(depth);
        boolean isLast = depth == segments.size() - 1;
        boolean isPresent = node.containsKey(name);
        Object existing = node.get(name);
        Object replacement;
        if (isLast) {
            boolean isReplaceable =
                    isListReplace && existing instanceof Map<?, ?> branch && isIndexedScalars(branch);
            if (existing instanceof Map && !isReplaceable) {
                throw new DiwanContractsConfigSetConflictException(String.join(".", segments));
            }
            replacement = value;
        } else {
            if (isPresent && !(existing instanceof Map)) {
                throw new DiwanContractsConfigSetConflictException(String.join(".", segments));
            }
            replacement = put(branchOrEmpty(existing), segments, depth + 1, value, isListReplace);
        }
        Map<String, Object> copy = new TreeMap<>(node);
        copy.put(name, replacement);
        return Collections.unmodifiableMap(copy);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> branchOrEmpty(Object node) {
        return node instanceof Map ? (Map<String, Object>) node : Collections.emptyMap();
    }

    private Object find(List<String> segments) {
        Object current = root;
        for (String name : segments) {
            current = child(current, name);
            if (current == ABSENT) {
                return ABSENT;
            }
        }
        return current;
    }

    private static Object child(Object node, String name) {
        if (node instanceof Map<?, ?> branch) {
            return branch.containsKey(name) ? branch.get(name) : ABSENT;
        }
        if (node instanceof List<?> list) {
            for (int index = 0; index < list.size(); index++) {
                if (Integer.toString(index).equals(name)) {
                    return list.get(index);
                }
            }
        }
        return ABSENT;
    }

    private static boolean isIndexedScalars(Map<?, ?> branch) {
        OptionalInt size = ConfigKeys.listSize(keysOf(branch));
        if (size.isEmpty() || size.getAsInt() == 0) {
            return false;
        }
        for (Object child : branch.values()) {
            if (child == null || child instanceof Map || child instanceof List) {
                return false;
            }
        }
        return true;
    }

    private static Set<String> keysOf(Map<?, ?> branch) {
        Set<String> names = new LinkedHashSet<>();
        for (Object name : branch.keySet()) {
            names.add((String) name);
        }
        return names;
    }
}

// --- about start ---
// desc: An immutable nested tree of config values, replaced whole on each write, for test
// repositories; maps keep write order and a node a write creates at index 0 is a list.
// outline: ConfigTree, EMPTY, Kind, with, withList, textAt, childNames, has, kindAt,
// listValues, toMap
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;

/**
 * An immutable tree of config values, the shape a test repository keeps behind a volatile
 * reference.
 *
 * <p>A node is a branch (an unmodifiable map with keys in write order), a scalar, a stored
 * {@code null}, or a stored unmodifiable {@link List}. A write builds a new tree that copies only
 * the nodes along the path and shares every other node with the old tree, so a tree already handed
 * out never changes; a stored list is copied, never edited in place. A stored list reads as
 * indexed children, the same as a branch whose names are {@code "0"} up to {@code "n-1"} in any
 * order.
 *
 * <p>A node that a write creates is a list when its one key is {@code 0} and it holds a scalar,
 * else a map. A list never holds a map: a key below a list index, stored or created, is refused. A
 * write directly below a stored list is an index write. A batch is built by chaining {@code
 * with}, one write after the other on the tree the last one returned.
 */
final class ConfigTree {

    /** The tree that holds nothing. */
    static final ConfigTree EMPTY = new ConfigTree(Collections.emptyMap());

    private static final Object ABSENT = new Object();
    private static final int MAX_INDEX_DIGITS = 10;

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
     * @throws DiwanContractsConfigSetConflictException if a single value or a stored
     *     {@code null} lies on the path, or a stored list lies above the last segment and the key
     *     is not an index it accepts
     * @throws DiwanContractsConfigUnsupportedValueException if the key is below a list index,
     *     stored or created by this write, or is directly below a stored list and the value is not
     *     a list element
     */
    ConfigTree with(List<String> segments, Object value) {
        return apply(segments, value, false);
    }

    /**
     * Builds the tree that results from storing a list at a path, replacing what lies there.
     *
     * @param segments the path, never empty
     * @param elements the list to store; already validated and immutable
     * @return a new tree; this tree is not changed
     * @throws DiwanContractsConfigSetConflictException if a single value, a stored
     *     {@code null} lies on the path above the last segment, or the last segment is below a
     *     stored list
     * @throws DiwanContractsConfigUnsupportedValueException if the key is below a list index
     */
    ConfigTree withList(List<String> segments, List<Object> elements) {
        return apply(segments, elements, true);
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
     * @return the keys of a branch or the index names {@code "0"} to {@code "n-1"} of a stored
     *     list, both in natural {@link String} order, otherwise an empty set; unmodifiable
     */
    Set<String> childNames(List<String> segments) {
        Object found = find(segments);
        if (found instanceof Map<?, ?> branch) {
            // Only the key listing is sorted; the stored map keeps its write order.
            return Collections.unmodifiableSet(new LinkedHashSet<>(new TreeSet<>(keysOf(branch))));
        }
        if (found instanceof List<?> list) {
            Set<String> names = new TreeSet<>();
            for (int index = 0; index < list.size(); index++) {
                names.add(Integer.toString(index));
            }
            return Collections.unmodifiableSet(new LinkedHashSet<>(names));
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
     * @return the nested map with keys in write order, stored nulls present, scalars as stored and
     *     lists as unmodifiable lists; unmodifiable at every level
     */
    Map<String, Object> toMap() {
        return root;
    }

    private ConfigTree apply(List<String> segments, Object value, boolean isListValue) {
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("segments must not be empty");
        }
        MapDraft top = new MapDraft(new LinkedHashMap<>(root), false);
        write(top, segments, 0, value, isListValue);
        return new ConfigTree(freezeMap(top));
    }

    /** A map being changed by the current call; it is never a stored node. */
    private static final class MapDraft {
        private final Map<String, Object> children;
        private final boolean isFresh;

        MapDraft(Map<String, Object> children, boolean isFresh) {
            this.children = children;
            this.isFresh = isFresh;
        }
    }

    /** A copy of a stored list being changed by the current call. */
    private static final class ListDraft {
        private final List<Object> items;

        ListDraft(List<Object> items) {
            this.items = items;
        }
    }

    private static Object write(
            Object node, List<String> segments, int depth, Object value, boolean isListValue) {
        if (depth == segments.size()) {
            return value;
        }
        if (node == ABSENT) {
            return create(segments, depth, value);
        }
        if (node instanceof Map || node instanceof MapDraft) {
            MapDraft draft = draftOf(node);
            String name = segments.get(depth);
            Object child = draft.children.containsKey(name) ? draft.children.get(name) : ABSENT;
            draft.children.put(name, write(child, segments, depth + 1, value, isListValue));
            return draft;
        }
        if (node instanceof List || node instanceof ListDraft) {
            if (depth < segments.size() - 1 && indexOf(segments.get(depth)) >= 0) {
                throw belowListIndex(segments);
            }
            return writeIndex(listDraftOf(node), segments, depth, value, isListValue);
        }
        throw new DiwanContractsConfigSetConflictException(String.join(".", segments));
    }

    private static ListDraft writeIndex(
            ListDraft list, List<String> segments, int depth, Object value, boolean isListValue) {
        String key = String.join(".", segments);
        if (depth != segments.size() - 1) {
            throw new DiwanContractsConfigSetConflictException(key);
        }
        if (isListValue) {
            throw new DiwanContractsConfigUnsupportedValueException(key, "List");
        }
        ConfigValues.checkElement(key, value);
        int index = indexOf(segments.get(depth));
        if (index < 0 || index > list.items.size()) {
            throw new DiwanContractsConfigSetConflictException(key);
        }
        if (index == list.items.size()) {
            list.items.add(value);
        } else {
            list.items.set(index, value);
        }
        return list;
    }

    /** Parses a plain ASCII index with no sign or leading zero; {@code -1} if it is not one. */
    private static int indexOf(String name) {
        int length = name.length();
        if (length == 0 || length > MAX_INDEX_DIGITS || (length > 1 && name.charAt(0) == '0')) {
            return -1;
        }
        for (int position = 0; position < length; position++) {
            char digit = name.charAt(position);
            if (digit < '0' || digit > '9') {
                return -1;
            }
        }
        long index = Long.parseLong(name);
        return index > Integer.MAX_VALUE ? -1 : (int) index;
    }

    private static DiwanContractsConfigUnsupportedValueException belowListIndex(
            List<String> segments) {
        return new DiwanContractsConfigUnsupportedValueException(
                String.join(".", segments), "Map");
    }

    private static Object create(List<String> segments, int depth, Object value) {
        if (depth == segments.size()) {
            return value;
        }
        if (segments.get(depth).equals("0")) {
            if (depth < segments.size() - 1) {
                throw belowListIndex(segments);
            }
            ConfigValues.checkElement(String.join(".", segments), value);
        }
        Map<String, Object> children = new LinkedHashMap<>();
        children.put(segments.get(depth), create(segments, depth + 1, value));
        return new MapDraft(children, true);
    }

    @SuppressWarnings("unchecked")
    private static MapDraft draftOf(Object node) {
        if (node instanceof MapDraft draft) {
            return draft;
        }
        return new MapDraft(new LinkedHashMap<>((Map<String, Object>) node), false);
    }

    private static ListDraft listDraftOf(Object node) {
        if (node instanceof ListDraft draft) {
            return draft;
        }
        return new ListDraft(new ArrayList<>((List<?>) node));
    }

    private static Map<String, Object> freezeMap(MapDraft top) {
        Object frozen = freeze(top);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) frozen;
        return map;
    }

    private static Object freeze(Object node) {
        if (node instanceof ListDraft list) {
            return Collections.unmodifiableList(new ArrayList<>(list.items));
        }
        if (!(node instanceof MapDraft draft)) {
            return node;
        }
        Map<String, Object> frozen = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : draft.children.entrySet()) {
            frozen.put(entry.getKey(), freeze(entry.getValue()));
        }
        if (draft.isFresh && frozen.size() == 1 && frozen.containsKey("0")) {
            return Collections.unmodifiableList(new ArrayList<>(frozen.values()));
        }
        return Collections.unmodifiableMap(frozen);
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

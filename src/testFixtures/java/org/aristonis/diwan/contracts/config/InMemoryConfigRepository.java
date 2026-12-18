// --- about start ---
// desc: A tree-backed ConfigRepository for tests; the reference implementation of the contract.
// outline: InMemoryConfigRepository, maxKeyDepth, get, keys, getStringList, snapshot, has, set,
// setAll, prepend, push, toMap, toString, TreeSnapshot
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;

/**
 * A test repository that keeps an immutable {@link ConfigTree} behind a {@code volatile} field.
 *
 * <p>Readers take the field once and need no lock. Writers run one after the other under a single
 * lock and replace the whole tree, so a read sees the state before a write or the state after it.
 * {@code set} and {@code setAll} copy the caller's value once and validate the copy before the
 * lock is taken. The class is public and not final, so a kit test can extend it to break one rule.
 * It is a fixture of the tests and is never published.
 */
public class InMemoryConfigRepository implements ConfigRepository {

    private final Object writeLock = new Object();
    private final int maxKeyDepth;
    private volatile ConfigTree root = ConfigTree.EMPTY;

    /** Creates a repository with the default key depth limit. */
    public InMemoryConfigRepository() {
        this(DEFAULT_MAX_KEY_DEPTH);
    }

    /**
     * Creates a repository with its own key depth limit.
     *
     * @param maxKeyDepth the most segments a key may have, from 3 to 1024
     * @throws IllegalArgumentException if {@code maxKeyDepth} is below 3 or above 1024
     */
    public InMemoryConfigRepository(int maxKeyDepth) {
        if (maxKeyDepth < 3 || maxKeyDepth > 1024) {
            throw new IllegalArgumentException("maxKeyDepth must be 3..1024: " + maxKeyDepth);
        }
        this.maxKeyDepth = maxKeyDepth;
    }

    @Override
    public int maxKeyDepth() {
        return maxKeyDepth;
    }

    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        return root.textAt(ConfigKeys.segments(key));
    }

    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix, maxKeyDepth());
        List<String> head = prefix.isEmpty() ? List.of() : ConfigKeys.segments(prefix);
        return root.childNames(head);
    }

    @Override
    public List<String> getStringList(String key) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        // One snapshot: every read below uses this reference, never the field.
        ConfigTree snapshot = root;
        List<String> segments = ConfigKeys.segments(key);
        if (snapshot.textAt(segments).isPresent()) {
            throw new DiwanContractsConfigNotAListException(key);
        }
        Set<String> names = snapshot.childNames(segments);
        if (names.isEmpty()) {
            return Collections.emptyList();
        }
        OptionalInt size = ConfigKeys.listSize(names);
        if (size.isEmpty()) {
            throw new DiwanContractsConfigNotAListException(key);
        }
        List<String> elements = new ArrayList<>(size.getAsInt());
        for (int index = 0; index < size.getAsInt(); index++) {
            List<String> child = new ArrayList<>(segments);
            child.add(Integer.toString(index));
            // A child without text is a branch or a stored null: both leave a hole in the list.
            elements.add(
                    snapshot.textAt(child)
                            .orElseThrow(() -> new DiwanContractsConfigNotAListException(key)));
        }
        return Collections.unmodifiableList(elements);
    }

    @Override
    public ConfigSource snapshot(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        ConfigKeys.requirePrefix(prefix, maxKeyDepth());
        // The field is read once: a second read later would be a live view of the repository.
        return new TreeSnapshot(root, prefix, maxKeyDepth());
    }

    @Override
    public boolean has(String key) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        return root.has(ConfigKeys.segments(key));
    }

    @Override
    public void set(String key, Object value) {
        Objects.requireNonNull(key, "key");
        List<String> segments = checkedPath(key, value);
        Object copy = ConfigValues.copyForSet(key, value);
        synchronized (writeLock) {
            root = root.with(segments, copy);
        }
    }

    @Override
    public void setAll(Map<String, ?> values) {
        Objects.requireNonNull(values, "values");
        Map<String, Object> copy = new LinkedHashMap<>(values);
        Map<String, List<String>> paths = new LinkedHashMap<>();
        Map<String, Object> stored = new LinkedHashMap<>();
        // Entry values first, then clashes inside the map, then the entries in order against the
        // state: each one is shaped as a single set would be, on a working tree, and one swap
        // follows, so a refused call stores nothing.
        for (Map.Entry<String, Object> entry : copy.entrySet()) {
            String key = entry.getKey();
            paths.put(key, checkedPath(key, entry.getValue()));
            stored.put(key, ConfigValues.copyForSet(key, entry.getValue()));
        }
        requireNoClash(paths);
        synchronized (writeLock) {
            ConfigTree working = root;
            for (Map.Entry<String, List<String>> path : paths.entrySet()) {
                working = working.with(path.getValue(), stored.get(path.getKey()));
            }
            root = working;
        }
    }

    @Override
    public void prepend(String key, Object value) {
        change(key, value, true);
    }

    @Override
    public void push(String key, Object value) {
        change(key, value, false);
    }

    @Override
    public Map<String, Object> toMap() {
        return root.toMap();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[keys=" + root.toMap().size() + "]";
    }

    private void change(String key, Object value, boolean isFirst) {
        Objects.requireNonNull(key, "key");
        // The stored element sits one level below the key, so a key at the limit cannot take it.
        List<String> segments = checkedPath(key, List.of());
        Object element = ConfigValues.checkElement(key, value);
        synchronized (writeLock) {
            ConfigTree current = root;
            List<Object> elements = new ArrayList<>();
            switch (current.kindAt(segments)) {
                case MISSING:
                    break;
                case LIST:
                    elements.addAll(current.listValues(segments));
                    break;
                default:
                    throw new DiwanContractsConfigNotAListException(key);
            }
            elements.add(isFirst ? 0 : elements.size(), element);
            root = current.withList(segments, Collections.unmodifiableList(elements));
        }
    }

    private List<String> checkedPath(String key, Object value) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        List<String> segments = ConfigKeys.segments(key);
        if (value instanceof List && segments.size() >= maxKeyDepth()) {
            throw new DiwanContractsConfigKeyTooDeepException(
                    maxKeyDepth(), segments.size() + 1);
        }
        return segments;
    }

    private static void requireNoClash(Map<String, List<String>> paths) {
        Set<String> keys = new HashSet<>(paths.keySet());
        for (Map.Entry<String, List<String>> path : paths.entrySet()) {
            List<String> segments = path.getValue();
            StringBuilder prefix = new StringBuilder();
            for (int depth = 0; depth < segments.size() - 1; depth++) {
                if (depth > 0) {
                    prefix.append('.');
                }
                prefix.append(segments.get(depth));
                if (keys.contains(prefix.toString())) {
                    throw new DiwanContractsConfigKeysClashException(
                            path.getKey(), prefix.toString());
                }
            }
        }
    }

    /** A read-only source over one fixed tree, narrowed to the branch at its prefix. */
    private static final class TreeSnapshot implements ConfigSource {

        private final ConfigTree tree;
        private final String prefix;
        private final int maxKeyDepth;

        TreeSnapshot(ConfigTree tree, String prefix, int maxKeyDepth) {
            this.tree = tree;
            this.prefix = prefix;
            this.maxKeyDepth = maxKeyDepth;
        }

        @Override
        public int maxKeyDepth() {
            return maxKeyDepth;
        }

        @Override
        public String prefix() {
            return prefix;
        }

        @Override
        public Optional<String> get(String key) {
            String full = ConfigKeys.join(prefix, key);
            ConfigKeys.requireKey(full, maxKeyDepth);
            return tree.textAt(ConfigKeys.segments(full));
        }

        @Override
        public Set<String> keys(String child) {
            Objects.requireNonNull(child, "prefix");
            String full = ConfigKeys.joinPrefix(prefix, child);
            ConfigKeys.requirePrefix(full, maxKeyDepth);
            return tree.childNames(full.isEmpty() ? List.of() : ConfigKeys.segments(full));
        }

        @Override
        public ConfigSource snapshot(String child) {
            Objects.requireNonNull(child, "prefix");
            String full = ConfigKeys.joinPrefix(prefix, child);
            ConfigKeys.requirePrefix(full, maxKeyDepth);
            return new TreeSnapshot(tree, full, maxKeyDepth);
        }

        @Override
        public String toString() {
            return "TreeSnapshot[prefix=" + prefix + "]";
        }
    }
}

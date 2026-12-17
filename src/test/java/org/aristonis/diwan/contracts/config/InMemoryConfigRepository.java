// --- about start ---
// desc: A tree-backed ConfigRepository for tests; the reference implementation of the contract.
// outline: InMemoryConfigRepository, get, keys, getStringList, has, set, setAll, prepend, push,
// toMap, toString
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
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;

/**
 * A test repository that keeps an immutable {@link ConfigTree} behind a {@code volatile} field.
 *
 * <p>Readers take the field once and need no lock. Writers run one after the other under a single
 * lock and replace the whole tree, so a read sees the state before a write or the state after it.
 * {@code set} and {@code setAll} copy the caller's value once and validate the copy before the lock
 * is taken. The class is not final, so a test repository that breaks one rule can extend it. It is
 * a fixture of the tests and is never published.
 */
class InMemoryConfigRepository implements ConfigRepository {

    private final Object writeLock = new Object();
    private volatile ConfigTree root = ConfigTree.EMPTY;

    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key);
        return root.textAt(ConfigKeys.segments(key));
    }

    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix);
        List<String> head = prefix.isEmpty() ? List.of() : ConfigKeys.segments(prefix);
        return root.childNames(head);
    }

    @Override
    public List<String> getStringList(String key) {
        ConfigKeys.requireKey(key);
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
    public boolean has(String key) {
        ConfigKeys.requireKey(key);
        return root.has(ConfigKeys.segments(key));
    }

    @Override
    public void set(String key, Object value) {
        Objects.requireNonNull(key, "key");
        List<String> segments = ConfigKeys.segments(key);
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
        // Entry values first, then clashes inside the map, then conflicts with the stored state:
        // every check runs before the one swap, so a refused call stores nothing.
        for (Map.Entry<String, Object> entry : copy.entrySet()) {
            String key = entry.getKey();
            paths.put(key, ConfigKeys.segments(key));
            stored.put(key, ConfigValues.copyForSet(key, entry.getValue()));
        }
        requireNoClash(paths);
        synchronized (writeLock) {
            ConfigTree next = root;
            for (Map.Entry<String, List<String>> path : paths.entrySet()) {
                next = next.with(path.getValue(), stored.get(path.getKey()));
            }
            root = next;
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
        List<String> segments = ConfigKeys.segments(key);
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
}

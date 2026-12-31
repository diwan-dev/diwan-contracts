// --- about start ---
// desc: A map-backed ConfigSource for tests, with a snapshot over one branch; other test sources
// extend it to break one rule.
// outline: InMemoryConfigSource, maxKeyDepth, prefix, get, keys, snapshot, toString
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * A test source that holds flat dot keys in a copied map, with reads and a branch snapshot.
 *
 * <p>A map value of {@code null} is a stored null and reads as empty. A key may be both a value
 * and a prefix of other keys; the text of a pure branch key is empty. The class is not final and
 * its methods can be overridden, so a kit test source that breaks one rule extends it.
 */
public class InMemoryConfigSource implements ConfigSource {

    private final Map<String, String> entries;
    private final int maxKeyDepth;
    private final String prefix;

    /**
     * Creates a source from flat dot keys.
     *
     * @param entries the flat dot keys and their values; copied, so later changes are not seen
     */
    public InMemoryConfigSource(Map<String, String> entries) {
        this(entries, DEFAULT_MAX_KEY_DEPTH);
    }

    /**
     * Creates a source from flat dot keys with its own key depth limit.
     *
     * @param entries the flat dot keys and their values; copied, so later changes are not seen
     * @param maxKeyDepth the most segments a key may have, from 3 to 1024
     * @throws IllegalArgumentException if {@code maxKeyDepth} is below 3 or above 1024
     */
    public InMemoryConfigSource(Map<String, String> entries, int maxKeyDepth) {
        this(entries, maxKeyDepth, "");
    }

    /**
     * Creates a source over a branch, for a subclass that returns its own kind from a snapshot.
     *
     * @param entries the flat dot keys from the root and their values; copied, so later changes
     *     are not seen
     * @param maxKeyDepth the most segments a key may have, from 3 to 1024
     * @param prefix the full dot-separated path of the branch; the empty prefix is the root
     * @throws IllegalArgumentException if {@code maxKeyDepth} is below 3 or above 1024
     */
    protected InMemoryConfigSource(Map<String, String> entries, int maxKeyDepth, String prefix) {
        if (maxKeyDepth < 3 || maxKeyDepth > 1024) {
            throw new IllegalArgumentException("maxKeyDepth must be 3..1024: " + maxKeyDepth);
        }
        this.entries = Collections.unmodifiableMap(new HashMap<>(entries));
        this.maxKeyDepth = maxKeyDepth;
        this.prefix = Objects.requireNonNull(prefix, "prefix");
    }

    private InMemoryConfigSource(InMemoryConfigSource parent, String fullPrefix) {
        this.entries = parent.entries;
        this.maxKeyDepth = parent.maxKeyDepth;
        this.prefix = fullPrefix;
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
        ConfigKeys.requireKey(full, maxKeyDepth());
        return Optional.ofNullable(entries.get(full));
    }

    @Override
    public Set<String> keys(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        String full = ConfigKeys.joinPrefix(this.prefix, prefix);
        ConfigKeys.requirePrefix(full, maxKeyDepth());
        List<String> head = full.isEmpty() ? List.of() : ConfigKeys.segments(full);
        int depth = head.size();
        Set<String> names = new TreeSet<>();
        for (String key : entries.keySet()) {
            List<String> parts = ConfigKeys.segments(key);
            if (parts.size() > depth && parts.subList(0, depth).equals(head)) {
                names.add(parts.get(depth));
            }
        }
        return Collections.unmodifiableSet(names);
    }

    @Override
    public ConfigSource snapshot(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        String full = ConfigKeys.joinPrefix(this.prefix, prefix);
        ConfigKeys.requirePrefix(full, maxKeyDepth());
        return new InMemoryConfigSource(this, full);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[entries=" + entries.size() + "]";
    }
}

// --- about start ---
// desc: A map-backed ConfigSource for tests; other test sources extend it to break one rule.
// outline: InMemoryConfigSource, maxKeyDepth, get, keys, toString
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * A test source that holds flat dot keys in a copied map and implements only the two reads.
 *
 * <p>A map value of {@code null} is a stored null and reads as empty. A key may be both a value
 * and a prefix of other keys; the text of a pure branch key is empty. The class is not final and
 * its methods can be overridden, so a kit test source that breaks one rule extends it.
 */
public class InMemoryConfigSource implements ConfigSource {

    private final Map<String, String> entries;
    private final int maxKeyDepth;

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
        if (maxKeyDepth < 3 || maxKeyDepth > 1024) {
            throw new IllegalArgumentException("maxKeyDepth must be 3..1024: " + maxKeyDepth);
        }
        this.entries = Collections.unmodifiableMap(new HashMap<>(entries));
        this.maxKeyDepth = maxKeyDepth;
    }

    @Override
    public int maxKeyDepth() {
        return maxKeyDepth;
    }

    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        return Optional.ofNullable(entries.get(key));
    }

    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix, maxKeyDepth());
        List<String> head = prefix.isEmpty() ? List.of() : ConfigKeys.segments(prefix);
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
    public String toString() {
        return getClass().getSimpleName() + "[entries=" + entries.size() + "]";
    }
}

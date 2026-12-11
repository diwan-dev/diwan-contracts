// --- about start ---
// desc: A map-backed ConfigSource for tests; other test sources extend it to break one rule.
// outline: InMemoryConfigSource, get, keys, toString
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
 * its methods can be overridden, so a test source that breaks one rule extends it.
 */
class InMemoryConfigSource implements ConfigSource {

    private final Map<String, String> entries;

    /**
     * Creates a source from flat dot keys.
     *
     * @param entries the flat dot keys and their values; copied, so later changes are not seen
     */
    InMemoryConfigSource(Map<String, String> entries) {
        this.entries = Collections.unmodifiableMap(new HashMap<>(entries));
    }

    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key);
        return Optional.ofNullable(entries.get(key));
    }

    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix);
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

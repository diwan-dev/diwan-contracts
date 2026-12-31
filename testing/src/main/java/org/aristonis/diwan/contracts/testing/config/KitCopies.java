// --- about start ---
// desc: The deep-copy helpers the repository checks use to prove that a refused write or an
// earlier toMap result did not change.
// outline: KitCopies, deepCopyMap
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The deep copy of a repository's {@code toMap()} result, shared by the repository checks.
 *
 * <p>Maps are copied into insertion-ordered maps with text keys and lists into new lists; any
 * other value is kept as it is, because stored values are immutable.
 */
final class KitCopies {

    private KitCopies() {}

    /**
     * Copies a map and every map and list below it.
     *
     * @param source the map to copy
     * @return an independent copy with text keys; never null
     */
    static Map<String, Object> deepCopyMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
        }
        return copy;
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map) {
            return deepCopyMap((Map<?, ?>) value);
        }
        if (value instanceof List) {
            List<Object> copy = new ArrayList<>();
            for (Object element : (List<?>) value) {
                copy.add(deepCopy(element));
            }
            return copy;
        }
        return value;
    }
}

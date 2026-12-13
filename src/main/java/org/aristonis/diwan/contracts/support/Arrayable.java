// --- about start ---
// desc: Contract for an object that turns itself into a key/value map.
// outline: toMap
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Map;

/**
 * Marks an object that can turn itself into key/value plain data.
 *
 * <p>Diwan libraries use it to convert any object without knowing its class. List-shaped
 * types do not implement it, because a {@link java.util.List} is already plain list data.
 *
 * <p>"Array" in the name means plain data, not a Java array. The contract has no {@code toArray()}
 * or {@code toList()} method; {@link #toMap()} is the only form it gives.
 *
 * <p>Thread safety: the contract sets no rule of its own; an implementation states whether
 * {@link #toMap()} may be called from several threads at once.
 *
 * @param <K> the key type
 * @param <V> the value type
 */
public interface Arrayable<K, V> {

    /**
     * Returns the object's data as keys mapped to values.
     *
     * <p>The result is never {@code null}: an object with no data returns an empty map. Keys are
     * never {@code null}; values may be. Callers must not modify the returned map. A value may
     * itself be an {@code Arrayable}; it is returned as-is, and converting it is the caller's job.
     *
     * @implSpec An implementation returns a non-null map with non-null keys, and documents
     *     whether the map is a fresh copy or a read-only view.
     * @return the object's data as keys mapped to values; never null
     */
    Map<K, V> toMap();
}

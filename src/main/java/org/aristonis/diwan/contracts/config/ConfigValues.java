// --- about start ---
// desc: The value rules every repository calls: check and copy a written value or a whole tree,
// and its native text.
// outline: copyForSet, checkElement, nativeText, copyTree, requireLevel, checkAndSeal,
// checkKey, checkAndSealValue
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;

/**
 * Checks and copies the values a repository accepts and gives the native text of a scalar.
 *
 * <p>The accepted scalars are {@link String}, {@link Integer}, {@link Long}, a finite {@link
 * Double}, {@link Boolean}, an enum constant and a {@link Duration} that is not negative. A list
 * of those is accepted where a method says so, and a stored list is an unmodifiable copy, so a
 * later change of the caller's list is not seen. A value outside this set is refused with a {@link
 * DiwanContractsConfigUnsupportedValueException} that names the key and the class of the value,
 * never the value itself.
 *
 * <p>This is the helper every repository calls so the value rules stay one rule. Call {@link
 * #copyForSet} and {@link #checkElement} before taking your lock: the list copy calls the caller's
 * {@link List#toArray()}, which is foreign code. It may throw, and a {@link RuntimeException} from
 * it propagates unchanged, with nothing stored.
 *
 * <p>The text of a {@link Double} is {@link Double#toString(double)} of the running JDK. The value
 * {@code 2.0E23} prints differently before and after JDK 19, and the number reads back the same.
 *
 * <p>{@link #copyTree(Map)} does the same for a whole nested map: it copies the tree once into
 * unmodifiable maps and lists that keep the iteration order of the source and stops at the key
 * depth limit, the same rule the repositories apply to a key: a map at level {@code n} holds keys
 * of {@code n} segments, and the elements of a list count as one more level.
 *
 * <p>The class holds no state and every method is safe to call from any thread.
 */
public final class ConfigValues {

    private static final String KEY = "key";
    private static final String NULL_TYPE = "null";

    private ConfigValues() {
    }

    /**
     * Checks a value for {@code set} and {@code setAll} and returns the form to store.
     *
     * <p>A list is copied once before any element is checked, so a change made by another thread to
     * the caller's list cannot pass the check and still reach the stored copy. A {@code null} list
     * element is reported with the type text {@code null}, and a list element that is a list with
     * its class name.
     *
     * @param key the key the value is written to, used in the error
     * @param value the value to check; {@code null}, a scalar or a list of scalars
     * @return {@code null} for {@code null}, the value itself for a scalar, an unmodifiable copy
     *     for a list
     * @throws NullPointerException if {@code key} is {@code null}; the key is checked before the
     *     value
     * @throws DiwanContractsConfigUnsupportedValueException with code {@code
     *     CONFIG_UNSUPPORTED_VALUE} if the value or an element is outside the accepted forms
     */
    public static Object copyForSet(String key, Object value) {
        Objects.requireNonNull(key, KEY);
        if (value == null) {
            return null;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list);
            for (Object element : copy) {
                validateElement(key, element);
            }
            return Collections.unmodifiableList(copy);
        }
        validateScalar(key, value);
        return value;
    }

    /**
     * Checks one value for {@code push} and {@code prepend}, which take a single scalar. The value
     * is not copied.
     *
     * @param key the key the value is added to, used in the error
     * @param value the scalar to check
     * @return the same {@code value}, unchanged
     * @throws NullPointerException if {@code key} is {@code null}; the key is checked before the
     *     value
     * @throws DiwanContractsConfigUnsupportedValueException with code {@code
     *     CONFIG_UNSUPPORTED_VALUE} if the value is {@code null} (type text {@code null}), a list
     *     (its class name) or outside the accepted scalars
     */
    public static Object checkElement(String key, Object value) {
        Objects.requireNonNull(key, KEY);
        validateElement(key, value);
        return value;
    }

    /**
     * Gives the native text of a scalar, the form a text read returns.
     *
     * @param key the key the scalar was read from, used in the error
     * @param scalar the accepted scalar
     * @return the digits of an integer or long, {@link Double#toString(double)} of a double, {@code
     *     true} or {@code false}, the {@code name()} of an enum constant, the ISO text of a
     *     duration or the string itself
     * @throws NullPointerException if {@code key} or {@code scalar} is {@code null}
     * @throws DiwanContractsConfigUnsupportedValueException with code {@code
     *     CONFIG_UNSUPPORTED_VALUE} if {@code scalar} is not an accepted scalar, including a
     *     {@code NaN} or infinite double and a negative duration; the error carries the class name
     *     and never the value
     */
    public static String nativeText(String key, Object scalar) {
        Objects.requireNonNull(key, KEY);
        Objects.requireNonNull(scalar, "scalar");
        validateScalar(key, scalar);
        if (scalar instanceof Enum<?> constant) {
            return constant.name();
        }
        return scalar.toString();
    }

    /**
     * Copies a nested map once, with the default depth limit {@link
     * ConfigSource#DEFAULT_MAX_KEY_DEPTH}.
     *
     * @param tree the nested map to copy
     * @return an unmodifiable copy whose maps and lists are unmodifiable too
     * @throws NullPointerException if {@code tree} or a key in it is {@code null}
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if
     *     the tree is deeper than the default limit, or holds itself
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if a key is
     *     empty or holds a dot; with code {@code CONFIG_UNSUPPORTED_VALUE} if a key is not a
     *     string or a value is outside the accepted forms
     * @see #copyTree(Map, int)
     */
    public static Map<String, Object> copyTree(Map<String, ?> tree) {
        return copyTree(tree, ConfigSource.DEFAULT_MAX_KEY_DEPTH);
    }

    /**
     * Copies a nested map once and returns the copy, unmodifiable at every level.
     *
     * <p>The caller's map is read once and never changed, so a change made to it after the call, or
     * by another thread during it, does not reach the result. Every key is a single segment and
     * every value is a scalar the repositories accept, a list of them, a map or {@code null}. Every
     * map in the result iterates in the order of the source map at that level; a source without a
     * defined order, such as a {@code HashMap} or {@code Map.of}, gives no defined order. A list
     * stays a list and a map stays a map, even a map with the keys {@code 0} and {@code 1}.
     * An empty map, an empty list and a {@code null} leaf are kept, and a number keeps its type.
     * An error names the full dotted key and a type name, never a value. The order in which
     * several errors are found is not specified. Call it before taking your lock, because the
     * caller's collections are foreign code.
     *
     * @apiNote A map that holds itself is refused as too deep, after at most {@code maxDepth}
     *     stack frames, and {@code maxDepth} is at most 1024.
     * @param tree the nested map to copy; the root counts as level 1, and the elements of a list
     *     held by a map at level {@code n} count as level {@code n + 1}
     * @param maxDepth the deepest level that is accepted, from 3 to 1024
     * @return an unmodifiable copy whose maps and lists are unmodifiable too
     * @throws NullPointerException if {@code tree} or a key in it is {@code null}
     * @throws IllegalArgumentException if {@code maxDepth} is below 3 or above 1024; checked
     *     before {@code tree}
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP} if a
     *     map, or the elements of a list, would sit below level {@code maxDepth}, or a map holds
     *     itself; the context {@code depth} is the first refused level
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if a key is
     *     empty or holds a dot, naming the full dotted path; with code {@code
     *     CONFIG_UNSUPPORTED_VALUE} if a key is not a string or a value is outside the accepted
     *     forms (a list element that is {@code null}, a list or a map included); the order of
     *     several errors is not specified
     */
    public static Map<String, Object> copyTree(Map<String, ?> tree, int maxDepth) {
        if (maxDepth < ConfigKeys.MIN_KEY_DEPTH || maxDepth > ConfigKeys.MAX_KEY_DEPTH) {
            throw new IllegalArgumentException(
                    "maxDepth must be from " + ConfigKeys.MIN_KEY_DEPTH + " to "
                            + ConfigKeys.MAX_KEY_DEPTH);
        }
        Objects.requireNonNull(tree, "tree");
        Map<String, Object> snapshot = snapshotMap(tree, "", 1, maxDepth);
        return checkAndSeal(snapshot, "", maxDepth);
    }

    private static Map<String, Object> snapshotMap(
            Map<?, ?> source, String path, int level, int maxDepth) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            Object rawKey = Objects.requireNonNull(entry.getKey(), "key");
            if (!(rawKey instanceof String name)) {
                throw new DiwanContractsConfigUnsupportedValueException(
                        path, rawKey.getClass().getName());
            }
            String fullKey = path.isEmpty() ? name : path + "." + name;
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> child) {
                requireLevel(level + 1, maxDepth);
                copy.put(name, snapshotMap(child, fullKey, level + 1, maxDepth));
            } else if (value instanceof List<?> list) {
                requireLevel(level + 1, maxDepth);
                copy.put(name, new ArrayList<>(list));
            } else {
                copy.put(name, value);
            }
        }
        return copy;
    }

    private static void requireLevel(int level, int maxDepth) {
        if (level > maxDepth) {
            throw new DiwanContractsConfigKeyTooDeepException(maxDepth, level);
        }
    }

    // The second pass walks the private snapshot in the order of the source, so for an ordered
    // source the first error is the same on every run.
    private static Map<String, Object> checkAndSeal(
            Map<String, Object> snapshot, String path, int maxDepth) {
        for (Map.Entry<String, Object> entry : snapshot.entrySet()) {
            String fullKey = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
            checkKey(entry.getKey(), fullKey, maxDepth);
            entry.setValue(checkAndSealValue(fullKey, entry.getValue(), maxDepth));
        }
        return Collections.unmodifiableMap(snapshot);
    }

    // The name is checked before the full key, so a name holding a dot at the deepest level is
    // reported as malformed and not as too deep.
    private static void checkKey(String name, String fullKey, int maxDepth) {
        if (name.isEmpty() || name.indexOf('.') >= 0) {
            throw new DiwanContractsConfigKeyMalformedException(fullKey);
        }
        ConfigKeys.requireKey(fullKey, maxDepth);
    }

    private static Object checkAndSealValue(String fullKey, Object value, int maxDepth) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> child = (Map<String, Object>) value;
            return checkAndSeal(child, fullKey, maxDepth);
        }
        if (value instanceof List<?> list) {
            for (Object element : list) {
                validateElement(fullKey, element);
            }
            return Collections.unmodifiableList(list);
        }
        validateScalar(fullKey, value);
        return value;
    }

    private static void validateElement(String key, Object value) {
        if (value == null) {
            throw new DiwanContractsConfigUnsupportedValueException(key, NULL_TYPE);
        }
        validateScalar(key, value);
    }

    private static void validateScalar(String key, Object value) {
        boolean isAccepted =
                value instanceof String
                        || value instanceof Integer
                        || value instanceof Long
                        || value instanceof Boolean
                        || value instanceof Enum<?>
                        || (value instanceof Duration span && !span.isNegative())
                        || (value instanceof Double number && Double.isFinite(number));
        if (!isAccepted) {
            throw new DiwanContractsConfigUnsupportedValueException(
                    key, value.getClass().getName());
        }
    }
}

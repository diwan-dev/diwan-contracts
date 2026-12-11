// --- about start ---
// desc: The value rules every repository calls: check and copy a written value, and its native
// text.
// outline: copyForSet, checkElement, nativeText
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Checks and copies the values a repository accepts and gives the native text of a scalar.
 *
 * <p>The accepted scalars are {@link String}, {@link Integer}, {@link Long}, a finite {@link
 * Double}, {@link Boolean}, an enum constant and a {@link Duration} that is not negative. A list of
 * those is accepted where a method says so, and a stored list is an unmodifiable copy, so a later
 * change of the caller's list is not seen. A value outside this set is refused with a {@link
 * ConfigException} that names the key and the class of the value, never the value itself.
 *
 * <p>This is the helper every repository calls so the value rules stay one rule. Call {@link
 * #copyForSet} and {@link #checkElement} before taking your lock: the list copy calls the caller's
 * {@link List#toArray()}, which is foreign code. It may throw, and a {@link RuntimeException} from
 * it propagates unchanged, with nothing stored.
 *
 * <p>The text of a {@link Double} is {@link Double#toString(double)} of the running JDK. The value
 * {@code 2.0E23} prints differently before and after JDK 19, and the number reads back the same.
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
     * @throws ConfigException with code {@code CONFIG_UNSUPPORTED_VALUE} if the value or an element
     *     is outside the accepted forms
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
     * @throws ConfigException with code {@code CONFIG_UNSUPPORTED_VALUE} if the value is
     *     {@code null} (type text {@code null}), a list (its class name) or outside the accepted
     *     scalars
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
     * @throws ConfigException with code {@code CONFIG_UNSUPPORTED_VALUE} if {@code scalar} is not
     *     an accepted scalar, including a {@code NaN} or infinite double and a negative duration;
     *     the error carries the class name and never the value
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

    private static void validateElement(String key, Object value) {
        if (value == null) {
            throw ConfigException.unsupportedValue(key, NULL_TYPE);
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
            throw ConfigException.unsupportedValue(key, value.getClass().getName());
        }
    }
}

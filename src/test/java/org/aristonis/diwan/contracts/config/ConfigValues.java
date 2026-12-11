// --- about start ---
// desc: Test fixture that checks values for the reference repository and gives their native text
// forms.
// outline: copyAndValidate, textOf, validateScalar, validateElements
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The value rules of the reference repository: which values a write accepts, the immutable copy it
 * keeps and the native text of a scalar.
 *
 * <p>The accepted scalars are {@link String}, {@link Integer}, {@link Long}, a finite {@link
 * Double}, {@link Boolean}, an enum constant and a {@link Duration} that is not negative. A list
 * of those is accepted where lists are allowed, and a stored list is an unmodifiable copy, so a
 * later change of the caller's list is not seen. The class is a fixture of the tests and is never published.
 */
final class ConfigValues {

    private static final String NULL_TYPE = "null";

    private ConfigValues() {}

    /**
     * Checks a value and returns the form to store.
     *
     * <p>A list is copied once before any element is checked, so a change made by another thread to
     * the caller's list cannot pass the check and still reach the stored copy. A {@code null} list
     * element is reported with the type text {@code null}, not a class name.
     *
     * @param key the key the value is written to, used in the error
     * @param value the value to check; {@code null}, a scalar or a list of scalars
     * @param allowNullAndList {@code true} for {@code set} and {@code setAll}, {@code false} for
     *     {@code prepend} and {@code push}, which take one non-null scalar
     * @return the value itself for {@code null} and a scalar, an unmodifiable copy for a list
     * @throws ConfigException with code {@code CONFIG_UNSUPPORTED_VALUE} if the value is outside the
     *     accepted forms
     */
    static Object copyAndValidate(String key, Object value, boolean allowNullAndList) {
        if (value == null) {
            if (allowNullAndList) {
                return null;
            }
            throw ConfigException.unsupportedValue(key, NULL_TYPE);
        }
        if (value instanceof List<?> list) {
            if (!allowNullAndList) {
                throw ConfigException.unsupportedValue(key, value.getClass().getName());
            }
            List<Object> copy = new ArrayList<>(list);
            validateElements(key, copy);
            return Collections.unmodifiableList(copy);
        }
        validateScalar(key, value);
        return value;
    }

    /**
     * Gives the native text of a scalar.
     *
     * @param scalar the accepted scalar, never {@code null}
     * @return the digits of an integer or long, {@link Double#toString(double)} of a double, {@code
     *     true} or {@code false}, the {@code name()} of an enum constant, the ISO text of a duration
     *     or the string itself
     * @throws IllegalArgumentException if the value is not an accepted scalar
     */
    static String textOf(Object scalar) {
        if (scalar instanceof String || scalar instanceof Integer || scalar instanceof Long
                || scalar instanceof Boolean || scalar instanceof Duration) {
            return scalar.toString();
        }
        if (scalar instanceof Double number) {
            return Double.toString(number);
        }
        if (scalar instanceof Enum<?> constant) {
            return constant.name();
        }
        throw new IllegalArgumentException("not an accepted scalar");
    }

    private static void validateElements(String key, List<Object> copy) {
        for (Object element : copy) {
            if (element == null) {
                throw ConfigException.unsupportedValue(key, NULL_TYPE);
            }
            validateScalar(key, element);
        }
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

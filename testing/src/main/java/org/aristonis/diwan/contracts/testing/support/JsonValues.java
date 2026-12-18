// --- about start ---
// desc: Turns expected values into the strict reader's value model and compares two values by
// value, reporting the first difference as a path and kinds only.
// outline: JsonValues, normalize, firstDifference
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The value comparison of the JSON kits: it turns an expected value into the value model of
 * {@code JsonReader} and compares it with a value that the reader returned.
 *
 * <p>Numbers compare with {@code compareTo}, so {@code -0.0} equals {@code 0} and {@code 1.0}
 * equals {@code 1}. Lists compare element by element. Maps compare by key and value; when the
 * order flag is set the key lists must also match by index. A difference is reported as the path
 * of the first differing place and the kinds or counts involved, never as a data value. The path
 * holds the map keys of the expected value (the left side of the comparison) and list indexes.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread; the values it
 * receives must not be changed while a call runs.
 */
final class JsonValues {

    private static final String ROOT = "$";
    private static final String KIND_NULL = "null";
    private static final String KIND_STRING = "string";
    private static final String KIND_BOOLEAN = "boolean";
    private static final String KIND_NUMBER = "number";
    private static final String KIND_OBJECT = "object";
    private static final String KIND_ARRAY = "array";
    private static final String KIND_OTHER = "other";

    private JsonValues() {
    }

    /**
     * Turns an expected value into the value model of the strict reader.
     *
     * <p>Byte, Short, Integer, Long, BigInteger, BigDecimal, Double and Float become
     * {@link BigDecimal}; a Map becomes a {@link LinkedHashMap} that keeps its order and a List
     * becomes an {@link ArrayList}, both with normalized content. String, Boolean and
     * {@code null} stay as they are.
     *
     * @param expected the expected value, which may be {@code null}
     * @return the value in the model of the reader
     * @throws IllegalArgumentException if a value or a map key has a type outside the model, or a
     *     floating-point number is not finite; the message names the class only
     */
    static Object normalize(Object expected) {
        if (expected == null || expected instanceof String || expected instanceof Boolean
                || expected instanceof BigDecimal) {
            return expected;
        }
        if (expected instanceof Byte || expected instanceof Short
                || expected instanceof Integer || expected instanceof Long) {
            return BigDecimal.valueOf(((Number) expected).longValue());
        }
        if (expected instanceof BigInteger) {
            return new BigDecimal((BigInteger) expected);
        }
        if (expected instanceof Double || expected instanceof Float) {
            return normalizeFloating((Number) expected);
        }
        if (expected instanceof Map) {
            return normalizeMap((Map<?, ?>) expected);
        }
        if (expected instanceof List) {
            return normalizeList((List<?>) expected);
        }
        throw unsupported("unsupported expected value type ", expected);
    }

    /**
     * Finds the first difference between an expected and an actual value.
     *
     * @param expected the normalized expected value, which may be {@code null}
     * @param actual the value the reader returned, which may be {@code null}
     * @param isOrdered whether the key lists of maps must match by index
     * @return the difference as a path and kinds, or {@code null} when the values are equal
     */
    static String firstDifference(Object expected, Object actual, boolean isOrdered) {
        return compare(expected, actual, isOrdered, ROOT);
    }

    private static Object normalizeFloating(Number number) {
        String text = number instanceof Float
                ? Float.toString(number.floatValue())
                : Double.toString(number.doubleValue());
        if (text.indexOf('N') >= 0 || text.indexOf('I') >= 0) {
            throw unsupported("expected number is not finite: ", number);
        }
        return new BigDecimal(text);
    }

    private static Object normalizeMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object key = entry.getKey();
            if (!(key instanceof String)) {
                throw unsupported("unsupported expected map key type ", key);
            }
            result.put((String) key, normalize(entry.getValue()));
        }
        return result;
    }

    private static Object normalizeList(List<?> list) {
        List<Object> result = new ArrayList<>(list.size());
        for (Object item : list) {
            result.add(normalize(item));
        }
        return result;
    }

    private static IllegalArgumentException unsupported(String what, Object value) {
        String name = value == null ? KIND_NULL : value.getClass().getName();
        return new IllegalArgumentException(what + name);
    }

    private static String compare(Object expected, Object actual, boolean isOrdered, String path) {
        String expectedKind = kind(expected);
        String actualKind = kind(actual);
        if (!expectedKind.equals(actualKind)) {
            return at(path, "expected " + expectedKind + ", got " + actualKind);
        }
        if (expected instanceof Map && actual instanceof Map) {
            return compareMaps((Map<?, ?>) expected, (Map<?, ?>) actual, isOrdered, path);
        }
        if (expected instanceof List && actual instanceof List) {
            return compareLists((List<?>) expected, (List<?>) actual, isOrdered, path);
        }
        if (expected instanceof BigDecimal && actual instanceof BigDecimal) {
            boolean isSame = ((BigDecimal) expected).compareTo((BigDecimal) actual) == 0;
            return isSame ? null : at(path, "number differs");
        }
        boolean isSame = expected == null || expected.equals(actual);
        return isSame ? null : at(path, expectedKind + " differs");
    }

    private static String compareLists(List<?> expected, List<?> actual, boolean isOrdered,
            String path) {
        if (expected.size() != actual.size()) {
            return at(path, "expected " + expected.size() + " elements, got " + actual.size());
        }
        for (int i = 0; i < expected.size(); i++) {
            String child = path + "[" + i + "]";
            String difference = compare(expected.get(i), actual.get(i), isOrdered, child);
            if (difference != null) {
                return difference;
            }
        }
        return null;
    }

    private static String compareMaps(Map<?, ?> expected, Map<?, ?> actual, boolean isOrdered,
            String path) {
        if (expected.size() != actual.size()) {
            return at(path, "expected " + expected.size() + " keys, got " + actual.size());
        }
        if (isOrdered) {
            String orderDifference = compareKeyOrder(expected, actual, path);
            if (orderDifference != null) {
                return orderDifference;
            }
        }
        for (Map.Entry<?, ?> entry : expected.entrySet()) {
            Object key = entry.getKey();
            String child = path + "." + key;
            if (!actual.containsKey(key)) {
                return at(child, "key is missing");
            }
            String difference = compare(entry.getValue(), actual.get(key), isOrdered, child);
            if (difference != null) {
                return difference;
            }
        }
        return null;
    }

    private static String compareKeyOrder(Map<?, ?> expected, Map<?, ?> actual, String path) {
        Iterator<?> expectedKeys = expected.keySet().iterator();
        Iterator<?> actualKeys = actual.keySet().iterator();
        int index = 0;
        while (expectedKeys.hasNext() && actualKeys.hasNext()) {
            if (!expectedKeys.next().equals(actualKeys.next())) {
                return at(path, "key order differs at index " + index);
            }
            index++;
        }
        return null;
    }

    private static String at(String path, String problem) {
        return "at " + path + ": " + problem;
    }

    private static String kind(Object value) {
        if (value == null) {
            return KIND_NULL;
        }
        if (value instanceof String) {
            return KIND_STRING;
        }
        if (value instanceof Boolean) {
            return KIND_BOOLEAN;
        }
        if (value instanceof Number) {
            return KIND_NUMBER;
        }
        if (value instanceof Map) {
            return KIND_OBJECT;
        }
        return value instanceof List ? KIND_ARRAY : KIND_OTHER;
    }
}

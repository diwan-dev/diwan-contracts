// --- about start ---
// desc: Compares two nested results by content, maps by entries in order and lists by elements,
// and names the path and the two class names on a difference, never a value.
// outline: ValidatorEquality, assertSame
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Content equality for the nested lists and maps a validator returns.
 *
 * <p>The class of a collection is never compared, so an unmodifiable map equals a linked map with
 * the same entries. A list never equals a map. Any other value is compared with
 * {@code equals} and by exact class, so {@code ""}, {@code 0} and {@code false} are not mistaken
 * for each other. A failure names the path, such as {@code a.b[1]}, and the two class names, and
 * never a value.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
public final class ValidatorEquality {

    private static final String ROOT = "(root)";

    private ValidatorEquality() {}

    /**
     * Fails the current check unless two nested results have the same content.
     *
     * @param expected the expected result; may be {@code null}
     * @param actual the result read from the implementation under test; may be {@code null}
     * @param what the thing compared, named in the failure message; not null
     * @throws NullPointerException if {@code what} is {@code null}
     * @throws AssertionError if the structure, a key, an element or a scalar differs
     */
    public static void assertSame(Object expected, Object actual, String what) {
        Objects.requireNonNull(what, "what");
        compare(expected, actual, what, "");
    }

    private static void compare(Object expected, Object actual, String what, String path) {
        if (expected == null || actual == null) {
            if (expected != actual) {
                differ(what, path, expected, actual);
            }
            return;
        }
        if (expected instanceof Map && actual instanceof Map) {
            compareMaps((Map<?, ?>) expected, (Map<?, ?>) actual, what, path);
        } else if (expected instanceof List && actual instanceof List) {
            compareLists((List<?>) expected, (List<?>) actual, what, path);
        } else if (isCollection(expected) || isCollection(actual)
                || expected.getClass() != actual.getClass() || !expected.equals(actual)) {
            differ(what, path, expected, actual);
        }
    }

    private static boolean isCollection(Object value) {
        return value instanceof Map || value instanceof List;
    }

    private static void compareMaps(
            Map<?, ?> expected, Map<?, ?> actual, String what, String path) {
        if (expected.size() != actual.size()) {
            differ(what, path, expected, actual);
        }
        Iterator<? extends Map.Entry<?, ?>> left = expected.entrySet().iterator();
        Iterator<? extends Map.Entry<?, ?>> right = actual.entrySet().iterator();
        while (left.hasNext() && right.hasNext()) {
            Map.Entry<?, ?> want = left.next();
            Map.Entry<?, ?> got = right.next();
            String child = path.isEmpty() ? String.valueOf(want.getKey())
                    : path + "." + want.getKey();
            if (!Objects.equals(want.getKey(), got.getKey())) {
                differ(what, child, want.getKey(), got.getKey());
            }
            compare(want.getValue(), got.getValue(), what, child);
        }
    }

    private static void compareLists(List<?> expected, List<?> actual, String what, String path) {
        if (expected.size() != actual.size()) {
            differ(what, path, expected, actual);
        }
        for (int i = 0; i < expected.size(); i++) {
            compare(expected.get(i), actual.get(i), what, path + "[" + i + "]");
        }
    }

    private static void differ(String what, String path, Object expected, Object actual) {
        Verify.fail(what + ": content differs at " + (path.isEmpty() ? ROOT : path)
                + ", expected class " + nameOf(expected) + " but was class " + nameOf(actual));
    }

    private static String nameOf(Object value) {
        return value == null ? "null" : value.getClass().getName();
    }
}

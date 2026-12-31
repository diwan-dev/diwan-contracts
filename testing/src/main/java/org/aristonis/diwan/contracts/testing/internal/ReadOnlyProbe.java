// --- about start ---
// desc: Tries every mutator, bulk remover and view mutator on each map, list, set and entry of a
// result and fails unless it is read-only, then compares the result with a snapshot taken before.
// outline: ReadOnlyProbe, assertReadOnly
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Probes a validator result for read-only behaviour.
 *
 * <p>The probe walks the result through maps, lists, sets and map entries. A mutator that adds or
 * sets data ({@code add}, {@code put}, {@code set}, {@code addAll}, {@code setValue}) must throw
 * {@link UnsupportedOperationException}, on an empty collection too. A mutator that may change
 * nothing ({@code clear}, {@code sort}, {@code replaceAll}, {@code remove}, {@code removeIf},
 * {@code removeAll}, {@code retainAll}) must throw it on a
 * non-empty collection; on an empty one it may return quietly only while the collection stays
 * empty. Any other exception type fails by its class name. A snapshot of the whole result is
 * taken first and compared again afterwards, so a mutator that quietly changed content or a view
 * that follows its source is caught.
 *
 * <p>Failure texts name the check, the path such as {@code a.b[1]}, the mutator and class names,
 * and never a value.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread; the probe
 * itself mutates the result it is given, so the result must not be shared while it runs.
 */
public final class ReadOnlyProbe {

    private ReadOnlyProbe() {}

    /**
     * Fails the current check unless a result and everything nested in it is read-only.
     *
     * @param result the map, list or set read from the implementation under test; not null, not
     *     empty
     * @param what the thing probed, named in the failure message; not null
     * @throws NullPointerException if {@code what} is {@code null}
     * @throws AssertionError if the result is not a non-empty map, list or set, a mutator
     *     throws the wrong type or changes content, or the content differs from the snapshot
     */
    public static void assertReadOnly(Object result, String what) {
        Objects.requireNonNull(what, "what");
        Verify.isTrue(isStructure(result) && !isEmpty(result),
                what + ": the result to probe is not a non-empty map, list or set");
        Object before = snapshot(result);
        probe(result, what, "");
        ValidatorEquality.assertSame(before, snapshot(result), what + " after the mutators");
    }

    private static boolean isStructure(Object node) {
        return node instanceof Map || node instanceof List || node instanceof Set;
    }

    private static boolean isEmpty(Object node) {
        return node instanceof Map ? ((Map<?, ?>) node).isEmpty()
                : ((Collection<?>) node).isEmpty();
    }

    private static Object snapshot(Object node) {
        if (node instanceof Map) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) node).entrySet()) {
                copy.put(entry.getKey(), snapshot(entry.getValue()));
            }
            return copy;
        }
        if (node instanceof List || node instanceof Set) {
            List<Object> copy = new ArrayList<>();
            for (Object element : (Collection<?>) node) {
                copy.add(snapshot(element));
            }
            return copy;
        }
        return node;
    }

    private static void probe(Object node, String what, String path) {
        if (node instanceof Map) {
            probeMap(node, what, path);
        } else if (node instanceof List) {
            probeList(node, what, path);
        } else if (node instanceof Set) {
            probeSet(node, what, path);
        }
    }

    @SuppressWarnings("unchecked")
    private static void probeMap(Object node, String what, String path) {
        Map<Object, Object> map = (Map<Object, Object>) node;
        boolean empty = map.isEmpty();
        List<Object> keys = new ArrayList<>(map.keySet());
        List<Object> values = new ArrayList<>(map.values());
        Object marker = new Object();
        Object key = empty ? marker : keys.get(0);
        Object value = empty ? marker : values.get(0);
        Map<Object, Object> extra = new LinkedHashMap<>();
        extra.put(marker, marker);
        mustThrow(what, path, "put", () -> map.put(marker, marker));
        mustThrow(what, path, "putAll", () -> map.putAll(extra));
        mustThrow(what, path, "putIfAbsent", () -> map.putIfAbsent(marker, marker));
        mayBeQuiet(what, path, "remove", empty, () -> map.remove(key), map::isEmpty);
        mayBeQuiet(what, path, "clear", empty, map::clear, map::isEmpty);
        mayBeQuiet(what, path, "replaceAll", empty,
                () -> map.replaceAll((k, v) -> marker), map::isEmpty);
        mayBeQuiet(what, path, "keySet().remove", empty,
                () -> map.keySet().remove(key), map::isEmpty);
        mayBeQuiet(what, path, "values().remove", empty,
                () -> map.values().remove(value), map::isEmpty);
        probeMapViews(map, what, path);
        if (!empty) {
            probeMapIterators(map, what, path);
        }
        for (int i = 0; i < keys.size(); i++) {
            probe(values.get(i), what, join(path, String.valueOf(keys.get(i))));
        }
    }

    private static void probeMapViews(Map<Object, Object> map, String what, String path) {
        boolean empty = map.isEmpty();
        mayBeQuiet(what, path, "keySet().clear", empty, () -> map.keySet().clear(), map::isEmpty);
        mayBeQuiet(what, path, "values().clear", empty, () -> map.values().clear(), map::isEmpty);
        mayBeQuiet(what, path, "entrySet().removeIf", empty,
                () -> map.entrySet().removeIf(entry -> true), map::isEmpty);
    }

    private static void probeMapIterators(Map<Object, Object> map, String what, String path) {
        mustThrow(what, path, "entry.setValue", () -> map.entrySet().iterator().next()
                .setValue(new Object()));
        mustThrow(what, path, "entrySet().iterator().remove", () -> {
            Iterator<Map.Entry<Object, Object>> entries = map.entrySet().iterator();
            entries.next();
            entries.remove();
        });
    }

    @SuppressWarnings("unchecked")
    private static void probeList(Object node, String what, String path) {
        List<Object> list = (List<Object>) node;
        boolean empty = list.isEmpty();
        List<Object> elements = new ArrayList<>(list);
        Object marker = new Object();
        List<Object> extra = new ArrayList<>();
        extra.add(marker);
        mustThrow(what, path, "add", () -> list.add(marker));
        mustThrow(what, path, "add(0, x)", () -> list.add(0, marker));
        mustThrow(what, path, "addAll", () -> list.addAll(extra));
        mustThrow(what, path, "set", () -> list.set(0, marker));
        mustThrow(what, path, "subList(0, 1).add",
                () -> list.subList(0, Math.min(1, list.size())).add(marker));
        mayBeQuiet(what, path, "remove", empty,
                () -> removeFirst(list, marker), list::isEmpty);
        mayBeQuiet(what, path, "sort", empty, () -> list.sort((x, y) -> 0), list::isEmpty);
        mayBeQuiet(what, path, "removeIf", empty, () -> list.removeIf(element -> true),
                list::isEmpty);
        mayBeQuiet(what, path, "removeAll", empty, () -> list.removeAll(elements), list::isEmpty);
        mayBeQuiet(what, path, "retainAll", empty,
                () -> list.retainAll(new ArrayList<Object>()), list::isEmpty);
        mustThrow(what, path, "listIterator().add", () -> list.listIterator().add(marker));
        mayBeQuiet(what, path, "replaceAll", empty,
                () -> list.replaceAll(element -> marker), list::isEmpty);
        mayBeQuiet(what, path, "clear", empty, list::clear, list::isEmpty);
        if (!empty) {
            probeListIterators(list, what, path);
        }
        for (int i = 0; i < elements.size(); i++) {
            probe(elements.get(i), what, path + "[" + i + "]");
        }
    }

    private static void removeFirst(List<Object> list, Object marker) {
        if (list.isEmpty()) {
            list.remove(marker);
        } else {
            list.remove(0);
        }
    }

    private static void probeListIterators(List<Object> list, String what, String path) {
        mustThrow(what, path, "iterator().remove", () -> {
            Iterator<Object> elements = list.iterator();
            elements.next();
            elements.remove();
        });
        mustThrow(what, path, "listIterator().set", () -> {
            ListIterator<Object> elements = list.listIterator();
            elements.next();
            elements.set(new Object());
        });
        mustThrow(what, path, "subList(0, 1).set", () -> list.subList(0, 1).set(0, new Object()));
    }

    @SuppressWarnings("unchecked")
    private static void probeSet(Object node, String what, String path) {
        Set<Object> set = (Set<Object>) node;
        boolean empty = set.isEmpty();
        List<Object> elements = new ArrayList<>(set);
        Object marker = new Object();
        Object target = empty ? marker : elements.get(0);
        mustThrow(what, path, "add", () -> set.add(marker));
        mayBeQuiet(what, path, "remove", empty, () -> set.remove(target), set::isEmpty);
        mayBeQuiet(what, path, "clear", empty, set::clear, set::isEmpty);
        mayBeQuiet(what, path, "removeIf", empty, () -> set.removeIf(element -> true),
                set::isEmpty);
        mayBeQuiet(what, path, "removeAll", empty, () -> set.removeAll(elements), set::isEmpty);
        mayBeQuiet(what, path, "retainAll", empty,
                () -> set.retainAll(new ArrayList<Object>()), set::isEmpty);
        if (!empty) {
            mustThrow(what, path, "iterator().remove", () -> {
                Iterator<Object> iterator = set.iterator();
                iterator.next();
                iterator.remove();
            });
        }
        for (int i = 0; i < elements.size(); i++) {
            probe(elements.get(i), what, path + "{" + i + "}");
        }
    }

    private static String join(String path, String key) {
        return path.isEmpty() ? key : path + "." + key;
    }

    private static String where(String what, String path, String mutator) {
        return what + ": " + mutator + " at " + (path.isEmpty() ? "(root)" : path);
    }

    private static void mustThrow(String what, String path, String mutator, Runnable action) {
        Throwable thrown = Verify.thrownBy(action);
        if (thrown == null) {
            Verify.fail(where(what, path, mutator)
                    + " did not throw UnsupportedOperationException");
        }
        wrongType(what, path, mutator, thrown);
    }

    private static void mayBeQuiet(String what, String path, String mutator, boolean wasEmpty,
            Runnable action, BooleanSupplier isEmptyNow) {
        Throwable thrown = Verify.thrownBy(action);
        if (thrown != null) {
            wrongType(what, path, mutator, thrown);
            return;
        }
        if (!wasEmpty) {
            Verify.fail(where(what, path, mutator)
                    + " returned quietly on a non-empty collection");
        }
        if (!isEmptyNow.getAsBoolean()) {
            Verify.fail(where(what, path, mutator) + " added content to an empty collection");
        }
    }

    private static void wrongType(String what, String path, String mutator, Throwable thrown) {
        if (!(thrown instanceof UnsupportedOperationException)) {
            Verify.fail(where(what, path, mutator) + " threw " + thrown.getClass().getName()
                    + " instead of UnsupportedOperationException");
        }
    }
}

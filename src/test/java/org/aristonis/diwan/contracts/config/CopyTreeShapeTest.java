// --- about start ---
// desc: Tests ConfigValues.copyTree shape: one snapshot, sorted and unmodifiable at every level,
// number types, maps and lists kept as they are.
// outline: CopyTreeShapeTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class CopyTreeShapeTest {

    private static final String NESTED = "nested";
    private static final String LIST_KEY = "list";
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final List<String> SORTED = List.of("a", "m", "z");

    private static Map<String, Object> unsorted() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("z", 1);
        inner.put("a", 2);
        inner.put("m", 3);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("z", 1);
        root.put("a", 2);
        root.put("m", inner);
        return root;
    }

    @Test
    void changingTheInputAfterTheCallChangesNothing() {
        // Arrange
        List<Object> list = new ArrayList<>(List.of("x"));
        Map<String, Object> child = new LinkedHashMap<>();
        child.put("k", "v");
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(LIST_KEY, list);
        input.put(NESTED, child);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);
        list.add("y");
        child.put("other", "w");
        input.put("late", 1);

        // Assert
        assertEquals(List.of("x"), result.get(LIST_KEY));
        assertEquals(Map.of("k", "v"), result.get(NESTED));
        assertEquals(2, result.size());
    }

    @Test
    void theInputIsNotChangedByTheCall() {
        // Arrange
        Map<String, Object> input = unsorted();
        List<String> order = new ArrayList<>(input.keySet());

        // Act
        ConfigValues.copyTree(input);

        // Assert
        assertEquals(order, new ArrayList<>(input.keySet()));
        assertInstanceOf(LinkedHashMap.class, input.get("m"));
    }

    @Test
    void keysAreSortedAtEveryLevel() {
        // Arrange
        Map<String, Object> input = unsorted();

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertEquals(SORTED, new ArrayList<>(result.keySet()));
        Map<?, ?> inner = (Map<?, ?>) result.get("m");
        assertEquals(SORTED, new ArrayList<>(inner.keySet()));
    }

    @Test
    void keysAreSortedTheSameUnderTheTurkishLocale() {
        // Arrange
        Locale saved = Locale.getDefault();
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("I", 1);
        input.put("i", 2);
        input.put("h", 3);
        try {
            Locale.setDefault(TURKISH);

            // Act
            Map<String, Object> result = ConfigValues.copyTree(input);

            // Assert
            assertEquals(List.of("I", "h", "i"), new ArrayList<>(result.keySet()));
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void resultMapsAndListsRefuseChange() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(NESTED, new LinkedHashMap<String, Object>(Map.of("k", "v")));
        input.put(LIST_KEY, new ArrayList<>(List.of("x")));

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) result.get(NESTED);
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) result.get(LIST_KEY);
        assertThrows(UnsupportedOperationException.class, () -> result.put("n", 1));
        assertThrows(UnsupportedOperationException.class, () -> nested.put("n", 1));
        assertThrows(UnsupportedOperationException.class, () -> nested.remove("k"));
        assertThrows(UnsupportedOperationException.class, () -> list.add("y"));
        assertThrows(UnsupportedOperationException.class, () -> list.set(0, "y"));
    }

    @Test
    void numberTypesAreKeptAsGiven() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("int", 5);
        input.put("long", 5L);
        input.put("double", 5.0);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertEquals(Integer.class, result.get("int").getClass());
        assertEquals(Long.class, result.get("long").getClass());
        assertEquals(Double.class, result.get("double").getClass());
    }

    @Test
    void aMapWithKeysZeroAndOneStaysAMap() {
        // Arrange
        Map<String, Object> indexed = new LinkedHashMap<>();
        indexed.put("0", "a");
        indexed.put("1", "b");
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("indexed", indexed);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertInstanceOf(Map.class, result.get("indexed"));
        assertEquals(Map.of("0", "a", "1", "b"), result.get("indexed"));
    }

    @Test
    void aListStaysAList() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(LIST_KEY, new ArrayList<>(List.of("a", "b")));

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertInstanceOf(List.class, result.get(LIST_KEY));
        assertEquals(List.of("a", "b"), result.get(LIST_KEY));
    }

    @Test
    void emptyMapEmptyListAndNullLeafAreKept() {
        // Arrange
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("emptyMap", new LinkedHashMap<String, Object>());
        input.put("emptyList", new ArrayList<>());
        input.put("leaf", null);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertTrue(((Map<?, ?>) result.get("emptyMap")).isEmpty());
        assertTrue(((List<?>) result.get("emptyList")).isEmpty());
        assertTrue(result.containsKey("leaf"));
        assertNull(result.get("leaf"));
    }
}

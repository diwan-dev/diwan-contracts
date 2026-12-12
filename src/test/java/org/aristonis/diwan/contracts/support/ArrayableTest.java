// --- about start ---
// desc: Tests the Arrayable contract on map-backed and list-shaped implementations.
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.AbstractList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArrayableTest {

    private static final int FIRST_INDEX = 0;
    private static final int SECOND_INDEX = 1;

    @Test
    void objectWithNoDataReturnsEmptyMap() {
        // Arrange
        Arrayable<String, Object> object = new MapBacked<>(new LinkedHashMap<>());

        // Act
        Map<String, Object> result = object.toMap();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void nullValueIsKeptUnderItsKey() {
        // Arrange
        Map<String, String> data = new LinkedHashMap<>();
        data.put("nickname", null);
        Arrayable<String, String> object = new MapBacked<>(data);

        // Act
        Map<String, String> result = object.toMap();

        // Assert
        assertTrue(result.containsKey("nickname"));
        assertNull(result.get("nickname"));
    }

    @Test
    void nestedArrayableValueIsReturnedAsIs() {
        // Arrange
        Map<String, Object> innerData = new LinkedHashMap<>();
        innerData.put("x", 1);
        Arrayable<String, Object> inner = new MapBacked<>(innerData);
        Map<String, Object> outerData = new LinkedHashMap<>();
        outerData.put("child", inner);
        Arrayable<String, Object> outer = new MapBacked<>(outerData);

        // Act
        Map<String, Object> result = outer.toMap();

        // Assert
        assertSame(inner, result.get("child"));
    }

    // Named toMap() so it never clashes with List.toArray(), even on a class that is both.
    @Test
    void listSubclassImplementingArrayableMapsEachIndexToItsElement() {
        // Arrange
        Arrayable<Integer, String> list = new IndexedList("a", "b");

        // Act
        Map<Integer, String> result = list.toMap();

        // Assert
        assertEquals(Map.of(FIRST_INDEX, "a", SECOND_INDEX, "b"), result);
    }

    @Test
    void declaresOnlyToMapReturningMap() {
        // Arrange
        Class<?> type = Arrayable.class;

        // Act
        Method[] declared = type.getDeclaredMethods();

        // Assert
        assertTrue(type.isInterface());
        assertEquals(1, declared.length);
        Method toMap = declared[0];
        assertEquals("toMap", toMap.getName());
        assertEquals(0, toMap.getParameterCount());
        assertEquals(Map.class, toMap.getReturnType());
        assertTrue(Modifier.isAbstract(toMap.getModifiers()));
    }

    private static final class MapBacked<K, V> implements Arrayable<K, V> {
        private final Map<K, V> data;

        MapBacked(Map<K, V> data) {
            this.data = new LinkedHashMap<>(data);
        }

        @Override
        public Map<K, V> toMap() {
            return Collections.unmodifiableMap(data);
        }
    }

    private static final class IndexedList extends AbstractList<String> implements Arrayable<Integer, String> {
        private final List<String> items;

        IndexedList(String... items) {
            this.items = List.of(items);
        }

        @Override
        public String get(int index) {
            return items.get(index);
        }

        @Override
        public int size() {
            return items.size();
        }

        @Override
        public Map<Integer, String> toMap() {
            Map<Integer, String> result = new LinkedHashMap<>();
            for (int index = 0; index < size(); index++) {
                result.put(index, get(index));
            }
            return Collections.unmodifiableMap(result);
        }
    }
}

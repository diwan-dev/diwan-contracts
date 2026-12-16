// --- about start ---
// desc: Tests that ConfigValues.copyTree reads the caller's maps and lists once, so a change made
// while it reads, or after it returns, cannot pass the check and reach the result.
// outline: CopyTreeConcurrencyTest, ChangingMap, ChangingList
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CopyTreeConcurrencyTest {

    private static final String LIST_KEY = "a";
    private static final String SCALAR_KEY = "b";
    private static final String TAIL_KEY = "c";
    private static final String GOOD = "good";
    private static final int CHANGE_AT_READ = 3;

    /** A value no repository accepts, so a copy that reached the check would be refused. */
    private static Object badValue() {
        return new Object();
    }

    /** Changes its backing data just before it hands out the entry numbered {@code changeAt}. */
    private static final class ChangingMap extends AbstractMap<String, Object> {

        private final Map<String, Object> backing;
        private final Runnable change;
        private final int changeAt;
        private int entrySetCalls;
        private int iteratorCalls;
        private boolean isChanged;

        ChangingMap(Map<String, Object> backing, int changeAt, Runnable change) {
            this.backing = backing;
            this.changeAt = changeAt;
            this.change = change;
        }

        @Override
        public Set<Entry<String, Object>> entrySet() {
            entrySetCalls++;
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Object>> iterator() {
                    iteratorCalls++;
                    return new ChangingIterator();
                }

                @Override
                public int size() {
                    return backing.size();
                }
            };
        }

        private final class ChangingIterator implements Iterator<Entry<String, Object>> {

            private final List<String> keys = new ArrayList<>(backing.keySet());
            private int next;

            @Override
            public boolean hasNext() {
                return next < keys.size();
            }

            @Override
            public Entry<String, Object> next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                next++;
                if (next == changeAt) {
                    isChanged = true;
                    change.run();
                }
                String key = keys.get(next - 1);
                return new SimpleEntry<>(key, backing.get(key));
            }
        }
    }

    /** A list whose {@code toArray} adds a bad element to itself after it took its snapshot. */
    private static final class ChangingList extends ArrayList<Object> {

        private static final long serialVersionUID = 1L;
        private int toArrayCalls;

        ChangingList(Collection<?> start) {
            super(start);
        }

        @Override
        public Object[] toArray() {
            toArrayCalls++;
            Object[] snapshot = super.toArray();
            add(badValue());
            return snapshot;
        }
    }

    private static Map<String, Object> backingOf(List<Object> list) {
        Map<String, Object> backing = new LinkedHashMap<>();
        backing.put(LIST_KEY, list);
        backing.put(SCALAR_KEY, GOOD);
        backing.put(TAIL_KEY, 1);
        return backing;
    }

    @Test
    void aMapIsIteratedExactlyOnce() {
        // Arrange
        Map<String, Object> backing = backingOf(new ArrayList<>(List.of("x")));
        ChangingMap input = new ChangingMap(backing, 0, () -> { });

        // Act
        ConfigValues.copyTree(input);

        // Assert
        assertEquals(1, input.entrySetCalls);
        assertEquals(1, input.iteratorCalls);
    }

    @Test
    void aValueReplacedByABadOneAfterItsEntryWasReadStaysTheValueThatWasRead() {
        // Arrange
        Map<String, Object> backing = backingOf(new ArrayList<>(List.of("x")));
        Runnable replace = () -> backing.put(SCALAR_KEY, badValue());
        ChangingMap input = new ChangingMap(backing, CHANGE_AT_READ, replace);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertTrue(input.isChanged);
        assertEquals(GOOD, result.get(SCALAR_KEY));
        assertEquals(1, result.get(TAIL_KEY));
    }

    @Test
    void aBadElementAddedToAListAfterItsEntryWasReadIsNotInTheResult() {
        // Arrange
        List<Object> list = new ArrayList<>(List.of("x"));
        ChangingMap input =
                new ChangingMap(backingOf(list), CHANGE_AT_READ, () -> list.add(badValue()));

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertTrue(input.isChanged);
        assertEquals(List.of("x"), result.get(LIST_KEY));
        assertEquals(2, list.size());
    }

    @Test
    void aChangeInsideANestedMapAfterItsEntryWasReadIsNotInTheResult() {
        // Arrange
        Map<String, Object> child = new LinkedHashMap<>();
        child.put("k", "v");
        Map<String, Object> backing = new LinkedHashMap<>();
        backing.put(LIST_KEY, child);
        backing.put(SCALAR_KEY, GOOD);
        backing.put(TAIL_KEY, 1);
        ChangingMap input =
                new ChangingMap(backing, CHANGE_AT_READ, () -> child.put("late", badValue()));

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertEquals(Map.of("k", "v"), result.get(LIST_KEY));
        assertFalse(((Map<?, ?>) result.get(LIST_KEY)).containsKey("late"));
    }

    @Test
    void aListThatAddsAnElementToItselfInToArrayGivesWhatToArrayReturned() {
        // Arrange
        ChangingList list = new ChangingList(List.of("x", "y"));
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(LIST_KEY, list);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        assertEquals(List.of("x", "y"), result.get(LIST_KEY));
        assertEquals(3, list.size());
    }

    @Test
    void aListIsReadOnceWhateverItDoesInToArray() {
        // Arrange
        ChangingList list = new ChangingList(List.of("x"));
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(LIST_KEY, list);

        // Act
        ConfigValues.copyTree(input);

        // Assert
        assertEquals(1, list.toArrayCalls);
    }

    @Test
    void aListInsideANestedMapThatChangesInToArrayDoesNotReachTheResult() {
        // Arrange
        Map<String, Object> child = new LinkedHashMap<>();
        child.put(LIST_KEY, new ChangingList(List.of("x")));
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("nested", child);

        // Act
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Assert
        Map<?, ?> copiedChild = (Map<?, ?>) result.get("nested");
        assertEquals(List.of("x"), copiedChild.get(LIST_KEY));
    }

    @Test
    void changingANestedListAfterTheCallLeavesTheResultAsItWas() {
        // Arrange
        List<Object> list = new ArrayList<>(List.of("x"));
        Map<String, Object> child = new LinkedHashMap<>();
        child.put(LIST_KEY, list);
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("nested", child);
        Map<String, Object> result = ConfigValues.copyTree(input);

        // Act
        list.add(badValue());
        list.set(0, "changed");
        child.put("late", badValue());

        // Assert
        Map<?, ?> copiedChild = (Map<?, ?>) result.get("nested");
        assertEquals(List.of("x"), copiedChild.get(LIST_KEY));
        assertEquals(1, copiedChild.size());
    }
}

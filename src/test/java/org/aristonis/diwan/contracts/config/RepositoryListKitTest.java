// --- about start ---
// desc: Tests the list-write checks of the repository kit against a correct repository and broken
// ones.
// outline: RepositoryListKitTest, PushRefusesIndexMapRepository, NonIndexMapAcceptedRepository
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.junit.jupiter.api.Test;

class RepositoryListKitTest {

    private static final String LIST_PREFIX = "repository.list.";
    private static final String UNSUPPORTED_ELEMENT = "repository.list.unsupportedElement";

    private static List<ContractCheck> listChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(LIST_PREFIX))
                .collect(Collectors.toList());
    }

    private static Set<String> failedNames(Supplier<? extends ConfigRepository> factory) {
        return new TreeSet<>(KitCheckNames.failedNames(listChecks(factory)));
    }

    /** Appends on {@code prepend}. */
    private static final class PrependAppendsRepository extends InMemoryConfigRepository {
        @Override
        public void prepend(String key, Object value) {
            super.push(key, value);
        }
    }

    /** Creates a list on {@code push} when the key holds a stored null. */
    private static final class PushOnNullCreatesListRepository extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            if (has(key) && toMap().containsKey(key) && toMap().get(key) == null) {
                set(key, List.of(value));
                return;
            }
            super.push(key, value);
        }
    }

    /** Turns a single value into a list of its text and the new element on {@code push}. */
    private static final class PushStringifiesSingleRepository extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            java.util.Optional<String> text = get(key);
            if (text.isPresent()) {
                set(key, List.of(text.get(), value));
                return;
            }
            super.push(key, value);
        }
    }

    /** Refuses {@code push} and {@code prepend} on a map whose keys are 0 to n-1 out of order. */
    private static final class PushRefusesIndexMapRepository extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            requireNoMap(key);
            super.push(key, value);
        }

        @Override
        public void prepend(String key, Object value) {
            requireNoMap(key);
            super.prepend(key, value);
        }

        private void requireNoMap(String key) {
            if (toMap().get(key) instanceof Map) {
                throw new DiwanContractsConfigNotAListException(key);
            }
        }
    }

    /** Takes a map with the keys 0 and 2 as a list on {@code push} and {@code prepend}. */
    private static final class NonIndexMapAcceptedRepository extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            if (!acceptGapMap(key, value, false)) {
                super.push(key, value);
            }
        }

        @Override
        public void prepend(String key, Object value) {
            if (!acceptGapMap(key, value, true)) {
                super.prepend(key, value);
            }
        }

        private boolean acceptGapMap(String key, Object value, boolean isFirst) {
            if (!(toMap().get(key) instanceof Map<?, ?> branch)
                    || !Set.of("0", "2").equals(branch.keySet())) {
                return false;
            }
            List<Object> elements = new ArrayList<>(List.of(branch.get("0"), branch.get("2")));
            elements.add(isFirst ? 0 : elements.size(), value);
            set(key, elements);
            return true;
        }
    }

    /** Lets {@code push} succeed on a map key by writing the value below it as a new index. */
    private static final class PushOnMapSucceedsRepository extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            if (has(key) && get(key).isEmpty() && keys(key).contains("x")) {
                set(key + ".0", value);
                return;
            }
            super.push(key, value);
        }
    }

    /** Keeps a live list per key, so {@code push} changes a list that {@code toMap} returned. */
    private static final class PushEditsInPlaceRepository extends InMemoryConfigRepository {
        private final Map<String, List<Object>> live = new java.util.HashMap<>();

        @Override
        public void push(String key, Object value) {
            Map<String, Object> before = toMap();
            super.push(key, value);
            if (before.get(key) instanceof List) {
                live.get(key).add(value);
            }
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> view = new java.util.TreeMap<>(super.toMap());
            for (Map.Entry<String, Object> entry : view.entrySet()) {
                if (entry.getValue() instanceof List<?> stored) {
                    List<Object> held = live.computeIfAbsent(
                            entry.getKey(), key -> new ArrayList<Object>(stored));
                    entry.setValue(Collections.unmodifiableList(held));
                }
            }
            return Collections.unmodifiableMap(view);
        }
    }

    /** Returns a modifiable list from {@code getStringList}. */
    private static final class ModifiableListRepository extends InMemoryConfigRepository {
        @Override
        public List<String> getStringList(String key) {
            return new ArrayList<>(super.getStringList(key));
        }
    }

    /** Stores a negative Duration as text on {@code push} and {@code prepend}. */
    private static final class AcceptsNegativeDurationOnPushRepository
            extends InMemoryConfigRepository {
        @Override
        public void push(String key, Object value) {
            super.push(key, withoutNegativeDuration(value));
        }

        @Override
        public void prepend(String key, Object value) {
            super.prepend(key, withoutNegativeDuration(value));
        }

        private static Object withoutNegativeDuration(Object value) {
            if (value instanceof Duration && ((Duration) value).isNegative()) {
                return "negative";
            }
            return value;
        }
    }

    private static ContractCheck unsupportedElementCheck(
            Supplier<? extends ConfigRepository> factory) {
        return listChecks(factory).stream()
                .filter(check -> check.name().equals(UNSUPPORTED_ELEMENT))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void correctRepositoryPassesEveryListCheck() {
        // Arrange
        List<ContractCheck> checks = listChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void checkNamesAreStableAndAllInTheGroup() {
        // Arrange
        List<ContractCheck> checks = listChecks(InMemoryConfigRepository::new);

        // Act
        Set<String> names = checks.stream().map(ContractCheck::name).collect(Collectors.toSet());

        // Assert
        assertTrue(names.contains("repository.list.existingList"));
        assertTrue(names.contains("repository.list.storedNullNotAList"));
        assertTrue(names.contains("repository.list.blockedPathConflicts"));
        assertTrue(names.size() == checks.size());
    }

    @Test
    void prependThatAppendsIsCaught() {
        // Act
        Set<String> failed = failedNames(PrependAppendsRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.existingList"), failed.toString());
    }

    @Test
    void pushOnAStoredNullThatCreatesAListIsCaught() {
        // Act
        Set<String> failed = failedNames(PushOnNullCreatesListRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.storedNullNotAList"), failed.toString());
    }

    @Test
    void pushOnASingleValueThatMakesAListIsCaught() {
        // Act
        Set<String> failed = failedNames(PushStringifiesSingleRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.singleValueNotAList"), failed.toString());
    }

    @Test
    void pushOnAMapKeyThatSucceedsIsCaught() {
        // Act
        Set<String> failed = failedNames(PushOnMapSucceedsRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.mapKeyNotAList"), failed.toString());
    }

    @Test
    void pushOnAMapOfTheKeys0ToNMinus1ThatIsRefusedIsCaught() {
        // Act
        Set<String> failed = failedNames(PushRefusesIndexMapRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.outOfOrderIndexMapBecomesList"),
                failed.toString());
    }

    @Test
    void pushOnAMapWithAGapThatIsAcceptedIsCaught() {
        // Act
        Set<String> failed = failedNames(NonIndexMapAcceptedRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.nonIndexMapNotAList"), failed.toString());
    }

    @Test
    void pushThatEditsAnEarlierListInPlaceIsCaught() {
        // Act
        Set<String> failed = failedNames(PushEditsInPlaceRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.replacesNotEdits"), failed.toString());
    }

    @Test
    void modifiableListReadIsCaught() {
        // Act
        Set<String> failed = failedNames(ModifiableListRepository::new);

        // Assert
        assertTrue(failed.contains("repository.list.readsAreNumericAndUnmodifiable"),
                failed.toString());
    }

    @Test
    void pushOfANegativeDurationIsCaught() {
        // Arrange
        ContractCheck check = unsupportedElementCheck(AcceptsNegativeDurationOnPushRepository::new);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains("push") || error.getMessage().contains("prepend"),
                error.getMessage());
    }

    @Test
    void prependOfANegativeDurationIsCaught() {
        // Arrange
        ContractCheck check = unsupportedElementCheck(AcceptsNegativeDurationOnPushRepository::new);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains("prepend") || error.getMessage().contains("push"),
                error.getMessage());
    }

    @Test
    void failureMessageNamesTheRule() {
        // Arrange
        ContractCheck check = listChecks(PrependAppendsRepository::new).stream()
                .filter(c -> c.name().equals("repository.list.existingList"))
                .findFirst()
                .orElseThrow();

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().startsWith("rule repository.list.existingList: "));
    }
}

// --- about start ---
// desc: Test-only broken repositories for the list checks: push and prepend on stored nulls,
// single values and maps, in-place edits, modifiable reads and negative durations.
// outline: BrokenRepositoryList, cases, PrependAppendsRepository, PushOnNullCreatesListRepository,
// PushStringifiesSingleRepository, PushRefusesIndexMapRepository, NonIndexMapAcceptedRepository,
// PushOnMapSucceedsRepository, PushEditsInPlaceRepository, ModifiableListRepository,
// AcceptsNegativeDurationOnPushRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * The broken repositories of the list checks, each with the checks it must fail.
 *
 * <p>The holder lists 9 rows; the runner pins that count. Every row is compared against the checks
 * named {@code repository.list.} only.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenRepositoryList {

    private static final String SCOPE = "repository.list.";

    private BrokenRepositoryList() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Supplier<ConfigRepository>>> cases() {
        List<BrokenCase<Supplier<ConfigRepository>>> cases = new ArrayList<>();
        cases.add(row("PrependAppendsRepository", PrependAppendsRepository::new,
                "existingList", "indexedChildren", "outOfOrderIndexMapBecomesList"));
        cases.add(row("PushOnNullCreatesListRepository", PushOnNullCreatesListRepository::new,
                "storedNullNotAList"));
        cases.add(row("PushStringifiesSingleRepository", PushStringifiesSingleRepository::new,
                "singleValueNotAList"));
        cases.add(row("PushRefusesIndexMapRepository", PushRefusesIndexMapRepository::new,
                "outOfOrderIndexMapBecomesList"));
        cases.add(row("NonIndexMapAcceptedRepository", NonIndexMapAcceptedRepository::new,
                "nonIndexMapNotAList"));
        cases.add(row("PushOnMapSucceedsRepository", PushOnMapSucceedsRepository::new,
                "mapKeyNotAList"));
        cases.add(row("PushEditsInPlaceRepository", PushEditsInPlaceRepository::new,
                "replacesNotEdits"));
        cases.add(row("ModifiableListRepository", ModifiableListRepository::new,
                "readsAreNumericAndUnmodifiable"));
        cases.add(row("AcceptsNegativeDurationOnPushRepository",
                AcceptsNegativeDurationOnPushRepository::new, "unsupportedElement"));
        return cases;
    }

    private static BrokenCase<Supplier<ConfigRepository>> row(String name,
            Supplier<ConfigRepository> factory, String... failedRules) {
        String[] expected =
                Arrays.stream(failedRules).map(rule -> SCOPE + rule).toArray(String[]::new);
        return new BrokenCase<>(name, SCOPE, factory, expected);
    }

    /** Appends on {@code prepend}. */
    static final class PrependAppendsRepository extends InMemoryConfigRepository {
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
    static final class AcceptsNegativeDurationOnPushRepository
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
}

// --- about start ---
// desc: Test-only broken repositories that break one rule of a set or an index write, for the set
// checks of the repository kit.
// outline: BrokenRepositorySet, cases, parentOf, isStoredList, SetBelowSingleRepository,
// SetBelowListRepository, ConflictOnChildrenRepository, ConflictOnListRepository,
// NoItemCheckRepository, BadIndexFormAcceptedRepository, FalsyDroppedRepository,
// IndexWriteInPlaceRepository, OneDraftSetAllRepository, IndexBeforeValueRepository,
// KeyBelowIndexAcceptedRepository, AliasingRepository, AcceptsMapRepository,
// AcceptsNegativeDurationRepository, AcceptsNonFiniteDoubleRepository,
// ValidateThenCopyRepository, AcceptsNullElementRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.ConfigValues;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory repository that trip the set checks of the repository kit,
 * among them the index writes and the setAll order check that the set checks delegate: a set
 * that is ignored below a value or a list index, conflicts on a branch or a list index write,
 * accepts a bad index form, a map, a negative duration, a non-finite double or a null element,
 * drops a falsy value, edits a returned list in place, keeps or re-copies the caller's list,
 * skips the item check on an index write or checks the index before the value; a setAll that
 * shapes created nodes at the end; and a key below a list index that is accepted at a created
 * node but not below a stored list.
 *
 * <p>The holder lists 19 rows from 17 classes, because {@code NoItemCheckRepository} is built
 * three times with a different value let through; the runner pins the count. The other write rows
 * are in {@link BrokenRepositoryHas} and {@link BrokenRepositorySetAll}. Every row is compared
 * against the checks named {@code repository.write.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenRepositorySet {

    private static final String SCOPE = "repository.write.";
    private static final String SET_BELOW_LIST = SCOPE + "setBelowStoredListWritesByIndex";

    private BrokenRepositorySet() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Supplier<ConfigRepository>>> cases() {
        List<BrokenCase<Supplier<ConfigRepository>>> cases = new ArrayList<>();
        cases.add(row("SetBelowSingleRepository", SetBelowSingleRepository::new,
                SCOPE + "setBelowSingleValueConflicts",
                SCOPE + "keyBelowListIndexRefused"));
        cases.add(row("SetBelowListRepository", SetBelowListRepository::new, SET_BELOW_LIST));
        cases.add(row("ConflictOnChildrenRepository", ConflictOnChildrenRepository::new,
                SCOPE + "setOnKeyWithChildrenReplacesBranch",
                SCOPE + "setReplacesStoredList"));
        cases.add(row("ConflictOnListRepository", ConflictOnListRepository::new,
                SET_BELOW_LIST));
        cases.add(row("NoItemCheckRepository (map)",
                () -> new NoItemCheckRepository(Map.class::isInstance), SET_BELOW_LIST));
        cases.add(row("NoItemCheckRepository (null)",
                () -> new NoItemCheckRepository(Objects::isNull), SET_BELOW_LIST));
        cases.add(row("NoItemCheckRepository (list)",
                () -> new NoItemCheckRepository(List.class::isInstance), SET_BELOW_LIST));
        cases.add(row("BadIndexFormAcceptedRepository", BadIndexFormAcceptedRepository::new,
                SET_BELOW_LIST));
        cases.add(row("FalsyDroppedRepository", FalsyDroppedRepository::new, SET_BELOW_LIST));
        cases.add(row("IndexWriteInPlaceRepository", IndexWriteInPlaceRepository::new,
                SET_BELOW_LIST));
        cases.add(row("OneDraftSetAllRepository", OneDraftSetAllRepository::new,
                SCOPE + "setAllWritesInOrder"));
        cases.add(row("IndexBeforeValueRepository", IndexBeforeValueRepository::new,
                SET_BELOW_LIST));
        cases.add(row("KeyBelowIndexAcceptedRepository", KeyBelowIndexAcceptedRepository::new,
                SCOPE + "keyBelowListIndexRefused"));
        cases.add(row("AliasingRepository", AliasingRepository::new,
                SCOPE + "setCopiesTheList",
                SET_BELOW_LIST,
                SCOPE + "setAllWritesInOrder",
                SCOPE + "setValidatesTheCopy"));
        cases.add(row("AcceptsMapRepository", AcceptsMapRepository::new,
                SCOPE + "setRefusesMap",
                SET_BELOW_LIST));
        cases.add(row("AcceptsNullElementRepository", AcceptsNullElementRepository::new,
                SCOPE + "setReportsNullElementAsNullType"));
        cases.add(row("AcceptsNegativeDurationRepository",
                AcceptsNegativeDurationRepository::new,
                SCOPE + "setRefusesNegativeDuration"));
        cases.add(row("AcceptsNonFiniteDoubleRepository",
                AcceptsNonFiniteDoubleRepository::new,
                SCOPE + "setRefusesNonFiniteDouble"));
        cases.add(row("ValidateThenCopyRepository", ValidateThenCopyRepository::new,
                SCOPE + "setValidatesTheCopy",
                SET_BELOW_LIST,
                SCOPE + "setAllWritesInOrder"));
        return cases;
    }

    private static BrokenCase<Supplier<ConfigRepository>> row(
            String name, Supplier<ConfigRepository> factory, String... expectedFailed) {
        return new BrokenCase<>(name, SCOPE, factory, expectedFailed);
    }

    private static String parentOf(String key) {
        int dot = key.lastIndexOf('.');
        return dot < 0 ? null : key.substring(0, dot);
    }

    private static boolean isStoredList(ConfigRepository repository, String key) {
        if (key == null) {
            return false;
        }
        Object node = repository.toMap();
        for (String name : key.split("\\.")) {
            if (!(node instanceof Map<?, ?> branch)) {
                return false;
            }
            node = branch.get(name);
        }
        return node instanceof List;
    }

    /** Silently ignores a set below a single value. */
    private static final class SetBelowSingleRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            String parent = parentOf(key);
            if (parent != null && super.get(parent).isPresent()) {
                return;
            }
            super.set(key, value);
        }
    }

    /** Silently ignores a set below an indexed element, as below a stored list. */
    private static final class SetBelowListRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            if (key.matches(".*\\.[0-9]+") && isStoredList(this, parentOf(key))) {
                return;
            }
            super.set(key, value);
        }
    }

    /** Refuses a set on a key that has children, as before branches were replaced. */
    private static final class ConflictOnChildrenRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            if (!keys(key).isEmpty()) {
                throw new DiwanContractsConfigSetConflictException(key);
            }
            super.set(key, value);
        }
    }

    /** Refuses every index write below a stored list, as before index writes were allowed. */
    private static final class ConflictOnListRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            if (key.matches(".*\\.[0-9]+") && isStoredList(this, parentOf(key))) {
                throw new DiwanContractsConfigSetConflictException(key);
            }
            super.set(key, value);
        }
    }

    /** Writes a refused value below a stored list instead of refusing it: no item check. */
    private static final class NoItemCheckRepository extends InMemoryConfigRepository {
        private final Predicate<Object> isLetThrough;

        NoItemCheckRepository(Predicate<Object> isLetThrough) {
            this.isLetThrough = isLetThrough;
        }

        @Override
        public void set(String key, Object value) {
            if (isLetThrough.test(value) && isStoredList(this, parentOf(key))) {
                super.set(key, "map");
                return;
            }
            super.set(key, value);
        }
    }

    /** Reads an index in a lenient form, such as 01, +1 or a digit outside ASCII. */
    private static final class BadIndexFormAcceptedRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            String parent = parentOf(key);
            if (isStoredList(this, parent)) {
                Integer index = lenientIndex(key.substring(parent.length() + 1));
                if (index != null) {
                    super.set(parent + "." + index, value);
                    return;
                }
            }
            super.set(key, value);
        }

        private static Integer lenientIndex(String name) {
            try {
                return Integer.parseInt(name);
            } catch (NumberFormatException notAnInteger) {
                return null;
            }
        }
    }

    /** Drops an empty text, a zero and a false written at an index of a stored list. */
    private static final class FalsyDroppedRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            boolean isFalsy = "".equals(value) || Integer.valueOf(0).equals(value)
                    || Boolean.FALSE.equals(value);
            if (isFalsy && isStoredList(this, parentOf(key))) {
                return;
            }
            super.set(key, value);
        }
    }

    /** Edits in place the list that an earlier toMap returned, on an index write. */
    private static final class IndexWriteInPlaceRepository extends InMemoryConfigRepository {
        private final Map<String, List<Object>> handed = new HashMap<>();

        @Override
        public void set(String key, Object value) {
            super.set(key, value);
            String parent = parentOf(key);
            List<Object> list = parent == null ? null : handed.get(parent);
            if (list == null) {
                return;
            }
            int index = Integer.parseInt(key.substring(parent.length() + 1));
            if (index < list.size()) {
                list.set(index, value);
            } else {
                list.add(value);
            }
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> copy = new LinkedHashMap<>(super.toMap());
            for (Map.Entry<String, Object> entry : copy.entrySet()) {
                if (entry.getValue() instanceof List<?> stored) {
                    List<Object> mutable = new ArrayList<>(stored);
                    handed.put(entry.getKey(), mutable);
                    entry.setValue(mutable);
                }
            }
            return copy;
        }
    }

    /** Applies a setAll in one draft, so a node made by index 0 is shaped at the end as a map. */
    private static final class OneDraftSetAllRepository extends InMemoryConfigRepository {
        @Override
        public void setAll(Map<String, ?> values) {
            Map<String, Object> early = new LinkedHashMap<>();
            Map<String, Object> late = new LinkedHashMap<>();
            for (Map.Entry<String, ?> entry : new ArrayList<>(values.entrySet())) {
                String parent = parentOf(entry.getKey());
                boolean isFirstIndex = parent != null && entry.getKey().endsWith(".0")
                        && !has(parent);
                (isFirstIndex ? late : early).put(entry.getKey(), entry.getValue());
            }
            early.putAll(late);
            super.setAll(early);
        }
    }

    /** Checks the index before the value, so a bad value past the end is a conflict. */
    private static final class IndexBeforeValueRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            String parent = parentOf(key);
            boolean isBadValue = value == null || value instanceof Map;
            if (isBadValue && key.matches(".*\\.[0-9]{1,6}") && isStoredList(this, parent)
                    && Integer.parseInt(key.substring(parent.length() + 1))
                            >= getStringList(parent).size()) {
                throw new DiwanContractsConfigSetConflictException(key);
            }
            super.set(key, value);
        }
    }

    /** Accepts a key below the index 0 of a created node, under a map key standing in for 0. */
    private static final class KeyBelowIndexAcceptedRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            try {
                super.set(key, value);
            } catch (DiwanContractsConfigUnsupportedValueException refused) {
                if (!key.contains(".0.")
                        || isStoredList(this, key.substring(0, key.indexOf(".0.")))) {
                    throw refused;
                }
                super.set(key.replace(".0.", ".zero."), value);
            }
        }
    }

    /** Keeps the caller's list and shows it in the reads of a top-level key. */
    private static final class AliasingRepository extends InMemoryConfigRepository {
        private final Map<String, List<?>> aliased = new HashMap<>();

        @Override
        public void set(String key, Object value) {
            super.set(key, value);
            aliased.remove(key);
            if (value instanceof List<?> list) {
                aliased.put(key, list);
            }
        }

        @Override
        public List<String> getStringList(String key) {
            List<?> list = aliased.get(key);
            if (list == null) {
                return super.getStringList(key);
            }
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> snapshot = new HashMap<>(super.toMap());
            snapshot.putAll(aliased);
            return snapshot;
        }
    }

    /** Stores a map value as text instead of refusing it. */
    private static final class AcceptsMapRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            super.set(key, value instanceof Map ? "map" : value);
        }
    }

    /** Accepts a negative duration, alone or as a list element. */
    private static final class AcceptsNegativeDurationRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            boolean isNegative = value instanceof Duration span && span.isNegative();
            super.set(key, isNegative ? "negative" : value);
        }
    }

    /** Accepts NaN and infinite doubles, alone or as a list element. */
    private static final class AcceptsNonFiniteDoubleRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            super.set(key, accepted(value));
        }

        private static Object accepted(Object value) {
            if (value instanceof Double number && !Double.isFinite(number)) {
                return "non-finite";
            }
            if (value instanceof List<?> list) {
                List<Object> kept = new ArrayList<>();
                for (Object element : list) {
                    kept.add(accepted(element));
                }
                return kept;
            }
            return value;
        }
    }

    /** Validates the caller's list, then copies it again, so a change in between is stored. */
    private static final class ValidateThenCopyRepository extends InMemoryConfigRepository {
        private final Map<String, List<?>> unvalidated = new HashMap<>();

        @Override
        public void set(String key, Object value) {
            super.set(key, value instanceof List<?> list
                    ? ConfigValues.copyForSet(key, list) : value);
            unvalidated.remove(key);
            if (value instanceof List<?> list) {
                unvalidated.put(key, new ArrayList<>(list));
            }
        }

        @Override
        public List<String> getStringList(String key) {
            List<?> list = unvalidated.get(key);
            if (list == null) {
                return super.getStringList(key);
            }
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> snapshot = new HashMap<>(super.toMap());
            snapshot.putAll(unvalidated);
            return snapshot;
        }
    }

    /** Drops a null element from a list instead of refusing it. */
    private static final class AcceptsNullElementRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            if (value instanceof List<?> list) {
                List<Object> kept = new ArrayList<>();
                for (Object element : list) {
                    if (element != null) {
                        kept.add(element);
                    }
                }
                super.set(key, kept);
                return;
            }
            super.set(key, value);
        }
    }
}

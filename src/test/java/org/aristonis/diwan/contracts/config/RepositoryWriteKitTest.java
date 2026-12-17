// --- about start ---
// desc: Tests the write checks of the repository kit against a correct repository and broken ones:
// a set that is ignored below a value or a list index, conflicts on a branch or a list index
// write, accepts a bad index form, drops a falsy value, edits a returned list in place, or
// skips the item check on an index write or checks the index before the value; a setAll that
// shapes created nodes at the end; and a key below a list index that is accepted at a
// created node but not below a stored list.
// outline: RepositoryWriteKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class RepositoryWriteKitTest {

    private static final String WRITE_PREFIX = "repository.write.";
    private static final String SET_BELOW_SINGLE = WRITE_PREFIX + "setBelowSingleValueConflicts";
    private static final String SET_BELOW_LIST = WRITE_PREFIX + "setBelowStoredListWritesByIndex";
    private static final String SET_ALL_ORDER = WRITE_PREFIX + "setAllWritesInOrder";
    private static final String KEY_BELOW_INDEX = WRITE_PREFIX + "keyBelowListIndexRefused";
    private static final String REPLACES_BRANCH =
            WRITE_PREFIX + "setOnKeyWithChildrenReplacesBranch";
    private static final String STORED_NULL = WRITE_PREFIX + "storedNullReadsEmpty";
    private static final String HAS = WRITE_PREFIX + "hasValueNullAndMissing";
    private static final String COPIES = WRITE_PREFIX + "setCopiesTheList";
    private static final String ALL_UNSUPPORTED = WRITE_PREFIX + "setAllIsAllOrNothingOnUnsupportedValue";
    private static final String ALL_CONFLICT = WRITE_PREFIX + "setAllIsAllOrNothingOnConflict";
    private static final String ALL_CLASH = WRITE_PREFIX + "setAllClashAppliesNothing";
    private static final String REFUSES_MAP = WRITE_PREFIX + "setRefusesMap";
    private static final String NEGATIVE_DURATION = WRITE_PREFIX + "setRefusesNegativeDuration";
    private static final String NON_FINITE_DOUBLE = WRITE_PREFIX + "setRefusesNonFiniteDouble";
    private static final String VALIDATES_COPY = WRITE_PREFIX + "setValidatesTheCopy";
    private static final String NO_LOCK = WRITE_PREFIX + "noLockWhileCallerCodeRuns";
    private static final String NULL_ELEMENT = WRITE_PREFIX + "setReportsNullElementAsNullType";

    private static List<ContractCheck> writeChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(WRITE_PREFIX))
                .collect(Collectors.toList());
    }

    private static Set<String> failedNames(Supplier<? extends ConfigRepository> factory) {
        return new TreeSet<>(KitCheckNames.failedNames(writeChecks(factory)));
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

    /** Stores a stored null as the text null. */
    private static final class NullAsTextRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            super.set(key, value == null ? "null" : value);
        }
    }

    /** Says a stored null is not present. */
    private static final class HasFalseForNullRepository extends InMemoryConfigRepository {
        @Override
        public boolean has(String key) {
            return super.has(key) && !(super.get(key).isEmpty() && keys(key).isEmpty());
        }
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

    /** Applies a map entry by entry, so a failure leaves the earlier entries stored. */
    private static final class PartialSetAllRepository extends InMemoryConfigRepository {
        @Override
        public void setAll(Map<String, ?> values) {
            for (Map.Entry<String, ?> entry : new ArrayList<>(values.entrySet())) {
                set(entry.getKey(), entry.getValue());
            }
        }
    }

    /** Accepts a key and its own child in one map and skips the entry that conflicts. */
    private static final class ClashAcceptingRepository extends InMemoryConfigRepository {
        @Override
        public void setAll(Map<String, ?> values) {
            try {
                super.setAll(values);
            } catch (DiwanContractsConfigException error) {
                if (error.errorCode() != DiwanContractsErrorCode.CONFIG_KEYS_CLASH) {
                    throw error;
                }
                for (Map.Entry<String, ?> entry : new ArrayList<>(values.entrySet())) {
                    try {
                        set(entry.getKey(), entry.getValue());
                    } catch (DiwanContractsConfigException skipped) {
                        // The mutant skips the entry that conflicts, to show the clash is lost.
                    }
                }
            }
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
            super.set(key, value instanceof Duration span && span.isNegative() ? "negative" : value);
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

    /** Walks the caller's list while it holds the lock that every write needs. */
    private static final class LockedWalkRepository extends InMemoryConfigRepository {
        private final Object lock = new Object();

        @Override
        public void set(String key, Object value) {
            synchronized (lock) {
                if (value instanceof List<?> list) {
                    for (Object element : list) {
                        Objects.requireNonNull(element.toString());
                    }
                }
                super.set(key, value);
            }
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

    @Test
    void writeChecksExistAndPassForACorrectRepository() {
        // Arrange
        List<ContractCheck> checks = writeChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void everyWriteCheckGetsItsOwnFreshRepository() {
        // Arrange
        List<InMemoryConfigRepository> built = new ArrayList<>();
        Supplier<ConfigRepository> factory = () -> {
            InMemoryConfigRepository repository = new InMemoryConfigRepository();
            built.add(repository);
            return repository;
        };
        List<ContractCheck> checks = writeChecks(factory);

        // Act
        checks.forEach(ContractCheck::run);

        // Assert
        assertTrue(built.size() >= checks.size());
    }

    @Test
    void aStoredNullKeptAsTheTextNullFailsTheStoredNullCheck() {
        // Act
        Set<String> failed = failedNames(NullAsTextRepository::new);

        // Assert
        assertTrue(failed.contains(STORED_NULL), failed.toString());
    }

    @Test
    void hasFalseForAStoredNullFailsTheHasCheck() {
        // Act
        Set<String> failed = failedNames(HasFalseForNullRepository::new);

        // Assert
        assertTrue(failed.contains(HAS), failed.toString());
    }

    @Test
    void aSetBelowASingleValueThatSucceedsFailsTheConflictCheck() {
        // Act
        Set<String> failed = failedNames(SetBelowSingleRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_SINGLE), failed.toString());
    }

    @Test
    void aSetBelowAStoredListThatSucceedsFailsTheListConflictCheck() {
        // Act
        Set<String> failed = failedNames(SetBelowListRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void aSetOnAKeyWithChildrenThatConflictsFailsTheBranchReplaceCheck() {
        // Act
        Set<String> failed = failedNames(ConflictOnChildrenRepository::new);

        // Assert
        assertTrue(failed.contains(REPLACES_BRANCH), failed.toString());
    }

    @Test
    void anIndexWriteBelowAStoredListThatConflictsFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(ConflictOnListRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexWriteThatAcceptsAMapFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(() -> new NoItemCheckRepository(Map.class::isInstance));

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexWriteThatAcceptsANullFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(() -> new NoItemCheckRepository(Objects::isNull));

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexWriteThatAcceptsAListFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(() -> new NoItemCheckRepository(List.class::isInstance));

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexInABadFormThatIsAcceptedFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(BadIndexFormAcceptedRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexWriteThatDropsAFalsyValueFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(FalsyDroppedRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void anIndexWriteThatEditsAnEarlierListFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(IndexWriteInPlaceRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void aSetAllThatShapesCreatedNodesAtTheEndFailsTheOrderCheck() {
        // Act
        Set<String> failed = failedNames(OneDraftSetAllRepository::new);

        // Assert
        assertTrue(failed.contains(SET_ALL_ORDER), failed.toString());
    }

    @Test
    void anIndexCheckedBeforeTheValueFailsTheIndexWriteCheck() {
        // Act
        Set<String> failed = failedNames(IndexBeforeValueRepository::new);

        // Assert
        assertTrue(failed.contains(SET_BELOW_LIST), failed.toString());
    }

    @Test
    void aKeyBelowAListIndexThatIsAcceptedFailsTheKeyBelowIndexCheck() {
        // Act
        Set<String> failed = failedNames(KeyBelowIndexAcceptedRepository::new);

        // Assert
        assertTrue(failed.contains(KEY_BELOW_INDEX), failed.toString());
    }

    @Test
    void aSetThatKeepsTheCallersListFailsTheCopyCheck() {
        // Act
        Set<String> failed = failedNames(AliasingRepository::new);

        // Assert
        assertTrue(failed.contains(COPIES), failed.toString());
    }

    @Test
    void aSetAllThatAppliesPartOfTheMapFailsTheAllOrNothingChecks() {
        // Act
        Set<String> failed = failedNames(PartialSetAllRepository::new);

        // Assert
        assertTrue(failed.contains(ALL_UNSUPPORTED), failed.toString());
        assertTrue(failed.contains(ALL_CONFLICT), failed.toString());
    }

    @Test
    void aSetAllThatAcceptsAKeyAndItsChildFailsTheClashCheck() {
        // Act
        Set<String> failed = failedNames(ClashAcceptingRepository::new);

        // Assert
        assertTrue(failed.contains(ALL_CLASH), failed.toString());
    }

    @Test
    void aSetThatAcceptsAMapValueFailsTheMapCheck() {
        // Act
        Set<String> failed = failedNames(AcceptsMapRepository::new);

        // Assert
        assertTrue(failed.contains(REFUSES_MAP), failed.toString());
    }

    @Test
    void aSetThatAcceptsANullListElementFailsTheNullElementCheck() {
        // Act
        Set<String> failed = failedNames(AcceptsNullElementRepository::new);

        // Assert
        assertTrue(failed.contains(NULL_ELEMENT), failed.toString());
    }

    @Test
    void aSetThatAcceptsANegativeDurationFailsTheNegativeDurationCheck() {
        // Act
        Set<String> failed = failedNames(AcceptsNegativeDurationRepository::new);

        // Assert
        assertTrue(failed.contains(NEGATIVE_DURATION), failed.toString());
    }

    @Test
    void aSetThatAcceptsANonFiniteDoubleFailsTheNonFiniteDoubleCheck() {
        // Act
        Set<String> failed = failedNames(AcceptsNonFiniteDoubleRepository::new);

        // Assert
        assertTrue(failed.contains(NON_FINITE_DOUBLE), failed.toString());
    }

    @Test
    void aSetThatValidatesTheCallersListAndThenCopiesItFailsTheCopyValidationCheck() {
        // Act
        Set<String> failed = failedNames(ValidateThenCopyRepository::new);

        // Assert
        assertTrue(failed.contains(VALIDATES_COPY), failed.toString());
    }

    @Test
    void aSetThatWalksTheCallersListUnderItsLockFailsTheNoLockCheck() {
        // Act
        Set<String> failed = failedNames(LockedWalkRepository::new);

        // Assert
        assertTrue(failed.contains(NO_LOCK), failed.toString());
    }
}

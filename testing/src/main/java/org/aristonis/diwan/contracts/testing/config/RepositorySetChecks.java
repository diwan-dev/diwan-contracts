// --- about start ---
// desc: The set rules of a repository: set creates a nested path, replaces, conflicts below a
// single value, refuses unsupported values, and copies and validates a list; the index-write
// rules are in RepositoryIndexWriteChecks and run in their place here.
// outline: RepositorySetChecks, of, setCreatesNestedPath, setReplaces,
// setBelowSingleValueConflicts, setBelowStoredNullConflicts, setOnKeyWithChildrenReplacesBranch,
// setReplacesStoredList, setRefusesMap, setRefusesCustomObject, setRefusesNegativeDuration,
// setRefusesNonFiniteDouble, setRefusesNestedList, setReportsNullElementAsNullType,
// setCopiesTheList, setValidatesTheCopy, ChangingList
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.INVALID_TEXT;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.SERVERS;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.fresh;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.pairs;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the set rules of a repository.
 *
 * <p>Check names have the shape {@code repository.write.<rule>} and never change once shipped.
 */
final class RepositorySetChecks {

    private static final String NULL_TYPE = "null";

    private RepositorySetChecks() {}

    /**
     * A caller's list that is valid on its first read of each element and changes during the
     * first pass: the first read of the last element swaps one element for an unsupported object.
     */
    private static final class ChangingList extends AbstractList<Object> {
        private static final int TRIGGER_INDEX = 1;

        private final Object[] items = {"x", "y"};
        private final int swappedIndex;
        private boolean isTriggered;

        ChangingList(int swappedIndex) {
            this.swappedIndex = swappedIndex;
        }

        @Override
        public int size() {
            return items.length;
        }

        @Override
        public Object get(int index) {
            Object value = items[index];
            if (index == TRIGGER_INDEX && !isTriggered) {
                isTriggered = true;
                items[swappedIndex] = new RepositoryKit.Custom();
            }
            return value;
        }
    }

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's supplier of a fresh, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("setCreatesNestedPath", () -> setCreatesNestedPath(factory)));
        checks.add(check("setReplaces", () -> setReplaces(factory)));
        checks.add(check("setBelowSingleValueConflicts",
                () -> setBelowSingleValueConflicts(factory)));
        checks.add(check("setBelowStoredNullConflicts",
                () -> setBelowStoredNullConflicts(factory)));
        checks.add(RepositoryIndexWriteChecks.check(factory));
        checks.add(RepositoryIndexWriteChecks.setAllCheck(factory));
        checks.add(RepositoryIndexWriteChecks.keyBelowIndexCheck(factory));
        checks.add(check("setOnKeyWithChildrenReplacesBranch",
                () -> setOnKeyWithChildrenReplacesBranch(factory)));
        checks.add(check("setReplacesStoredList", () -> setReplacesStoredList(factory)));
        checks.add(check("setRefusesMap", () -> setRefusesMap(factory)));
        checks.add(check("setRefusesCustomObject", () -> setRefusesCustomObject(factory)));
        checks.add(check("setRefusesNegativeDuration",
                () -> setRefusesNegativeDuration(factory)));
        checks.add(check("setRefusesNonFiniteDouble",
                () -> setRefusesNonFiniteDouble(factory)));
        checks.add(check("setRefusesNestedList", () -> setRefusesNestedList(factory)));
        checks.add(check("setReportsNullElementAsNullType",
                () -> setReportsNullElementAsNullType(factory)));
        checks.add(check("setCopiesTheList", () -> setCopiesTheList(factory)));
        checks.add(check("setValidatesTheCopy", () -> setValidatesTheCopy(factory)));
        return Collections.unmodifiableList(new ArrayList<>(checks));
    }

    private static void setCreatesNestedPath(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);

        repository.set("a.b.c", 5);

        Verify.isTrue(repository.get("a.b.c").equals(Optional.of("5")),
                "set did not store the value at a nested path");
        Verify.isTrue(repository.has("a") && repository.has("a.b"),
                "set did not create the path above the key");
    }

    private static void setReplaces(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", "old");

        repository.set("a", "new");

        Verify.isTrue(repository.get("a").equals(Optional.of("new")),
                "set did not replace the value of the key");
    }

    private static void setBelowSingleValueConflicts(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", 1);
        Map<String, Object> before = repository.toMap();

        ConfigVerify.expectConfig(
                DiwanContractsConfigSetConflictException.class,
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                () -> repository.set("a.b", 2));

        Verify.isTrue(repository.toMap().equals(before),
                "a conflicting set below a single value changed the state");
        Verify.isTrue(!repository.has("a.b"), "a conflicting set stored the key");
    }

    private static void setBelowStoredNullConflicts(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", null);
        Map<String, Object> before = repository.toMap();

        ConfigVerify.expectConfig(
                DiwanContractsConfigSetConflictException.class,
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                () -> repository.set("a.b", 2));

        Verify.isTrue(repository.toMap().equals(before),
                "a conflicting set below a stored null changed the state");
        Verify.isTrue(repository.has("a") && !repository.has("a.b"),
                "a conflicting set below a stored null replaced the null");
    }

    private static void setOnKeyWithChildrenReplacesBranch(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a.b", 1);

        repository.set("a", 2);

        Verify.isTrue(repository.toMap().equals(pairs("a", 2)),
                "a set on a key with children did not replace the branch");
        Verify.isTrue(!repository.has("a.b"), "a set on a key with children kept a child");
        Verify.isTrue(repository.keys("a").isEmpty(),
                "a set on a key with children left names below the key");

        repository.set(SERVERS, new ArrayList<>(Arrays.asList("x", "y")));
        repository.set(SERVERS, "v");

        Verify.isTrue(repository.toMap().equals(pairs("a", 2, SERVERS, "v")),
                "a set on a key that holds a list did not replace the list");
        Verify.isTrue(!repository.has(SERVERS + ".0"),
                "a set on a key that holds a list kept an element");
    }

    private static void setReplacesStoredList(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set(SERVERS, new ArrayList<>(Arrays.asList("x", "y")));

        repository.set(SERVERS, "one");

        Verify.isTrue(repository.get(SERVERS).equals(Optional.of("one")),
                "set did not replace a stored list with a single value");
    }

    private static void setRefusesMap(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);

        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("a", new LinkedHashMap<String, Object>()));

        Verify.isTrue(!repository.has("a"), "a refused map value was stored");
    }

    private static void setRefusesCustomObject(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);

        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("a", new RepositoryKit.Custom()));

        Verify.isTrue(!repository.has("a"), "a refused custom object was stored");
    }

    private static void setRefusesNegativeDuration(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Object> withNegative = new ArrayList<>();
        withNegative.add(Duration.ofSeconds(5));
        withNegative.add(Duration.ofSeconds(-5));

        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("a", Duration.ofSeconds(-5)));
        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("b", withNegative));

        Verify.isTrue(!repository.has("a"), "a refused negative duration was stored");
        Verify.isTrue(!repository.has("b"), "a list with a negative duration was stored");
    }

    private static void setRefusesNonFiniteDouble(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        double[] refused = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};

        for (double value : refused) {
            ConfigVerify.expectConfig(
                    DiwanContractsConfigUnsupportedValueException.class,
                    DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    () -> repository.set("a", value));
            List<Object> withValue = new ArrayList<>(Arrays.asList(1.5, value));
            ConfigVerify.expectConfig(
                    DiwanContractsConfigUnsupportedValueException.class,
                    DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    () -> repository.set("b", withValue));
        }

        Verify.isTrue(!repository.has("a"), "a refused non-finite double was stored");
        Verify.isTrue(!repository.has("b"), "a list with a non-finite double was stored");
    }

    private static void setRefusesNestedList(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Object> nested = new ArrayList<>();
        nested.add(new ArrayList<>(Arrays.asList("x")));

        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("a", nested));

        Verify.isTrue(!repository.has("a"), "a refused nested list was stored");
    }

    private static void setReportsNullElementAsNullType(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Object> withNull = new ArrayList<>();
        withNull.add("x");
        withNull.add(null);

        DiwanContractsConfigUnsupportedValueException error = ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.set("a", withNull));

        Verify.isTrue(NULL_TYPE.equals(error.context().get("type")),
                "the error of a null list element does not report the type null");
        Verify.isTrue(!repository.has("a"), "a list with a null element was stored");
    }

    private static void setCopiesTheList(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Object> callers = new ArrayList<>(Arrays.asList("x", "y"));
        repository.set(SERVERS, callers);
        Map<String, Object> earlier = repository.toMap();

        callers.add("z");
        callers.set(0, "changed");

        Verify.isTrue(repository.getStringList(SERVERS).equals(Arrays.asList("x", "y")),
                "changing the caller's list after set changed the stored list");
        Verify.isTrue(earlier.get(SERVERS).equals(Arrays.asList("x", "y")),
                "changing the caller's list after set changed an earlier toMap result");
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("x", "y")),
                "changing the caller's list after set changed the stored list in toMap");
    }

    private static void setValidatesTheCopy(Supplier<? extends ConfigRepository> factory) {
        int[] swappedIndexes = {1, 0};
        for (int swapped : swappedIndexes) {
            ConfigRepository repository = fresh(factory);
            String what = "a caller's list that changes while it is read";

            boolean isRefused = false;
            try {
                repository.set(SERVERS, new ChangingList(swapped));
            } catch (DiwanContractsConfigException error) {
                isRefused = true;
                Verify.isTrue(
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE.equals(error.errorCode()),
                        what + " was refused with another error code than"
                                + " CONFIG_UNSUPPORTED_VALUE");
            }

            if (isRefused) {
                Verify.isTrue(!repository.has(SERVERS), what + " was refused but still stored");
            } else {
                Object stored = repository.toMap().get(SERVERS);
                Verify.isTrue(!(stored instanceof List<?> list
                                && list.stream().anyMatch(
                                        element -> element instanceof RepositoryKit.Custom)),
                        what + " stored an element that was never validated");
                Verify.isTrue(!repository.getStringList(SERVERS).contains(INVALID_TEXT),
                        what + " stored an element that was never validated");
            }
        }
    }
}

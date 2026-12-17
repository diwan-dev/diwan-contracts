// --- about start ---
// desc: The write rules of a repository: has, stored null, set and setAll; the index-write rule
// is in RepositoryIndexWriteChecks and runs in its place here.
// outline: RepositoryWriteChecks, of, hasValueNullAndMissing, hasBranch, storedNullReadsEmpty,
// storedNullIsNotText, setCreatesNestedPath, setReplaces, setBelowSingleValueConflicts,
// setBelowStoredNullConflicts, setOnKeyWithChildrenReplacesBranch, setReplacesStoredList,
// setRefusesMap, setRefusesCustomObject, setRefusesNegativeDuration, setRefusesNonFiniteDouble,
// setRefusesNestedList, setReportsNullElementAsNullType, setCopiesTheList, setValidatesTheCopy,
// noLockWhileCallerCodeRuns, setAllStoresManyAndKeepsArgument,
// setAllIsAllOrNothingOnUnsupportedValue, setAllIsAllOrNothingOnConflict,
// setAllClashAppliesNothing
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.time.Duration;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The checks of the write rules of a repository: has, the stored null, set and setAll.
 *
 * <p>Check names have the shape {@code repository.write.<rule>} and never change once shipped.
 */
final class RepositoryWriteChecks {

    private static final String GROUP = "repository.write.";
    private static final String SERVERS = "servers";
    private static final String NULL_TYPE = "null";
    private static final String INVALID_TEXT = "unsupported-element";
    private static final String PROBE = "probe";

    private RepositoryWriteChecks() {}

    /** An enum for the typed reads of a stored null. */
    private enum Mode {
        FAST
    }

    /** A value of a type the repository does not accept. */
    private static final class Custom {
        @Override
        public String toString() {
            return INVALID_TEXT;
        }
    }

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
                items[swappedIndex] = new Custom();
            }
            return value;
        }
    }

    /**
     * A caller's list whose first element read runs a thread that uses the repository, then waits
     * a bounded time for that thread.
     */
    private static final class ProbingList extends AbstractList<Object> {
        private final AtomicBoolean isStarted = new AtomicBoolean();
        private final CountDownLatch done = new CountDownLatch(1);
        private final ExecutorService pool;
        private final ConfigRepository repository;
        private volatile Future<Boolean> probe;

        ProbingList(ExecutorService pool, ConfigRepository repository) {
            this.pool = pool;
            this.repository = repository;
        }

        Future<Boolean> probe() {
            return probe;
        }

        @Override
        public int size() {
            return 2;
        }

        @Override
        public Object get(int index) {
            if (isStarted.compareAndSet(false, true)) {
                probe = pool.submit(() -> {
                    repository.set(PROBE, 1);
                    repository.get(PROBE);
                    done.countDown();
                    return Boolean.TRUE;
                });
                ConcurrentRun.awaitLatch(done, ConcurrentRun.PROBE_WAIT_SECONDS,
                        "set called code of the caller's list while holding its write lock: a"
                                + " write from another thread did not finish in time",
                        "write probe");
            }
            return index == 0 ? "x" : "y";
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
        checks.add(check("hasValueNullAndMissing", () -> hasValueNullAndMissing(factory)));
        checks.add(check("hasBranch", () -> hasBranch(factory)));
        checks.add(check("storedNullReadsEmpty", () -> storedNullReadsEmpty(factory)));
        checks.add(check("storedNullIsNotText", () -> storedNullIsNotText(factory)));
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
        checks.add(check("noLockWhileCallerCodeRuns", () -> noLockWhileCallerCodeRuns(factory)));
        checks.add(check("setAllStoresManyAndKeepsArgument",
                () -> setAllStoresManyAndKeepsArgument(factory)));
        checks.add(check("setAllIsAllOrNothingOnUnsupportedValue",
                () -> setAllIsAllOrNothingOnUnsupportedValue(factory)));
        checks.add(check("setAllIsAllOrNothingOnConflict",
                () -> setAllIsAllOrNothingOnConflict(factory)));
        checks.add(check("setAllClashAppliesNothing", () -> setAllClashAppliesNothing(factory)));
        return Collections.unmodifiableList(new ArrayList<>(checks));
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static ConfigRepository fresh(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = factory.get();
        if (repository == null) {
            Verify.fail("the factory returned null instead of a repository");
        }
        return repository;
    }

    private static Map<String, Object> pairs(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            map.put((String) keysAndValues[index], keysAndValues[index + 1]);
        }
        return map;
    }

    private static void hasValueNullAndMissing(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", 1);
        repository.set("b", null);

        Verify.isTrue(repository.has("a"), "has is false for a key that holds a value");
        Verify.isTrue(repository.has("b"), "has is false for a stored null");
        Verify.isTrue(!repository.has("c"), "has is true for a key that holds nothing");
    }

    private static void hasBranch(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a.b", 1);

        Verify.isTrue(repository.has("a"), "has is false for a key that has children");
        Verify.isTrue(!repository.get("a").isPresent(),
                "a key that has children reads a text instead of empty");
    }

    private static void storedNullReadsEmpty(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("b", null);

        Verify.isTrue(repository.get("b").equals(Optional.empty()),
                "a stored null does not read as an empty text");
        Verify.isTrue(repository.getInt("b").equals(Optional.empty()),
                "a stored null does not read as an empty int");
        Verify.isTrue(repository.getLong("b").equals(Optional.empty()),
                "a stored null does not read as an empty long");
        Verify.isTrue(repository.getDouble("b").equals(Optional.empty()),
                "a stored null does not read as an empty double");
        Verify.isTrue(repository.getBoolean("b").equals(Optional.empty()),
                "a stored null does not read as an empty boolean");
        Optional<Mode> mode = repository.getEnum("b", Mode.class);
        Verify.isTrue(mode.equals(Optional.empty()), "a stored null does not read as an empty enum");
        Optional<Duration> duration = repository.getDuration("b");
        Verify.isTrue(duration.equals(Optional.empty()),
                "a stored null does not read as an empty duration");
        List<String> list = repository.getStringList("b");
        Verify.isTrue(list != null && list.isEmpty(),
                "a stored null does not read as an empty list");
        Verify.isTrue(repository.has("b"), "has is false for a stored null");
    }

    private static void storedNullIsNotText(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("b", null);
        Map<String, Object> snapshot = repository.toMap();

        Verify.isTrue(snapshot.containsKey("b") && snapshot.get("b") == null,
                "a stored null is not present in toMap with the value null");
        Verify.isTrue(!repository.get("b").isPresent(),
                "a stored null reads as a text");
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
                () -> repository.set("a", new Custom()));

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
                                && list.stream().anyMatch(element -> element instanceof Custom)),
                        what + " stored an element that was never validated");
                Verify.isTrue(!repository.getStringList(SERVERS).contains(INVALID_TEXT),
                        what + " stored an element that was never validated");
            }
        }
    }

    private static void noLockWhileCallerCodeRuns(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        ExecutorService pool = ConcurrentRun.daemonPool(1, "write probe");
        try {
            ProbingList callers = new ProbingList(pool, repository);

            repository.set(SERVERS, callers);

            Verify.isTrue(callers.probe() != null,
                    "set never read the caller's list, so the lock rule was not exercised");
            ConcurrentRun.joinAll(Collections.singletonList(callers.probe()), "write probe thread",
                    "write probes");
            Verify.isTrue(repository.get(PROBE).equals(Optional.of("1")),
                    "a write made while the caller's list was read was lost");
        } finally {
            pool.shutdownNow();
        }
    }

    private static void setAllStoresManyAndKeepsArgument(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        Map<String, Object> values = pairs("a", 1, "b.c", "text", "d", null);
        Map<String, Object> copy = new LinkedHashMap<>(values);

        repository.setAll(values);

        Verify.isTrue(repository.get("a").equals(Optional.of("1")), "setAll did not store a");
        Verify.isTrue(repository.get("b.c").equals(Optional.of("text")),
                "setAll did not store b.c");
        Verify.isTrue(repository.has("d") && !repository.get("d").isPresent(),
                "setAll did not store a null value as a stored null");
        Verify.isTrue(values.equals(copy) && values.keySet().equals(copy.keySet()),
                "setAll changed its argument map");
    }

    private static void setAllIsAllOrNothingOnUnsupportedValue(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("kept", 1);
        Map<String, Object> before = repository.toMap();

        ConfigVerify.expectConfig(
                DiwanContractsConfigUnsupportedValueException.class,
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                () -> repository.setAll(pairs("x", 1, "y", new Custom())));

        Verify.isTrue(repository.toMap().equals(before),
                "setAll applied part of a map that holds an unsupported value");
    }

    private static void setAllIsAllOrNothingOnConflict(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", 1);
        Map<String, Object> before = repository.toMap();

        ConfigVerify.expectConfig(
                DiwanContractsConfigSetConflictException.class,
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                () -> repository.setAll(pairs("x", 1, "a.b", 2)));

        Verify.isTrue(repository.toMap().equals(before),
                "setAll applied part of a map that conflicts with the stored state");
    }

    private static void setAllClashAppliesNothing(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("kept", 1);
        Map<String, Object> before = repository.toMap();

        ConfigVerify.expectConfig(
                DiwanContractsConfigKeysClashException.class,
                DiwanContractsErrorCode.CONFIG_KEYS_CLASH,
                () -> repository.setAll(pairs("x", 1, "a", 1, "a.b", 2)));

        Verify.isTrue(repository.toMap().equals(before),
                "setAll applied part of a map with a key and its own child");
    }
}

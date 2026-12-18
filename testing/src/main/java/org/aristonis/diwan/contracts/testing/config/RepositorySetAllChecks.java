// --- about start ---
// desc: The lock and setAll rules of a repository: no lock is held while the caller's list is
// read, setAll stores many entries and keeps its argument, and a bad value, a conflict or a key
// clash applies nothing.
// outline: RepositorySetAllChecks, of, noLockWhileCallerCodeRuns,
// setAllStoresManyAndKeepsArgument, setAllIsAllOrNothingOnUnsupportedValue,
// setAllIsAllOrNothingOnConflict,
// setAllClashAppliesNothing, ProbingList
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.AbstractList;
import java.util.ArrayList;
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
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.SERVERS;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.fresh;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.pairs;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the lock and {@code setAll} rules of a repository.
 *
 * <p>Check names have the shape {@code repository.write.<rule>} and never change once shipped.
 */
final class RepositorySetAllChecks {

    private static final String PROBE = "probe";

    private RepositorySetAllChecks() {}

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
                () -> repository.setAll(pairs("x", 1, "y", new RepositoryKit.Custom())));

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

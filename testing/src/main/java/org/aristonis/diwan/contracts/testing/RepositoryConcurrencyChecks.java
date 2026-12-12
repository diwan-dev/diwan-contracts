// --- about start ---
// desc: The concurrency rules of a repository: reads that run while another thread writes.
// outline: RepositoryConcurrencyChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;

/**
 * The checks of the concurrency rules of a repository: reads that run while another thread writes.
 *
 * <p>Check names have the shape {@code repository.concurrency.<rule>} and never change once shipped.
 * Every check builds its own repository, starts all its threads together through a latch, waits for
 * them within a fixed bound and fails with an {@link AssertionError} when a thread breaks a rule,
 * throws, or does not finish in time. The threads are daemon threads, so a repository that blocks
 * forever cannot keep the test process alive.
 *
 * <p>Sensitivity limit: a reading check guarantees at least the minimum number of reads per reader,
 * not reads that overlap every write. A fast writer can finish before a reader sees a mid-write
 * state, which weakens detection but never causes a false failure.
 */
final class RepositoryConcurrencyChecks {

    private static final String GROUP = "repository.concurrency.";
    private static final int READER_THREADS = 4;
    private static final int WRITER_THREADS = 4;
    private static final int PUSHES_PER_READ_CHECK = 1000;
    private static final int PUSHES_PER_WRITER = 1000;
    private static final int ALTERNATING_ROUNDS = 300;
    private static final int PAIR_WRITES = 500;
    private static final int MIN_READS_PER_READER = 50;

    /** The name prefix of every check thread; the kit's own tests find the threads by it. */
    static final String CHECK_THREAD_PREFIX = "config-repository-concurrency";
    private static final String THREAD = "thread";
    private static final String THREADS = "threads";
    private static final String LIST_KEY = "items";
    private static final String SCALAR_KEY = "scalar";
    private static final String PAIR_BRANCH = "pair";
    private static final String PAIR_X = "x";
    private static final String PAIR_Y = "y";
    private static final String VALUE_PREFIX = "v";

    private RepositoryConcurrencyChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's supplier of a fresh, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("readsDuringPush", () -> readsDuringPush(factory)));
        checks.add(check("readsDuringPrepend", () -> readsDuringPrepend(factory)));
        checks.add(check("parallelPushKeepsEveryElement", () -> parallelPush(factory)));
        checks.add(check("alternatingSetAndPushStayWhole", () -> alternating(factory)));
        checks.add(check("setAllNeverHalfVisible", () -> setAllNeverHalfVisible(factory)));
        return checks;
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

    private static String value(int number) {
        return VALUE_PREFIX + number;
    }

    private static void readsDuringPush(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Runnable> readers = new ArrayList<>();
        for (int index = 0; index < READER_THREADS; index++) {
            readers.add(() -> {
                List<String> read = readList(repository, LIST_KEY);
                for (int position = 0; position < read.size(); position++) {
                    Verify.isTrue(value(position).equals(read.get(position)),
                            "a list read during push is not a prefix of the final list");
                }
            });
        }
        Runnable writer = () -> {
            for (int number = 0; number < PUSHES_PER_READ_CHECK; number++) {
                repository.push(LIST_KEY, value(number));
            }
        };
        runTogether(readers, Collections.singletonList(writer));
        Verify.isTrue(repository.getStringList(LIST_KEY).size() == PUSHES_PER_READ_CHECK,
                "a push was lost while readers were reading");
    }

    private static void readsDuringPrepend(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Runnable> readers = new ArrayList<>();
        for (int index = 0; index < READER_THREADS; index++) {
            readers.add(() -> {
                List<String> read = readList(repository, LIST_KEY);
                int size = read.size();
                for (int position = 0; position < size; position++) {
                    Verify.isTrue(value(size - 1 - position).equals(read.get(position)),
                            "a list read during prepend is not a suffix of the final list");
                }
            });
        }
        Runnable writer = () -> {
            for (int number = 0; number < PUSHES_PER_READ_CHECK; number++) {
                repository.prepend(LIST_KEY, value(number));
            }
        };
        runTogether(readers, Collections.singletonList(writer));
        Verify.isTrue(repository.getStringList(LIST_KEY).size() == PUSHES_PER_READ_CHECK,
                "a prepend was lost while readers were reading");
    }

    private static void parallelPush(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Runnable> writers = new ArrayList<>();
        for (int thread = 0; thread < WRITER_THREADS; thread++) {
            int offset = thread * PUSHES_PER_WRITER;
            writers.add(() -> {
                for (int number = 0; number < PUSHES_PER_WRITER; number++) {
                    repository.push(LIST_KEY, value(offset + number));
                }
            });
        }
        runTogether(Collections.emptyList(), writers);
        List<String> result = repository.getStringList(LIST_KEY);
        int expected = WRITER_THREADS * PUSHES_PER_WRITER;
        Verify.isTrue(result.size() == expected,
                "parallel pushes lost elements: expected " + expected + " but found "
                        + result.size());
        Set<String> distinct = new HashSet<>(result);
        Verify.isTrue(distinct.size() == expected, "parallel pushes duplicated or lost elements");
    }

    private static void alternating(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Runnable> readers = new ArrayList<>();
        for (int index = 0; index < READER_THREADS; index++) {
            readers.add(() -> checkAlternatingSnapshot(repository.toMap()));
        }
        Runnable writer = () -> {
            for (int round = 0; round < ALTERNATING_ROUNDS; round++) {
                repository.set(SCALAR_KEY, round);
                repository.push(LIST_KEY, value(round));
            }
        };
        runTogether(readers, Collections.singletonList(writer));
        Verify.isTrue(repository.getStringList(LIST_KEY).size() == ALTERNATING_ROUNDS,
                "a push was lost between sets");
        Verify.isTrue(String.valueOf(ALTERNATING_ROUNDS - 1).equals(
                        repository.get(SCALAR_KEY).orElse(null)),
                "the last set was lost between pushes");
    }

    private static void checkAlternatingSnapshot(Map<String, Object> snapshot) {
        Verify.isTrue(snapshot != null, "toMap returned null during writes");
        Object scalar = snapshot.get(SCALAR_KEY);
        Object list = snapshot.get(LIST_KEY);
        int size = list instanceof List ? ((List<?>) list).size() : 0;
        if (scalar == null) {
            Verify.isTrue(size <= 0, "toMap shows a list without the set that came before it");
            return;
        }
        int round;
        try {
            round = Integer.parseInt(String.valueOf(scalar));
        } catch (NumberFormatException broken) {
            Verify.fail("toMap shows a scalar that no write stored", Verify.valueFree(broken));
            return;
        }
        // Round r writes the scalar and then the push, so a whole state holds r or r + 1 elements.
        Verify.isTrue(size == round || size == round + 1,
                "toMap mixes two states: scalar of round " + round + " with " + size + " elements");
    }

    private static void setAllNeverHalfVisible(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        List<Runnable> readers = new ArrayList<>();
        for (int index = 0; index < READER_THREADS; index++) {
            readers.add(() -> checkPair(repository.toMap()));
        }
        Runnable writer = () -> {
            for (int number = 0; number < PAIR_WRITES; number++) {
                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put(PAIR_BRANCH + "." + PAIR_X, String.valueOf(number));
                pair.put(PAIR_BRANCH + "." + PAIR_Y, String.valueOf(number));
                repository.setAll(pair);
            }
        };
        runTogether(readers, Collections.singletonList(writer));
        Verify.isTrue(String.valueOf(PAIR_WRITES - 1).equals(
                        repository.get(PAIR_BRANCH + "." + PAIR_X).orElse(null))
                        && String.valueOf(PAIR_WRITES - 1).equals(
                                repository.get(PAIR_BRANCH + "." + PAIR_Y).orElse(null)),
                "the last setAll is not fully applied");
    }

    private static void checkPair(Map<String, Object> snapshot) {
        Verify.isTrue(snapshot != null, "toMap returned null during setAll");
        Object branch = snapshot.get(PAIR_BRANCH);
        if (branch == null) {
            return;
        }
        Verify.isTrue(branch instanceof Map, "toMap shows the pair branch as a non-branch");
        Map<?, ?> pair = (Map<?, ?>) branch;
        Verify.isTrue(pair.containsKey(PAIR_X) && pair.containsKey(PAIR_Y),
                "toMap shows half of a setAll: only one of the two keys is present");
        Verify.isTrue(String.valueOf(pair.get(PAIR_X)).equals(String.valueOf(pair.get(PAIR_Y))),
                "toMap mixes two setAll calls: the two keys hold different writes");
    }

    private static List<String> readList(ConfigRepository repository, String key) {
        List<String> read = repository.getStringList(key);
        Verify.isTrue(read != null, "getStringList returned null during writes");
        return read;
    }

    /**
     * Runs the readers in a loop while any writer runs, all started together, and waits for every
     * thread within the join bound. Each reader completes one read before any writer writes, reads
     * at least a fixed number of times, and runs once more after the last writer ends.
     */
    private static void runTogether(List<Runnable> readers, List<Runnable> writers) {
        runTogether(readers, writers, TimeUnit.SECONDS.toMillis(ConcurrentRun.START_WAIT_SECONDS));
    }

    /**
     * Runs the readers and writers as above, with a given bound for the writers' wait until every
     * reader has completed its first read.
     *
     * @param readers the readers; each runs in its own thread
     * @param writers the writers; each runs in its own thread
     * @param startWaitMillis the longest wait, in milliseconds, of a writer for the readers' first
     *     reads
     */
    static void runTogether(List<Runnable> readers, List<Runnable> writers,
            long startWaitMillis) {
        int total = readers.size() + writers.size();
        AtomicBoolean isWriting = new AtomicBoolean(true);
        AtomicInteger writersLeft = new AtomicInteger(writers.size());
        if (writers.isEmpty()) {
            isWriting.set(false);
        }
        CountDownLatch looping = new CountDownLatch(readers.size());
        ExecutorService pool = ConcurrentRun.daemonPool(total, CHECK_THREAD_PREFIX);
        try {
            CountDownLatch ready = new CountDownLatch(total);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Runnable writer : writers) {
                futures.add(pool.submit(() -> {
                    try {
                        ConcurrentRun.awaitStart(ready, start, THREAD);
                        awaitReaders(looping, startWaitMillis);
                        writer.run();
                    } finally {
                        if (writersLeft.decrementAndGet() == 0) {
                            isWriting.set(false);
                        }
                    }
                    return Boolean.TRUE;
                }));
            }
            for (Runnable reader : readers) {
                futures.add(pool.submit(() -> {
                    try {
                        ConcurrentRun.awaitStart(ready, start, THREAD);
                        reader.run();
                    } finally {
                        looping.countDown();
                    }
                    int reads = 0;
                    while ((isWriting.get() || reads < MIN_READS_PER_READER)
                            && !Thread.currentThread().isInterrupted()) {
                        reader.run();
                        reads++;
                        ConcurrentRun.spinWait();
                    }
                    reader.run();
                    return Boolean.TRUE;
                }));
            }
            ConcurrentRun.awaitLatch(ready, "the threads did not start in time", THREADS);
            start.countDown();
            ConcurrentRun.joinAll(futures, THREAD, THREADS);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void awaitReaders(CountDownLatch looping, long millis)
            throws InterruptedException {
        if (!looping.await(millis, TimeUnit.MILLISECONDS)) {
            Verify.fail("the readers did not start reading in time");
        }
    }
}

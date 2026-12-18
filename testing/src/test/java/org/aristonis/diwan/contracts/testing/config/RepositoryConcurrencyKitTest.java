// --- about start ---
// desc: Tests the repository concurrency checks of the kit against a correct repository, the
// failure reports of the checks and how the checks run their threads. The broken repositories
// are rows in BrokenRepositoryConcurrency.
// outline: RepositoryConcurrencyKitTest, SlowWriterRepository, FirstPushWitnessRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.ALTERNATING;
import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.GROUP;
import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.PARALLEL_PUSH;
import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.READS_DURING_PUSH;
import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.SECRET;
import static org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.isCheckThread;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.DroppingRepository;
import org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.FailingFirstReadRepository;
import org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.ForeignScalarRepository;
import org.aristonis.diwan.contracts.testing.config.BrokenRepositoryConcurrency.ThrowingReaderRepository;
import org.junit.jupiter.api.Test;

class RepositoryConcurrencyKitTest {

    /** Mirrors RepositoryConcurrencyChecks.READER_THREADS, which is private. */
    private static final int READER_COUNT = 4;

    /** Mirrors RepositoryConcurrencyChecks.MIN_READS_PER_READER, which is private. */
    private static final int MIN_READS_PER_READER = 50;

    private static final long THREAD_EXIT_WAIT_MILLIS = 10_000;

    /** A repository whose pushes are slow at first and whose list reads are counted. */
    private static final class SlowWriterRepository extends InMemoryConfigRepository {

        private static final int SLOW_PUSHES = 20;
        private static final long SLOW_PUSH_NANOS = 1_000_000L;

        private final AtomicInteger pushes = new AtomicInteger();
        private final AtomicInteger reads = new AtomicInteger();

        @Override
        public void push(String key, Object value) {
            if (pushes.incrementAndGet() <= SLOW_PUSHES) {
                LockSupport.parkNanos(SLOW_PUSH_NANOS);
            }
            super.push(key, value);
        }

        @Override
        public List<String> getStringList(String key) {
            if (isCheckThread()) {
                reads.incrementAndGet();
            }
            return super.getStringList(key);
        }
    }

    /** A repository whose first push records how many reader threads have completed a read. */
    private static final class FirstPushWitnessRepository extends InMemoryConfigRepository {

        private final Set<Thread> readers = ConcurrentHashMap.newKeySet();
        private final AtomicBoolean isFirstPush = new AtomicBoolean(true);
        private volatile int readersAtFirstPush = -1;

        @Override
        public void push(String key, Object value) {
            if (isFirstPush.compareAndSet(true, false)) {
                readersAtFirstPush = readers.size();
            }
            super.push(key, value);
        }

        @Override
        public List<String> getStringList(String key) {
            List<String> read = super.getStringList(key);
            if (isCheckThread()) {
                readers.add(Thread.currentThread());
            }
            return read;
        }
    }

    private static List<ContractCheck> concurrencyChecks(Supplier<ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(GROUP))
                .toList();
    }

    private static ContractCheck named(Supplier<ConfigRepository> factory, String name) {
        return concurrencyChecks(factory).stream()
                .filter(check -> check.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void correctRepositoryPassesEveryConcurrencyCheck() {
        // Arrange
        List<ContractCheck> checks = concurrencyChecks(InMemoryConfigRepository::new);

        // Act and Assert
        assertFalse(checks.isEmpty());
        assertEquals(5, checks.size());
        for (ContractCheck check : checks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void failureMessageNamesTheCheckThatFailed() {
        // Arrange
        ContractCheck check = named(DroppingRepository::new, PARALLEL_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(PARALLEL_PUSH), error.getMessage());
    }

    @Test
    void snapshotParseTraceHasNoValue() {
        // Arrange
        ContractCheck check = named(ForeignScalarRepository::new, ALTERNATING);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(ALTERNATING), error.getMessage());
        KitFailureTrace.assertNoValue(error, SECRET);
    }

    @Test
    void threadJoinTraceHasNoImplementationMessage() {
        // Arrange
        ContractCheck check = named(ThrowingReaderRepository::new, READS_DURING_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(IllegalStateException.class.getName()),
                error.getMessage());
        KitFailureTrace.assertNoValue(error, SECRET);
    }

    @Test
    void slowWriterStillPassesAndEachReaderReadsTheMinimum() {
        // Arrange
        SlowWriterRepository repository = new SlowWriterRepository();
        ContractCheck check = named(() -> repository, READS_DURING_PUSH);

        // Act
        assertDoesNotThrow(check::run);

        // Assert
        assertTrue(repository.reads.get() >= READER_COUNT * MIN_READS_PER_READER,
                "reads: " + repository.reads.get());
    }

    @Test
    void readerThatFailsOnItsFirstReadReportsThatFailureNotATimeout() {
        // Arrange
        ContractCheck check = named(FailingFirstReadRepository::new, READS_DURING_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(IllegalStateException.class.getName()),
                error.getMessage());
        assertFalse(error.getMessage().contains("did not start reading"), error.getMessage());
    }

    @Test
    void firstPushHappensAfterEveryReaderCompletedARead() {
        // Arrange
        FirstPushWitnessRepository repository = new FirstPushWitnessRepository();
        ContractCheck check = named(() -> repository, READS_DURING_PUSH);

        // Act
        assertDoesNotThrow(check::run);

        // Assert
        assertEquals(READER_COUNT, repository.readersAtFirstPush);
    }

    @Test
    void readerThatNeverStartsFailsTheWriterWithTheStartMessage() {
        // Arrange
        Runnable blockedReader = RepositoryConcurrencyKitTest::blockForever;
        Runnable writer = () -> { };

        // Act
        AssertionError error = assertThrows(AssertionError.class,
                () -> RepositoryConcurrencyChecks.runTogether(
                        Collections.singletonList(blockedReader),
                        Collections.singletonList(writer), 50));

        // Assert
        assertTrue(error.getMessage().contains("the readers did not start reading in time"),
                error.getMessage());
    }

    @Test
    void noCheckThreadStaysAliveAfterAReaderThatNeverStarts() throws Exception {
        // Arrange
        Runnable blockedReader = RepositoryConcurrencyKitTest::blockForever;
        Runnable writer = () -> { };

        // Act
        assertThrows(AssertionError.class, () -> RepositoryConcurrencyChecks.runTogether(
                Collections.singletonList(blockedReader), Collections.singletonList(writer), 50));

        // Assert
        for (Thread thread : checkThreads()) {
            thread.join(THREAD_EXIT_WAIT_MILLIS);
            assertFalse(thread.isAlive(), thread.getName());
        }
    }

    private static void blockForever() {
        try {
            new CountDownLatch(1).await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<Thread> checkThreads() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName()
                        .startsWith(RepositoryConcurrencyChecks.CHECK_THREAD_PREFIX))
                .toList();
    }
}

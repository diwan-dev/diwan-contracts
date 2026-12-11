// --- about start ---
// desc: Tests the repository concurrency checks of the kit against a correct and several broken
// repositories.
// outline: RepositoryConcurrencyKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.junit.jupiter.api.Test;

class RepositoryConcurrencyKitTest {

    private static final String SECRET = "secret-value-42";
    private static final String GROUP = "repository.concurrency.";
    private static final String PARALLEL_PUSH = GROUP + "parallelPushKeepsEveryElement";
    private static final String READS_DURING_PUSH = GROUP + "readsDuringPush";
    private static final String ALTERNATING = GROUP + "alternatingSetAndPushStayWhole";
    private static final String HALF_VISIBLE = GROUP + "setAllNeverHalfVisible";

    /** Mirrors RepositoryConcurrencyChecks.CHECK_THREAD_PREFIX, which is package-private. */
    private static final String CHECK_THREAD_PREFIX = "config-repository-concurrency";

    /** Mirrors RepositoryConcurrencyChecks.READER_THREADS, which is private. */
    private static final int READER_COUNT = 4;

    /** Mirrors RepositoryConcurrencyChecks.MIN_READS_PER_READER, which is private. */
    private static final int MIN_READS_PER_READER = 50;

    private static final long THREAD_EXIT_WAIT_MILLIS = 10_000;

    /** A repository that silently drops every second push. */
    private static final class DroppingRepository extends InMemoryConfigRepository {

        private final AtomicInteger pushes = new AtomicInteger();

        @Override
        public void push(String key, Object value) {
            if (pushes.incrementAndGet() % 2 == 0) {
                return;
            }
            super.push(key, value);
        }
    }

    /** A repository whose list read always returns null. */
    private static final class NullListRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            return null;
        }
    }

    /** A repository whose setAll applies only the first entry, so a half write is visible. */
    private static final class HalfSetAllRepository extends InMemoryConfigRepository {

        @Override
        public void setAll(Map<String, ?> values) {
            Map.Entry<String, ?> first = values.entrySet().iterator().next();
            set(first.getKey(), first.getValue());
        }
    }

    /** A repository whose toMap shows a scalar that is a value, not a round number. */
    private static final class ForeignScalarRepository extends InMemoryConfigRepository {

        @Override
        public Map<String, Object> toMap() {
            return Collections.<String, Object>singletonMap("scalar", SECRET);
        }
    }

    /** A repository whose list read throws a message with a value on a check thread. */
    private static final class ThrowingReaderRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            if (Thread.currentThread().getName().startsWith(CHECK_THREAD_PREFIX)) {
                throw new IllegalStateException(SECRET);
            }
            return super.getStringList(key);
        }
    }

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

    /** A repository whose list read fails on every check thread. */
    private static final class FailingFirstReadRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            if (isCheckThread()) {
                throw new IllegalStateException(SECRET);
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

    private static boolean isCheckThread() {
        return Thread.currentThread().getName().startsWith(CHECK_THREAD_PREFIX);
    }

    private static void runTogetherWithBound(List<Runnable> readers, List<Runnable> writers,
            long startWaitMillis) throws Exception {
        Class<?> checks = Class.forName(
                "org.aristonis.diwan.contracts.testing.RepositoryConcurrencyChecks");
        // Reaches the package-private overload with a short bound; it needs the classpath, as the
        // kit has a module-info. The other end is RepositoryConcurrencyChecks.runTogether.
        Method method = checks.getDeclaredMethod("runTogether", List.class, List.class, long.class);
        method.setAccessible(true);
        try {
            method.invoke(null, readers, writers, startWaitMillis);
        } catch (InvocationTargetException wrapped) {
            if (wrapped.getCause() instanceof AssertionError) {
                throw (AssertionError) wrapped.getCause();
            }
            throw wrapped;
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
    void repositoryThatDropsPushesFailsTheParallelWritersCheck() {
        // Arrange
        ContractCheck check = named(DroppingRepository::new, PARALLEL_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(PARALLEL_PUSH), error.getMessage());
    }

    @Test
    void repositoryThatReturnsNullListsFailsTheReadDuringWriteCheck() {
        // Arrange
        ContractCheck check = named(NullListRepository::new, READS_DURING_PUSH);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(READS_DURING_PUSH), error.getMessage());
    }

    @Test
    void repositoryWhoseSetAllIsHalfAppliedFailsTheHalfVisibleCheck() {
        // Arrange
        ContractCheck check = named(HalfSetAllRepository::new, HALF_VISIBLE);

        // Act
        AssertionError error = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(error.getMessage().contains(HALF_VISIBLE), error.getMessage());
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
        Runnable blockedReader = () -> {
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        };
        Runnable writer = () -> { };

        // Act
        AssertionError error = assertThrows(AssertionError.class, () -> runTogetherWithBound(
                Collections.singletonList(blockedReader), Collections.singletonList(writer), 50));

        // Assert
        assertTrue(error.getMessage().contains("the readers did not start reading in time"),
                error.getMessage());
    }

    @Test
    void noCheckThreadStaysAliveAfterAReaderThatNeverStarts() throws Exception {
        // Arrange
        Runnable blockedReader = () -> {
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        };
        Runnable writer = () -> { };

        // Act
        assertThrows(AssertionError.class, () -> runTogetherWithBound(
                Collections.singletonList(blockedReader), Collections.singletonList(writer), 50));

        // Assert
        for (Thread thread : checkThreads()) {
            thread.join(THREAD_EXIT_WAIT_MILLIS);
            assertFalse(thread.isAlive(), thread.getName());
        }
    }

    private static List<Thread> checkThreads() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().startsWith(CHECK_THREAD_PREFIX))
                .toList();
    }
}

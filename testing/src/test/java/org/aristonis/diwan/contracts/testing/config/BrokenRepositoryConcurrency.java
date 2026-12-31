// --- about start ---
// desc: Broken repositories that the concurrency checks of the repository kit must catch, as rows.
// outline: BrokenRepositoryConcurrency, cases, isCheckThread, DroppingRepository,
// NullListRepository, HalfSetAllRepository, ForeignScalarRepository, ThrowingReaderRepository,
// FailingFirstReadRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * The broken repositories of the concurrency checks, each with the checks it must fail.
 *
 * <p>The holder lists 6 rows; the runner pins that count. Two repositories that are not broken
 * (a slow writer and a witness of the first push) probe how the checks run and live in
 * {@code RepositoryConcurrencyKitTest}. The row names and the check names never change once
 * shipped.
 */
final class BrokenRepositoryConcurrency {

    static final String SECRET = "secret-value-42";

    static final String GROUP = "repository.concurrency.";

    static final String PARALLEL_PUSH = GROUP + "parallelPushKeepsEveryElement";

    static final String READS_DURING_PUSH = GROUP + "readsDuringPush";

    static final String READS_DURING_PREPEND = GROUP + "readsDuringPrepend";

    static final String ALTERNATING = GROUP + "alternatingSetAndPushStayWhole";

    static final String HALF_VISIBLE = GROUP + "setAllNeverHalfVisible";

    private BrokenRepositoryConcurrency() {}

    /**
     * Lists the broken repositories of this family.
     *
     * @return the rows, scoped to the concurrency checks, never {@code null}
     */
    static List<BrokenCase<Supplier<? extends ConfigRepository>>> cases() {
        return List.of(
                row("dropsEverySecondPush", DroppingRepository::new, PARALLEL_PUSH,
                        READS_DURING_PUSH, ALTERNATING),
                row("nullListRead", NullListRepository::new, READS_DURING_PUSH,
                        READS_DURING_PREPEND, PARALLEL_PUSH, ALTERNATING),
                row("halfAppliedSetAll", HalfSetAllRepository::new, HALF_VISIBLE),
                row("foreignScalarInToMap", ForeignScalarRepository::new, ALTERNATING),
                row("throwingReader", ThrowingReaderRepository::new, READS_DURING_PUSH,
                        READS_DURING_PREPEND),
                row("failingFirstRead", FailingFirstReadRepository::new, READS_DURING_PUSH,
                        READS_DURING_PREPEND));
    }

    private static BrokenCase<Supplier<? extends ConfigRepository>> row(String name,
            Supplier<? extends ConfigRepository> factory, String... expectedFailed) {
        return new BrokenCase<>(name, GROUP, factory, expectedFailed);
    }

    /**
     * Tells whether the calling thread is one of the threads the concurrency checks start.
     *
     * @return {@code true} when the thread name starts with the check thread prefix
     */
    static boolean isCheckThread() {
        return Thread.currentThread().getName()
                .startsWith(RepositoryConcurrencyChecks.CHECK_THREAD_PREFIX);
    }

    /** A repository that silently drops every second push. */
    static final class DroppingRepository extends InMemoryConfigRepository {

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
    static final class NullListRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            return null;
        }
    }

    /** A repository whose setAll applies only the first entry, so a half write is visible. */
    static final class HalfSetAllRepository extends InMemoryConfigRepository {

        @Override
        public void setAll(Map<String, ?> values) {
            Map.Entry<String, ?> first = values.entrySet().iterator().next();
            set(first.getKey(), first.getValue());
        }
    }

    /** A repository whose toMap shows a scalar that is a value, not a round number. */
    static final class ForeignScalarRepository extends InMemoryConfigRepository {

        @Override
        public Map<String, Object> toMap() {
            return Collections.<String, Object>singletonMap("scalar", SECRET);
        }
    }

    /** A repository whose list read throws a message with a value on a check thread. */
    static final class ThrowingReaderRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            if (isCheckThread()) {
                throw new IllegalStateException(SECRET);
            }
            return super.getStringList(key);
        }
    }

    /** A repository whose list read fails on every check thread. */
    static final class FailingFirstReadRepository extends InMemoryConfigRepository {

        @Override
        public List<String> getStringList(String key) {
            if (isCheckThread()) {
                throw new IllegalStateException(SECRET);
            }
            return super.getStringList(key);
        }
    }
}

// --- about start ---
// desc: Broken repositories that the depth checks of the repository kit must catch, as rows.
// outline: BrokenRepositoryDepth, cases, NoDepthCheckRepository, PartialSetAllRepository,
// ListAtLimitRepository, WrongLimitRepository, OddSplitRepository, RefusesListWritesRepository,
// OutOfRangeRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * The broken repositories of the depth checks, each with the checks it must fail.
 *
 * <p>The holder lists 7 rows; the runner pins that count. Every
 * broken repository reports the limit 5 unless its description says otherwise. The rows are
 * compared against the {@code repository.depth.} checks only.
 */
final class BrokenRepositoryDepth {

    static final String GROUP = "repository.depth.";

    static final int SMALL_LIMIT = 5;

    static final int LOW_OUT_OF_RANGE_LIMIT = 2;

    private static final String AT_LIMIT_WRITABLE = GROUP + "atLimitWritable";
    private static final String LIMIT_IN_RANGE = GROUP + "limitInRange";
    private static final String SET_OVER = GROUP + "setOverLimitRefused";
    private static final String SET_ALL_OVER = GROUP + "setAllOverLimitRefused";
    private static final String PREPEND_OVER = GROUP + "prependOverLimitRefused";
    private static final String PUSH_OVER = GROUP + "pushOverLimitRefused";
    private static final String HAS_OVER = GROUP + "hasOverLimitRefused";
    private static final String LIST_AT_LIMIT = GROUP + "listAtLimitRefused";
    private static final String LIST_BELOW_LIMIT = GROUP + "listBelowLimitReadable";
    private static final String MALFORMED_BEFORE_DEPTH = GROUP + "malformedBeforeDepth";

    private BrokenRepositoryDepth() {}

    /**
     * Lists the broken repositories of this family.
     *
     * @return the rows, scoped to the repository depth checks, never {@code null}
     */
    static List<BrokenCase<Supplier<? extends ConfigRepository>>> cases() {
        return List.of(
                row("noDepthCheck", NoDepthCheckRepository::new,
                        SET_OVER, SET_ALL_OVER, PREPEND_OVER, PUSH_OVER, HAS_OVER, LIST_AT_LIMIT),
                row("partialSetAll", PartialSetAllRepository::new, SET_ALL_OVER),
                row("listAcceptedAtLimit", ListAtLimitRepository::new, LIST_AT_LIMIT),
                row("defaultLimitInRefusal", WrongLimitRepository::new, SET_OVER, HAS_OVER,
                        LIST_AT_LIMIT),
                row("segmentsOnOddCharacters", OddSplitRepository::new,
                        AT_LIMIT_WRITABLE, SET_OVER, HAS_OVER, SET_ALL_OVER, PREPEND_OVER,
                        PUSH_OVER, LIST_AT_LIMIT, LIST_BELOW_LIMIT, MALFORMED_BEFORE_DEPTH),
                row("refusesEveryListWrite", RefusesListWritesRepository::new,
                        PREPEND_OVER, PUSH_OVER, MALFORMED_BEFORE_DEPTH),
                row("limitBelowRange", () -> new OutOfRangeRepository(LOW_OUT_OF_RANGE_LIMIT),
                        allRepositoryDepthChecks()));
    }

    /**
     * Lists every repository depth check of the kit, in kit order.
     *
     * @return the ten check names, never {@code null}
     */
    static String[] allRepositoryDepthChecks() {
        return new String[] {AT_LIMIT_WRITABLE, LIMIT_IN_RANGE, SET_OVER, SET_ALL_OVER,
            PREPEND_OVER, PUSH_OVER, HAS_OVER, LIST_AT_LIMIT, LIST_BELOW_LIMIT,
            MALFORMED_BEFORE_DEPTH};
    }

    private static BrokenCase<Supplier<? extends ConfigRepository>> row(String name,
            Supplier<? extends ConfigRepository> factory, String... expectedFailed) {
        return new BrokenCase<>(name, GROUP, factory, expectedFailed);
    }

    /** A repository that reports the limit 5 and refuses nothing. */
    static final class NoDepthCheckRepository extends InMemoryConfigRepository {
        private final InMemoryConfigRepository wide = new InMemoryConfigRepository(1024);

        NoDepthCheckRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void set(String key, Object value) {
            wide.set(key, value);
        }

        @Override
        public void setAll(Map<String, ?> values) {
            wide.setAll(values);
        }

        @Override
        public void prepend(String key, Object value) {
            wide.prepend(key, value);
        }

        @Override
        public void push(String key, Object value) {
            wide.push(key, value);
        }

        @Override
        public boolean has(String key) {
            return wide.has(key);
        }

        @Override
        public Optional<String> get(String key) {
            return wide.get(key);
        }

        @Override
        public Map<String, Object> toMap() {
            return wide.toMap();
        }
    }

    /** A repository whose setAll applies each entry in turn and so can leave a partial write. */
    static final class PartialSetAllRepository extends InMemoryConfigRepository {
        PartialSetAllRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void setAll(Map<String, ?> values) {
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                set(entry.getKey(), entry.getValue());
            }
        }
    }

    /** A repository that stores a list at a key of the limit, as text, instead of refusing it. */
    static final class ListAtLimitRepository extends InMemoryConfigRepository {
        ListAtLimitRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void set(String key, Object value) {
            boolean isAtLimit = key.split("\\.", -1).length >= SMALL_LIMIT;
            super.set(key, value instanceof List && isAtLimit ? String.valueOf(value) : value);
        }
    }

    /** A repository whose refusal reports the default limit 32 while its own limit is 5. */
    static final class WrongLimitRepository extends InMemoryConfigRepository {
        WrongLimitRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void set(String key, Object value) {
            try {
                super.set(key, value);
            } catch (DiwanContractsConfigKeyTooDeepException error) {
                throw wrong(error);
            }
        }

        @Override
        public boolean has(String key) {
            try {
                return super.has(key);
            } catch (DiwanContractsConfigKeyTooDeepException error) {
                throw wrong(error);
            }
        }

        private static DiwanContractsConfigKeyTooDeepException wrong(
                DiwanContractsConfigKeyTooDeepException error) {
            return new DiwanContractsConfigKeyTooDeepException(
                    DEFAULT_MAX_KEY_DEPTH, (Integer) error.context().get("depth"));
        }
    }

    /** A repository that counts segments by splitting on the odd characters as well as the dot. */
    static final class OddSplitRepository extends InMemoryConfigRepository {
        OddSplitRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void set(String key, Object value) {
            refuseOver(key);
            super.set(key, value);
        }

        @Override
        public boolean has(String key) {
            refuseOver(key);
            return super.has(key);
        }

        @Override
        public Optional<String> get(String key) {
            refuseOver(key);
            return super.get(key);
        }

        private void refuseOver(String key) {
            int depth = key.isEmpty() ? 0 : key.split("[.+()$]", -1).length;
            if (depth > SMALL_LIMIT) {
                throw new DiwanContractsConfigKeyTooDeepException(SMALL_LIMIT, depth);
            }
        }
    }

    /** A repository that refuses every prepend and push with a too-deep error. */
    static final class RefusesListWritesRepository extends InMemoryConfigRepository {
        RefusesListWritesRepository() {
            super(SMALL_LIMIT);
        }

        @Override
        public void prepend(String key, Object value) {
            throw new DiwanContractsConfigKeyTooDeepException(SMALL_LIMIT, SMALL_LIMIT + 1);
        }

        @Override
        public void push(String key, Object value) {
            throw new DiwanContractsConfigKeyTooDeepException(SMALL_LIMIT, SMALL_LIMIT + 1);
        }
    }

    /** A repository that reports a limit outside the range 3 to 1024. */
    static final class OutOfRangeRepository extends InMemoryConfigRepository {
        private final int limit;

        OutOfRangeRepository(int limit) {
            super(SMALL_LIMIT);
            this.limit = limit;
        }

        @Override
        public int maxKeyDepth() {
            return limit;
        }
    }
}

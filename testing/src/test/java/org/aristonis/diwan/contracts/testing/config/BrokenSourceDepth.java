// --- about start ---
// desc: Test-only broken sources that break the depth rule of a source, with the depth checks each
// one must fail.
// outline: BrokenSourceDepth, cases, outOfRange, NoCheckSource, TwoSegmentSource,
// WrongLimitSource, OddSplitSource, TypedReadLimitSource, OutOfRangeSource
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigKeys;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory source that break the depth rule: no depth check at all, a
 * refusal of every key past two segments, an error that reports the wrong limit, a segment count
 * that splits on odd characters, a typed read that checks the default limit, and a reported limit
 * outside the range 3 to 1024.
 *
 * <p>The holder lists 6 rows; the runner pins that count. Every row is judged against the checks
 * whose name starts with {@code source.depth.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenSourceDepth {

    private static final String SCOPE = "source.depth.";
    private static final int SMALL_LIMIT = 5;
    private static final int LOW_LIMIT = 2;
    private static final int TYPED_LIMIT = 64;

    private BrokenSourceDepth() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases =
                new ArrayList<>();
        cases.add(new BrokenCase<>("NoCheckSource", SCOPE, NoCheckSource::new,
                SCOPE + "getOverLimitRefused", SCOPE + "keysOverLimitRefused",
                SCOPE + "requireOverLimitRefused", SCOPE + "malformedBeforeDepth"));
        cases.add(new BrokenCase<>("TwoSegmentSource", SCOPE, TwoSegmentSource::new,
                SCOPE + "atLimitReadable", SCOPE + "getOverLimitRefused",
                SCOPE + "keysOverLimitRefused", SCOPE + "requireOverLimitRefused",
                SCOPE + "typedReadOverLimitRefused", SCOPE + "stringListOverLimitRefused",
                SCOPE + "prefixAtLimitValid", SCOPE + "malformedBeforeDepth"));
        cases.add(new BrokenCase<>("WrongLimitSource", SCOPE, WrongLimitSource::new,
                SCOPE + "getOverLimitRefused", SCOPE + "keysOverLimitRefused",
                SCOPE + "requireOverLimitRefused"));
        cases.add(new BrokenCase<>("OddSplitSource", SCOPE, OddSplitSource::new,
                SCOPE + "atLimitReadable", SCOPE + "getOverLimitRefused",
                SCOPE + "keysOverLimitRefused", SCOPE + "requireOverLimitRefused",
                SCOPE + "typedReadOverLimitRefused", SCOPE + "stringListOverLimitRefused",
                SCOPE + "prefixAtLimitValid", SCOPE + "malformedBeforeDepth"));
        cases.add(new BrokenCase<>("TypedReadLimitSource", SCOPE, TypedReadLimitSource::new,
                SCOPE + "atLimitReadable", SCOPE + "getOverLimitRefused",
                SCOPE + "keysOverLimitRefused", SCOPE + "requireOverLimitRefused",
                SCOPE + "typedReadOverLimitRefused", SCOPE + "stringListOverLimitRefused",
                SCOPE + "prefixAtLimitValid", SCOPE + "malformedBeforeDepth"));
        cases.add(new BrokenCase<>("OutOfRangeSource", SCOPE, outOfRange(LOW_LIMIT),
                SCOPE + "atLimitReadable", SCOPE + "limitInRange",
                SCOPE + "getOverLimitRefused", SCOPE + "keysOverLimitRefused",
                SCOPE + "requireOverLimitRefused", SCOPE + "typedReadOverLimitRefused",
                SCOPE + "stringListOverLimitRefused", SCOPE + "prefixAtLimitValid",
                SCOPE + "malformedBeforeDepth"));
        return cases;
    }

    /**
     * Builds the factory of a source that reports a limit of its own choice, so a test can try a
     * limit above the range as well as the one below it that the row uses.
     *
     * @param limit the {@code maxKeyDepth()} the source reports
     * @return a factory from flat dot keys to a source, never {@code null}
     */
    static Function<Map<String, String>, ConfigSource> outOfRange(int limit) {
        return entries -> new OutOfRangeSource(entries, limit);
    }

    /** A source with no depth check at all: a plain map lookup. */
    private static final class NoCheckSource extends InMemoryConfigSource {
        private final Map<String, String> copy;

        NoCheckSource(Map<String, String> entries) {
            super(entries, SMALL_LIMIT);
            this.copy = Collections.unmodifiableMap(new HashMap<>(entries));
        }

        @Override
        public Optional<String> get(String key) {
            return Optional.ofNullable(copy.get(key));
        }

        @Override
        public Set<String> keys(String prefix) {
            try {
                return super.keys(prefix);
            } catch (DiwanContractsConfigKeyTooDeepException ignored) {
                return Collections.emptySet();
            }
        }
    }

    /** A source that refuses every key over 2 segments while it reports the limit 32. */
    private static final class TwoSegmentSource extends InMemoryConfigSource {
        TwoSegmentSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            refuseOver(key);
            return super.get(key);
        }

        @Override
        public Set<String> keys(String prefix) {
            refuseOver(prefix);
            return super.keys(prefix);
        }

        private void refuseOver(String key) {
            int depth = key.isEmpty() ? 0 : key.split("\\.", -1).length;
            if (depth > 2) {
                throw new DiwanContractsConfigKeyTooDeepException(DEFAULT_MAX_KEY_DEPTH, depth);
            }
        }
    }

    /** A source whose error reports the default limit 32 while its own limit is 5. */
    private static final class WrongLimitSource extends InMemoryConfigSource {
        WrongLimitSource(Map<String, String> entries) {
            super(entries, SMALL_LIMIT);
        }

        @Override
        public Optional<String> get(String key) {
            ConfigKeys.requireKey(key, 1024);
            refuseOver(key);
            return super.get(key);
        }

        @Override
        public Set<String> keys(String prefix) {
            ConfigKeys.requirePrefix(prefix, 1024);
            refuseOver(prefix);
            return super.keys(prefix);
        }

        private void refuseOver(String key) {
            int depth = key.isEmpty() ? 0 : key.split("\\.", -1).length;
            if (depth > SMALL_LIMIT) {
                throw new DiwanContractsConfigKeyTooDeepException(DEFAULT_MAX_KEY_DEPTH, depth);
            }
        }
    }

    /** A source that counts segments by splitting on the odd characters as well as the dot. */
    private static final class OddSplitSource extends InMemoryConfigSource {
        OddSplitSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            refuseOver(key);
            return super.get(key);
        }

        @Override
        public Set<String> keys(String prefix) {
            refuseOver(prefix);
            return super.keys(prefix);
        }

        private void refuseOver(String key) {
            int depth = key.isEmpty() ? 0 : key.split("[.+()$]", -1).length;
            if (depth > maxKeyDepth()) {
                throw new DiwanContractsConfigKeyTooDeepException(maxKeyDepth(), depth);
            }
        }
    }

    /** A source whose typed reads check against 32 while its own limit is 64. */
    private static final class TypedReadLimitSource extends InMemoryConfigSource {
        TypedReadLimitSource(Map<String, String> entries) {
            super(entries, TYPED_LIMIT);
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            ConfigKeys.requireKey(key, DEFAULT_MAX_KEY_DEPTH);
            return super.get(key, type);
        }
    }

    /** A source that reports a limit outside the range 3 to 1024. */
    private static final class OutOfRangeSource extends InMemoryConfigSource {
        private final int limit;

        OutOfRangeSource(Map<String, String> entries, int limit) {
            super(entries);
            this.limit = limit;
        }

        @Override
        public int maxKeyDepth() {
            return limit;
        }
    }
}

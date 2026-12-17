// --- about start ---
// desc: Tests the depth checks of the source kit against a correct source and broken sources.
// outline: SourceDepthKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SourceDepthKitTest {

    private static final String GROUP = "source.depth.";
    private static final int SMALL_LIMIT = 5;
    private static final int OTHER_LIMIT = 2000;
    private static final int TYPED_LIMIT = 64;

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

    private static List<ContractCheck> depthChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> group = new ArrayList<>();
        for (ContractCheck check : new ConfigSourceContract(factory).checks()) {
            if (check.name().startsWith(GROUP)) {
                group.add(check);
            }
        }
        return group;
    }

    private static Set<String> allNames() {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : depthChecks(InMemoryConfigSource::new)) {
            names.add(check.name());
        }
        return names;
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 1024})
    void correctSourcePassesEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks =
                depthChecks(entries -> new InMemoryConfigSource(entries, limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(Collections.emptySet(), failed);
        assertEquals(9, checks.size());
    }

    @Test
    void depthChecksRunInOrderAfterSafetyAndBeforeShape() {
        // Arrange & Act
        List<ContractCheck> all = new ConfigSourceContract(InMemoryConfigSource::new).checks();
        int first = -1;
        int last = -1;
        for (int index = 0; index < all.size(); index++) {
            if (all.get(index).name().startsWith(GROUP)) {
                first = first < 0 ? index : first;
                last = index;
            }
        }

        // Assert
        assertTrue(all.get(first - 1).name().startsWith("source.safety."));
        assertTrue(all.get(last + 1).name().startsWith("source.shape."));
        assertEquals(GROUP + "atLimitReadable", all.get(first).name());
    }

    @Test
    void sourceWithoutDepthCheckFailsTheRulesOfItsOwnReads() {
        // Arrange
        List<ContractCheck> checks = depthChecks(NoCheckSource::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert: the default typed and list reads check the depth themselves, so only the rules
        // that reach the source's own get and keys fail.
        assertTrue(failed.contains(GROUP + "getOverLimitRefused"));
        assertTrue(failed.contains(GROUP + "keysOverLimitRefused"));
        assertTrue(failed.contains(GROUP + "requireOverLimitRefused"));
        assertFalse(failed.contains(GROUP + "typedReadOverLimitRefused"));
        assertFalse(failed.contains(GROUP + "stringListOverLimitRefused"));
        assertFalse(failed.contains(GROUP + "atLimitReadable"));
        assertFalse(failed.contains(GROUP + "limitInRange"));
    }

    @Test
    void sourceThatRefusesEverythingFailsAtLimitReadable() {
        // Arrange
        List<ContractCheck> checks = depthChecks(TwoSegmentSource::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(GROUP + "atLimitReadable"));
        assertTrue(failed.contains(GROUP + "getOverLimitRefused"));
        assertFalse(failed.contains(GROUP + "limitInRange"));
    }

    @Test
    void errorWithTheDefaultLimitInsteadOfTheOwnFailsTheRefusalRules() {
        // Arrange
        List<ContractCheck> checks = depthChecks(WrongLimitSource::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(GROUP + "getOverLimitRefused"));
        assertTrue(failed.contains(GROUP + "keysOverLimitRefused"));
        assertFalse(failed.contains(GROUP + "atLimitReadable"));
        assertFalse(failed.contains(GROUP + "limitInRange"));
    }

    @Test
    void sourceThatCountsSegmentsOnOddCharactersFailsTheDepthChecks() {
        // Arrange
        List<ContractCheck> checks = depthChecks(OddSplitSource::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(GROUP + "atLimitReadable"));
        assertTrue(failed.contains(GROUP + "getOverLimitRefused"));
        assertTrue(failed.contains(GROUP + "prefixAtLimitValid"));
        assertFalse(failed.contains(GROUP + "limitInRange"));
    }

    @Test
    void typedReadThatChecksAgainstTheDefaultLimitFailsAtLimitReadable() {
        // Arrange
        List<ContractCheck> checks = depthChecks(TypedReadLimitSource::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(GROUP + "atLimitReadable"));
        assertFalse(failed.contains(GROUP + "limitInRange"));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, OTHER_LIMIT})
    void limitOutsideTheRangeFailsEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks = depthChecks(entries -> new OutOfRangeSource(entries, limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(allNames(), failed);
    }
}

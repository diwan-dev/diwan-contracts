// --- about start ---
// desc: Tests the depth checks of the repository kit against a correct repository and broken ones.
// outline: RepositoryDepthKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RepositoryDepthKitTest {

    private static final String REPOSITORY_GROUP = "repository.depth.";
    private static final String SOURCE_GROUP = "source.depth.";
    private static final int SMALL_LIMIT = 5;
    private static final int CHECK_COUNT = 19;
    private static final int OTHER_LIMIT = 2000;

    /** A repository that reports the limit 5 and refuses nothing. */
    private static final class NoDepthCheckRepository extends InMemoryConfigRepository {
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
    private static final class PartialSetAllRepository extends InMemoryConfigRepository {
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
    private static final class ListAtLimitRepository extends InMemoryConfigRepository {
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
    private static final class WrongLimitRepository extends InMemoryConfigRepository {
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
    private static final class OddSplitRepository extends InMemoryConfigRepository {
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
    private static final class RefusesListWritesRepository extends InMemoryConfigRepository {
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
    private static final class OutOfRangeRepository extends InMemoryConfigRepository {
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

    private static List<ContractCheck> depthChecks(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> group = new ArrayList<>();
        for (ContractCheck check : new ConfigRepositoryContract(factory).checks()) {
            String name = check.name();
            if (name.startsWith(REPOSITORY_GROUP) || name.startsWith(SOURCE_GROUP)) {
                group.add(check);
            }
        }
        return group;
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 1024})
    void correctRepositoryPassesEveryDepthCheck(int limit) {
        // Arrange
        List<ContractCheck> checks = depthChecks(() -> new InMemoryConfigRepository(limit));

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(Collections.emptySet(), failed);
        assertEquals(CHECK_COUNT, checks.size());
    }

    @Test
    void depthChecksRunAfterConcurrencyWithAtLimitFirst() {
        // Arrange & Act
        List<ContractCheck> all =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();
        int first = -1;
        for (int index = 0; index < all.size() && first < 0; index++) {
            first = all.get(index).name().startsWith(REPOSITORY_GROUP) ? index : first;
        }

        // Assert
        assertTrue(all.get(first - 1).name().startsWith("repository.concurrency."));
        assertEquals(REPOSITORY_GROUP + "atLimitWritable", all.get(first).name());
        assertEquals(REPOSITORY_GROUP + "malformedBeforeDepth",
                all.get(all.size() - 1).name());
    }

    @Test
    void repositoryWithoutDepthCheckFailsEveryRefusalRule() {
        // Arrange
        List<ContractCheck> checks = depthChecks(NoDepthCheckRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "setAllOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "prependOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "pushOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "hasOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "listAtLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "atLimitWritable"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "limitInRange"));
    }

    @Test
    void partialSetAllFailsOnlyTheNothingWrittenRule() {
        // Arrange
        List<ContractCheck> checks = depthChecks(PartialSetAllRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "setAllOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "atLimitWritable"));
    }

    @Test
    void listAcceptedAtTheLimitFailsTheListRule() {
        // Arrange
        List<ContractCheck> checks = depthChecks(ListAtLimitRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "listAtLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "listBelowLimitReadable"));
    }

    @Test
    void errorWithTheDefaultLimitInsteadOfTheOwnFailsTheRefusalRules() {
        // Arrange
        List<ContractCheck> checks = depthChecks(WrongLimitRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "hasOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "atLimitWritable"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "limitInRange"));
    }

    @Test
    void repositoryThatCountsSegmentsOnOddCharactersFailsTheDepthChecks() {
        // Arrange
        List<ContractCheck> checks = depthChecks(OddSplitRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "atLimitWritable"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "hasOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "limitInRange"));
    }

    @Test
    void repositoryThatRefusesEveryPrependAndPushFailsThoseRules() {
        // Arrange
        List<ContractCheck> checks = depthChecks(RefusesListWritesRepository::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(REPOSITORY_GROUP + "prependOverLimitRefused"));
        assertTrue(failed.contains(REPOSITORY_GROUP + "pushOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "setOverLimitRefused"));
        assertFalse(failed.contains(REPOSITORY_GROUP + "atLimitWritable"));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, OTHER_LIMIT})
    void limitOutsideTheRangeFailsEveryRepositoryDepthCheck(int limit) {
        // Arrange
        Set<String> expected = new LinkedHashSet<>();
        for (ContractCheck check : depthChecks(InMemoryConfigRepository::new)) {
            if (check.name().startsWith(REPOSITORY_GROUP)) {
                expected.add(check.name());
            }
        }
        List<ContractCheck> checks = depthChecks(() -> new OutOfRangeRepository(limit));

        // Act
        Set<String> failed = new LinkedHashSet<>(KitCheckNames.failedNames(checks));
        failed.removeIf(name -> !name.startsWith(REPOSITORY_GROUP));

        // Assert
        assertEquals(10, expected.size());
        assertEquals(expected, failed);
    }
}

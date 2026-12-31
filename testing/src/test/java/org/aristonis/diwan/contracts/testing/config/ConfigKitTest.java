// --- about start ---
// desc: Tests both kits against correct implementations, broken mutants and check names.
// outline: ConfigKitTest, BrokenSource, DurationAcceptingSource, NullTextRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

/** Tests the two kits as a client uses them: correct implementations pass, broken ones are named. */
@ResourceLock(Resources.LOCALE)
class ConfigKitTest {

    private static final String SOURCE_PREFIX = "source.";
    private static final String REPOSITORY_PREFIX = "repository.";
    private static final String MISSING_RULE = "source.read.missingIsEmpty";
    private static final String DURATION_RULE = "source.grammar.durationForms";
    private static final String STORED_NULL_RULE = "repository.write.storedNullIsNotText";
    private static final String LOCALE_RULE = "source.typed.enumTurkishLocale";
    private static final Duration FIVE_SECONDS = Duration.ofSeconds(5);

    /** A source that returns {@code null} for a missing key and accepts any duration as 5s. */
    private static final class BrokenSource extends InMemoryConfigSource {

        BrokenSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            Optional<String> text = super.get(key);
            return text.isPresent() ? text : null;
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            if (type == Duration.class) {
                return Optional.of(type.cast(FIVE_SECONDS));
            }
            return super.get(key, type);
        }
    }

    /** A source that breaks only the duration rule. */
    private static final class DurationAcceptingSource extends InMemoryConfigSource {

        DurationAcceptingSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            if (type == Duration.class) {
                return Optional.of(type.cast(FIVE_SECONDS));
            }
            return super.get(key, type);
        }
    }

    /** A repository that stores a null as the text {@code null}. */
    private static final class NullTextRepository extends InMemoryConfigRepository {

        @Override
        public void set(String key, Object value) {
            super.set(key, value == null ? "null" : value);
        }

        @Override
        public void setAll(Map<String, ?> values) {
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                set(entry.getKey(), entry.getValue());
            }
        }
    }

    @Test
    void correctSourcePassesTheSourceKit() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(InMemoryConfigSource::new);

        // Act and Assert
        assertDoesNotThrow(contract::verifyAll);
    }

    @Test
    void correctRepositoryPassesTheRepositoryKit() {
        // Arrange
        ConfigRepositoryContract contract = new ConfigRepositoryContract(InMemoryConfigRepository::new);

        // Act and Assert
        assertDoesNotThrow(contract::verifyAll);
    }

    @Test
    void sourceCheckNamesAreUniqueAndPrefixed() {
        // Act
        List<ContractCheck> checks = new ConfigSourceContract(InMemoryConfigSource::new).checks();

        // Assert
        assertNamesUniqueWithPrefix(checks, SOURCE_PREFIX);
    }

    @Test
    void repositoryCheckNamesAreUniqueAndPrefixed() {
        // Act
        List<ContractCheck> checks =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();

        // Assert
        assertNamesUniqueWithPrefix(checks, SOURCE_PREFIX, REPOSITORY_PREFIX);
    }

    @Test
    void brokenSourceFailsOnceNamingEveryBrokenRule() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(BrokenSource::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains(MISSING_RULE));
        assertTrue(failure.getMessage().contains(DURATION_RULE));
        assertTrue(failure.getSuppressed().length >= 2);
    }

    @Test
    void oneBrokenRuleFailsOnlyThatCheckAndTheOthersStillRun() {
        // Arrange
        ConfigSourceContract contract = new ConfigSourceContract(DurationAcceptingSource::new);
        int runCount = contract.checks().size() - 1;

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains(DURATION_RULE));
        assertFalse(failure.getMessage().contains(MISSING_RULE));
        assertTrue(failure.getSuppressed().length < runCount);
        assertTrue(failure.getMessage().startsWith(
                failure.getSuppressed().length + " of " + runCount + " source rules failed:"));
    }

    @Test
    void bothKitsListTheLocaleCheckInChecksButNotInVerifyAll() {
        // Arrange
        ConfigSourceContract source = new ConfigSourceContract(InMemoryConfigSource::new);
        ConfigRepositoryContract repository =
                new ConfigRepositoryContract(InMemoryConfigRepository::new);
        Locale saved = Locale.getDefault();

        try {
            Locale.setDefault(Locale.GERMANY);

            // Act
            assertDoesNotThrow(source::verifyAll);
            assertDoesNotThrow(repository::verifyAll);

            // Assert
            assertEquals(1, source.checks().stream()
                    .filter(check -> LOCALE_RULE.equals(check.name())).count());
            assertEquals(1, repository.checks().stream()
                    .filter(check -> LOCALE_RULE.equals(check.name())).count());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void repositoryStoringNullAsTextFailsTheRepositoryKitWithTheRuleName() {
        // Arrange
        ConfigRepositoryContract contract = new ConfigRepositoryContract(NullTextRepository::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains(STORED_NULL_RULE));
        assertTrue(failure.getSuppressed().length > 0);
    }

    private static void assertNamesUniqueWithPrefix(List<ContractCheck> checks, String... prefixes) {
        assertFalse(checks.isEmpty());
        Set<String> seen = new HashSet<>();
        for (ContractCheck check : checks) {
            String name = check.name();
            assertTrue(seen.add(name), "duplicate name " + name);
            boolean isPrefixed = false;
            for (String prefix : prefixes) {
                isPrefixed = isPrefixed || name.startsWith(prefix);
            }
            assertTrue(isPrefixed, "unexpected prefix on " + name);
        }
    }
}

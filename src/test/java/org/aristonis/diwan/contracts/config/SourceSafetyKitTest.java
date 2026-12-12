// --- about start ---
// desc: Tests the safety checks of the source kit against a correct source and broken sources.
// outline: SourceSafetyKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.junit.jupiter.api.Test;

class SourceSafetyKitTest {

    private static final String GROUP = "source.safety.";
    private static final String SECRET = "secret-value-42";

    /** A source that prints its whole map, so a configuration value leaks through toString. */
    private static final class PrintingSource extends InMemoryConfigSource {
        private final Map<String, String> copy;

        PrintingSource(Map<String, String> entries) {
            super(entries);
            this.copy = new HashMap<>(entries);
        }

        @Override
        public String toString() {
            return "PrintingSource" + copy;
        }
    }

    /** A source whose keys of an unknown prefix is null. */
    private static final class NullKeysSource extends InMemoryConfigSource {
        NullKeysSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> names = super.keys(prefix);
            return names.isEmpty() ? null : names;
        }
    }

    /** A source whose list read of a missing key is null. */
    private static final class NullListSource extends InMemoryConfigSource {
        NullListSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            return get(key).isPresent() || !keys(key).isEmpty() ? super.getStringList(key) : null;
        }
    }

    /** A source that fails when a thread other than its creator reads it. */
    private static final class CreatorOnlySource extends InMemoryConfigSource {
        private final Thread creator = Thread.currentThread();

        CreatorOnlySource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            if (Thread.currentThread() != creator) {
                throw new IllegalStateException("read from another thread");
            }
            return super.get(key);
        }
    }

    /** A source that returns a modifiable key set. */
    private static final class MutableKeysSource extends InMemoryConfigSource {
        MutableKeysSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            return new TreeSet<>(super.keys(prefix));
        }
    }

    /** A source that reads a null key as a missing value and never checks a key. */
    private static final class LenientSource extends InMemoryConfigSource {
        private final Map<String, String> copy;

        LenientSource(Map<String, String> entries) {
            super(entries);
            this.copy = new HashMap<>(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return key == null ? Optional.empty() : Optional.ofNullable(copy.get(key));
        }

        @Override
        public Set<String> keys(String prefix) {
            return prefix == null || prefix.startsWith(".") || prefix.endsWith(".")
                    || prefix.contains("..") ? new TreeSet<>() : super.keys(prefix);
        }
    }

    /** A source whose key set refuses nothing and whose mutators throw a message with a value. */
    private static final class LeakyKeysSource extends InMemoryConfigSource {
        LeakyKeysSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> names = super.keys(prefix);
            return new AbstractSet<String>() {
                @Override
                public Iterator<String> iterator() {
                    return names.iterator();
                }

                @Override
                public int size() {
                    return names.size();
                }

                @Override
                public boolean add(String name) {
                    throw new IllegalStateException(SECRET);
                }

                @Override
                public void clear() {
                    throw new IllegalStateException(SECRET);
                }

                @Override
                public boolean remove(Object name) {
                    throw new IllegalStateException(SECRET);
                }
            };
        }
    }

    /** A source whose read of a key throws a message with a value. */
    private static final class ThrowingGetSource extends InMemoryConfigSource {
        ThrowingGetSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            throw new IllegalStateException(SECRET);
        }
    }

    private static ContractCheck named(
            Function<Map<String, String>, ? extends ConfigSource> factory, String name) {
        return safetyChecks(factory).stream()
                .filter(check -> check.name().equals(name))
                .findFirst()
                .orElseThrow(AssertionError::new);
    }

    private static List<ContractCheck> safetyChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> found = new ArrayList<>();
        for (ContractCheck check : new ConfigSourceContract(factory).checks()) {
            if (check.name().startsWith(GROUP)) {
                found.add(check);
            }
        }
        return found;
    }

    private static List<String> failedRules(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<String> failed = new ArrayList<>();
        for (ContractCheck check : safetyChecks(factory)) {
            try {
                check.run();
            } catch (AssertionError failure) {
                assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
                failed.add(check.name());
            }
        }
        return failed;
    }

    @Test
    void correctSourcePassesEverySafetyCheck() {
        // Arrange
        List<ContractCheck> checks = safetyChecks(InMemoryConfigSource::new);

        // Act
        List<String> failed = failedRules(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
        assertTrue(failed.isEmpty());
    }

    @Test
    void safetyCheckNamesAreStable() {
        // Act
        List<String> names = new ArrayList<>();
        safetyChecks(InMemoryConfigSource::new).forEach(check -> names.add(check.name()));

        // Assert
        assertEquals(List.of(
                GROUP + "neverNull",
                GROUP + "nullArgumentsRefused",
                GROUP + "malformedKeyRefused",
                GROUP + "malformedPrefixRefused",
                GROUP + "keysUnmodifiable",
                GROUP + "toStringHidesValues",
                GROUP + "concurrentReads"), names);
    }

    @Test
    void toStringThatPrintsTheMapFails() {
        // Act
        List<String> failed = failedRules(PrintingSource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "toStringHidesValues"));
    }

    @Test
    void keysReturningNullFails() {
        // Act
        List<String> failed = failedRules(NullKeysSource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "neverNull"));
    }

    @Test
    void listReadReturningNullFails() {
        // Act
        List<String> failed = failedRules(NullListSource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "neverNull"));
    }

    @Test
    void sourceThatFailsOnAnotherThreadFailsTheConcurrentCheck() {
        // Act
        List<String> failed = failedRules(CreatorOnlySource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "concurrentReads"));
        assertFalse(failed.contains(GROUP + "neverNull"));
    }

    @Test
    void modifiableKeysFail() {
        // Act
        List<String> failed = failedRules(MutableKeysSource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "keysUnmodifiable"));
    }

    @Test
    void sourceThatSkipsKeyChecksFails() {
        // Act
        List<String> failed = failedRules(LenientSource::new);

        // Assert
        assertTrue(failed.contains(GROUP + "nullArgumentsRefused"));
        assertTrue(failed.contains(GROUP + "malformedKeyRefused"));
        assertTrue(failed.contains(GROUP + "malformedPrefixRefused"));
    }

    @Test
    void failureOfAThrowingFactoryNamesTheRuleAndNotTheMessage() {
        // Arrange
        Function<Map<String, String>, ConfigSource> factory = entries -> {
            throw new IllegalStateException("secret-value-42");
        };

        // Act
        for (ContractCheck check : safetyChecks(factory)) {
            AssertionError failure = null;
            try {
                check.run();
            } catch (AssertionError caught) {
                failure = caught;
            }

            // Assert
            assertTrue(failure != null);
            assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
            assertFalse(failure.getMessage().contains("secret-value-42"));
        }
    }

    @Test
    void configErrorCheckTraceHasNoImplementationMessage() {
        // Arrange
        ContractCheck check = named(ThrowingGetSource::new, GROUP + "malformedKeyRefused");

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    @Test
    void unmodifiableKeysCheckTraceHasNoImplementationMessage() {
        // Arrange
        ContractCheck check = named(LeakyKeysSource::new, GROUP + "keysUnmodifiable");

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().contains(IllegalStateException.class.getName()));
        KitFailureTrace.assertNoValue(failure, SECRET);
    }
}

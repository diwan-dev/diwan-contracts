// --- about start ---
// desc: Test-only broken sources for the safety checks of the source kit, each with the safety
// checks it must fail.
// outline: BrokenSourceSafety, cases, PrintingSource, NullKeysSource, NullListSource,
// CreatorOnlySource, MutableKeysSource, LenientSource, LeakyKeysSource, ThrowingGetSource
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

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
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory source that break one safety rule each: a null result, a
 * leaking {@code toString}, a modifiable key set, skipped key checks and reads that only work on
 * the creating thread.
 *
 * <p>The holder lists 8 rows; the runner pins that count. Every row is judged against the checks
 * whose name starts with {@code source.safety.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenSourceSafety {

    static final String SECRET = "secret-value-42";

    private static final String SCOPE = "source.safety.";
    private static final String NEVER_NULL = SCOPE + "neverNull";
    private static final String NULL_ARGUMENTS = SCOPE + "nullArgumentsRefused";
    private static final String MALFORMED_KEY = SCOPE + "malformedKeyRefused";
    private static final String MALFORMED_PREFIX = SCOPE + "malformedPrefixRefused";
    private static final String KEYS_UNMODIFIABLE = SCOPE + "keysUnmodifiable";
    private static final String TO_STRING = SCOPE + "toStringHidesValues";
    private static final String CONCURRENT = SCOPE + "concurrentReads";

    private BrokenSourceSafety() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases =
                new ArrayList<>();
        cases.add(row("PrintingSource", PrintingSource::new, TO_STRING));
        cases.add(row("NullKeysSource", NullKeysSource::new, NEVER_NULL, KEYS_UNMODIFIABLE));
        cases.add(row("NullListSource", NullListSource::new, NEVER_NULL));
        cases.add(row("CreatorOnlySource", CreatorOnlySource::new, CONCURRENT));
        cases.add(row("MutableKeysSource", MutableKeysSource::new, KEYS_UNMODIFIABLE));
        cases.add(row("LenientSource", LenientSource::new,
                NULL_ARGUMENTS, MALFORMED_KEY, MALFORMED_PREFIX));
        cases.add(row("LeakyKeysSource", LeakyKeysSource::new, KEYS_UNMODIFIABLE));
        cases.add(row("ThrowingGetSource", ThrowingGetSource::new,
                NEVER_NULL, NULL_ARGUMENTS, MALFORMED_KEY, CONCURRENT));
        return cases;
    }

    private static BrokenCase<Function<Map<String, String>, ? extends ConfigSource>> row(
            String name, Function<Map<String, String>, ? extends ConfigSource> factory,
            String... expectedFailed) {
        return new BrokenCase<>(name, SCOPE, factory, expectedFailed);
    }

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
    static final class LeakyKeysSource extends InMemoryConfigSource {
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
    static final class ThrowingGetSource extends InMemoryConfigSource {
        ThrowingGetSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            throw new IllegalStateException(SECRET);
        }
    }
}

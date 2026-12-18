// --- about start ---
// desc: The safety checks of the source contract: never null, toString and concurrent reads.
// outline: SourceSafetyChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the safety rules of a source: no null result, a value-free toString and
 * concurrent reads.
 *
 * <p>Check names have the shape {@code source.safety.<rule>} and never change once shipped.
 */
final class SourceSafetyChecks {

    private static final String GROUP = "source.safety.";
    private static final String SECRET = "secret99";
    private static final String HOST_KEY = "db.host";
    private static final String MISSING_KEY = "db.missing";
    private static final String LIST_KEY = "list";
    private static final String READER = "reader thread";
    private static final String READERS = "readers";
    private static final int READER_THREADS = 8;
    private static final int READS_PER_THREAD = 10_000;
    private static final String[] MALFORMED = {"", ".", ".a", "a.", "a..b", "a.b."};
    private static final String[] MALFORMED_PREFIXES = {".", ".a", "a.", "a..b", "a.b."};

    private SourceSafetyChecks() {}

    private enum Mode { FAST, SLOW }

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("neverNull", () -> neverNull(factory)));
        checks.add(check("nullArgumentsRefused", () -> nullArgumentsRefused(factory)));
        checks.add(check("malformedKeyRefused", () -> malformedKeyRefused(factory)));
        checks.add(check("malformedPrefixRefused", () -> malformedPrefixRefused(factory)));
        checks.add(check("keysUnmodifiable", () -> keysUnmodifiable(factory)));
        checks.add(check("toStringHidesValues", () -> toStringHidesValues(factory)));
        checks.add(check("concurrentReads", () -> concurrentReads(factory)));
        return checks;
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static Map<String, String> sample() {
        return Verify.entries(
                HOST_KEY, "localhost",
                "db.port", "5432",
                "db.big", "9000000000",
                "db.ratio", "1.5",
                "db.debug", "true",
                "db.timeout", "PT30S",
                "db.mode", "FAST",
                LIST_KEY + ".0", "a",
                LIST_KEY + ".1", "b");
    }

    private static void neverNull(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        Verify.isTrue(source.get(HOST_KEY) != null, "get of a present key returned null");
        Verify.isTrue(source.get(MISSING_KEY) != null, "get of a missing key returned null");
        Verify.isTrue(source.keys("db") != null, "keys of a branch returned null");
        Verify.isTrue(source.keys("unknown") != null, "keys of an unknown prefix returned null");
        Verify.isTrue(source.keys("") != null, "keys of the empty prefix returned null");
        Verify.isTrue(source.require(HOST_KEY) != null, "require of a present key returned null");
        Verify.isTrue(source.getStringList(LIST_KEY) != null, "getStringList returned null");
        Verify.isTrue(source.getStringList(MISSING_KEY) != null,
                "getStringList of a missing key returned null");
        notNullBoth("get(Class)", source.get("db.port", Integer.class),
                source.get(MISSING_KEY, Integer.class));
        notNullBoth("getString", source.getString(HOST_KEY), source.getString(MISSING_KEY));
        notNullBoth("getInt", source.getInt("db.port"), source.getInt(MISSING_KEY));
        notNullBoth("getLong", source.getLong("db.big"), source.getLong(MISSING_KEY));
        notNullBoth("getDouble", source.getDouble("db.ratio"), source.getDouble(MISSING_KEY));
        notNullBoth("getBoolean", source.getBoolean("db.debug"), source.getBoolean(MISSING_KEY));
        notNullBoth("getDuration", source.getDuration("db.timeout"),
                source.getDuration(MISSING_KEY));
        notNullBoth("getEnum", source.getEnum("db.mode", Mode.class),
                source.getEnum(MISSING_KEY, Mode.class));
    }

    private static void notNullBoth(String read, Optional<?> present, Optional<?> missing) {
        Verify.isTrue(present != null, read + " of a present key returned null");
        Verify.isTrue(missing != null, read + " of a missing key returned null");
    }

    private static void nullArgumentsRefused(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        Verify.expectNpe(() -> source.get(null));
        Verify.expectNpe(() -> source.keys(null));
        Verify.expectNpe(() -> source.require(null));
        Verify.expectNpe(() -> source.getString(null));
        Verify.expectNpe(() -> source.getInt(null));
        Verify.expectNpe(() -> source.getLong(null));
        Verify.expectNpe(() -> source.getDouble(null));
        Verify.expectNpe(() -> source.getBoolean(null));
        Verify.expectNpe(() -> source.getDuration(null));
        Verify.expectNpe(() -> source.getStringList(null));
        Verify.expectNpe(() -> source.get(null, String.class));
        Verify.expectNpe(() -> source.get(HOST_KEY, null));
        Verify.expectNpe(() -> source.getEnum(null, Mode.class));
        Verify.expectNpe(() -> source.getEnum("db.mode", null));
    }

    private static void malformedKeyRefused(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        for (String key : MALFORMED) {
            expectMalformed(() -> source.get(key));
            expectMalformed(() -> source.require(key));
            expectMalformed(() -> source.getString(key));
            expectMalformed(() -> source.getStringList(key));
        }
    }

    private static void malformedPrefixRefused(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        for (String prefix : MALFORMED_PREFIXES) {
            expectMalformed(() -> source.keys(prefix));
        }
    }

    private static void expectMalformed(Runnable action) {
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, action);
    }

    private static void keysUnmodifiable(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        for (String prefix : new String[] {"db", "unknown", ""}) {
            Set<String> names = source.keys(prefix);
            Verify.isTrue(names != null, "keys returned null");
            expectUnsupported(() -> names.add("extra"), "add");
            if (!names.isEmpty()) {
                // An empty set may ignore clear and remove, so only a non-empty one is tried.
                String first = names.iterator().next();
                expectUnsupported(names::clear, "clear");
                expectUnsupported(() -> names.remove(first), "remove");
            }
        }
    }

    private static void expectUnsupported(Runnable action, String operation) {
        try {
            action.run();
        } catch (UnsupportedOperationException expected) {
            return;
        } catch (RuntimeException error) {
            Verify.fail("keys result " + operation + " threw " + error.getClass().getName(),
                    Verify.valueFree(error));
        }
        Verify.fail("the keys result accepts " + operation + " but must be unmodifiable");
    }

    private static void toStringHidesValues(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.put("db.password", SECRET);
        ConfigSource source = ConfigVerify.source(factory, entries);
        String text = source.toString();
        Verify.isTrue(text != null, "toString returned null");
        Verify.isTrue(!text.contains(SECRET), "toString prints a configuration value");
        Verify.isTrue(!text.contains("localhost"), "toString prints a configuration value");
    }

    private static void concurrentReads(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, sample());
        Snapshot expected = Snapshot.read(source);
        ExecutorService pool = ConcurrentRun.daemonPool(READER_THREADS, "config-source-reader");
        try {
            CountDownLatch ready = new CountDownLatch(READER_THREADS);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> readers = new ArrayList<>();
            for (int index = 0; index < READER_THREADS; index++) {
                readers.add(pool.submit(reader(source, expected, ready, start)));
            }
            ConcurrentRun.awaitLatch(ready, "the reader threads did not start in time", READERS);
            start.countDown();
            ConcurrentRun.joinAll(readers, READER, READERS);
        } finally {
            pool.shutdownNow();
        }
    }

    private static Callable<Boolean> reader(
            ConfigSource source, Snapshot expected, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ConcurrentRun.awaitStart(ready, start, READER);
            for (int read = 0; read < READS_PER_THREAD; read++) {
                Verify.isTrue(expected.equals(Snapshot.read(source)),
                        "a concurrent read differs from the single-threaded read");
            }
            return Boolean.TRUE;
        };
    }

    /** One pass of reads over the sample keys, compared by value between threads. */
    private static final class Snapshot {

        private final List<Object> results;

        private Snapshot(List<Object> results) {
            this.results = results;
        }

        static Snapshot read(ConfigSource source) {
            List<Object> results = new ArrayList<>();
            results.add(source.get(HOST_KEY));
            results.add(source.get(MISSING_KEY));
            results.add(source.keys("db"));
            results.add(source.keys(""));
            results.add(source.getStringList(LIST_KEY));
            results.add(source.getInt("db.port"));
            results.add(source.getDuration("db.timeout"));
            results.add(source.getEnum("db.mode", Mode.class));
            return new Snapshot(results);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Snapshot && results.equals(((Snapshot) other).results);
        }

        @Override
        public int hashCode() {
            return results.hashCode();
        }
    }
}

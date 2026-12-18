// --- about start ---
// desc: Test helper with one good ConfigFile and one broken ConfigFile per branch of the kit.
// outline: ConfigFileFixtures, good, withKey, nullKey, keyChangesBetweenCalls, nullValues,
// floatValue, requiresEnv, throwsRuntime, sameObjectTwice, topOrderFlips, nestedOrderFlips,
// integerThenLong, valueChanges, Fixture
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigFile;
import org.aristonis.diwan.contracts.config.ConfigSource;

/**
 * Builds the config files the kit tests run against: one that obeys every rule and one that breaks
 * a single rule each.
 *
 * <p>Thread safety: stateless; every method may be called from any thread. A returned file keeps
 * its own call counter and is not meant to be shared between threads.
 */
final class ConfigFileFixtures {

    private ConfigFileFixtures() {}

    /** A config file made of a key supplier and a tree supplier that may use the env. */
    private static final class Fixture implements ConfigFile {

        private final Supplier<String> key;
        private final Function<ConfigSource, Map<String, Object>> tree;

        Fixture(Supplier<String> key, Function<ConfigSource, Map<String, Object>> tree) {
            this.key = key;
            this.tree = tree;
        }

        @Override
        public String key() {
            return key.get();
        }

        @Override
        public Map<String, Object> values(ConfigSource env) {
            return tree.apply(env);
        }
    }

    private static Map<String, Object> goodTree(ConfigSource env) {
        Map<String, Object> pool = new LinkedHashMap<>();
        pool.put("max", env.getInt("DB_POOL_MAX").orElse(10));
        pool.put("timeout", Duration.ofSeconds(30));
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("host", env.getString("DB_HOST").orElse("localhost"));
        tree.put("port", env.getInt("DB_PORT").orElse(5432));
        tree.put("timeoutMs", env.getLong("DB_TIMEOUT_MS").orElse(30_000L));
        tree.put("ratio", 0.75d);
        tree.put("debug", env.getBoolean("DB_DEBUG").orElse(false));
        tree.put("unit", TimeUnit.SECONDS);
        tree.put("retryAfter", Duration.ofMillis(250));
        tree.put("hosts", List.of("a.example", "b.example"));
        tree.put("pool", pool);
        tree.put("password", null);
        return tree;
    }

    private static Map<String, Object> plainTree() {
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("host", "localhost");
        return tree;
    }

    private static Map<String, Object> orderedTree(boolean isFlipped, boolean isNested) {
        Map<String, Object> inner = new LinkedHashMap<>();
        if (isNested && isFlipped) {
            inner.put("b", 2);
            inner.put("a", 1);
        } else {
            inner.put("a", 1);
            inner.put("b", 2);
        }
        Map<String, Object> tree = new LinkedHashMap<>();
        if (!isNested && isFlipped) {
            tree.put("second", 2);
            tree.put("first", 1);
        } else {
            tree.put("first", 1);
            tree.put("second", 2);
        }
        tree.put("inner", inner);
        return tree;
    }

    /** A file that obeys every rule. */
    static ConfigFile good() {
        return new Fixture(() -> "database", ConfigFileFixtures::goodTree);
    }

    /** A file with the given key and a valid tree. */
    static ConfigFile withKey(String key) {
        return new Fixture(() -> key, env -> plainTree());
    }

    /** A file whose key() returns null. */
    static ConfigFile nullKey() {
        return withKey(null);
    }

    /** A file whose key() gives a valid but different name on each call. */
    static ConfigFile keyChangesBetweenCalls() {
        AtomicInteger calls = new AtomicInteger();
        return new Fixture(() -> "name" + calls.incrementAndGet(), env -> plainTree());
    }

    /** A file whose values() returns null. */
    static ConfigFile nullValues() {
        return new Fixture(() -> "database", env -> null);
    }

    /** A file whose tree holds a Float, which copyTree refuses. */
    static ConfigFile floatValue() {
        return new Fixture(
                () -> "database",
                env -> {
                    Map<String, Object> tree = plainTree();
                    tree.put("ratio", 1.5f);
                    return tree;
                });
    }

    /** A file whose values() calls env.require, which fails on an empty env. */
    static ConfigFile requiresEnv() {
        return new Fixture(
                () -> "database",
                env -> {
                    Map<String, Object> tree = plainTree();
                    tree.put("password", env.require("DB_PASSWORD"));
                    return tree;
                });
    }

    /** A file whose values() throws a plain RuntimeException. */
    static ConfigFile throwsRuntime() {
        return new Fixture(
                () -> "database",
                env -> {
                    throw new IllegalStateException("broken file");
                });
    }

    /** A file whose values() returns the same map object on every call. */
    static ConfigFile sameObjectTwice() {
        Map<String, Object> kept = plainTree();
        return new Fixture(() -> "database", env -> kept);
    }

    /** A file whose top level entry order flips on every second call. */
    static ConfigFile topOrderFlips() {
        AtomicInteger calls = new AtomicInteger();
        return new Fixture(
                () -> "database", env -> orderedTree(calls.incrementAndGet() % 2 == 0, false));
    }

    /** A file whose nested entry order flips on every second call. */
    static ConfigFile nestedOrderFlips() {
        AtomicInteger calls = new AtomicInteger();
        return new Fixture(
                () -> "database", env -> orderedTree(calls.incrementAndGet() % 2 == 0, true));
    }

    /** A file that gives the Integer 5 on the first call and the Long 5 on the second. */
    static ConfigFile integerThenLong() {
        AtomicInteger calls = new AtomicInteger();
        return new Fixture(
                () -> "database",
                env -> {
                    Map<String, Object> tree = plainTree();
                    tree.put("size", calls.incrementAndGet() == 1 ? (Object) 5 : (Object) 5L);
                    return tree;
                });
    }

    /** A file whose text at server.token differs between calls, with marker values. */
    static ConfigFile valueChanges() {
        AtomicInteger calls = new AtomicInteger();
        return new Fixture(
                () -> "database",
                env -> {
                    Map<String, Object> server = new LinkedHashMap<>();
                    server.put(
                            "token",
                            calls.incrementAndGet() == 1 ? "SECRET-MARKER-7f3a" : "SECRET-MARKER-91bc");
                    Map<String, Object> tree = plainTree();
                    tree.put("server", server);
                    return tree;
                });
    }
}

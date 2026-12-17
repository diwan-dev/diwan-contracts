// --- about start ---
// desc: Tests that one consumer class reads the same settings and errors from any config source.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.junit.jupiter.api.Test;

class PackageUsageTest {

    private enum Mode {
        LIVE,
        TEST
    }

    /** The settings the consumer reads, as one comparable value. */
    private record Settings(
            String host, int port, Duration timeout, List<String> replicas, Mode mode) {}

    /** A consumer that knows only the read contract, never a concrete source. */
    private static final class Consumer {
        private final ConfigSource source;

        Consumer(ConfigSource source) {
            this.source = Objects.requireNonNull(source);
        }

        Settings read() {
            return new Settings(
                    source.require("db.host"),
                    source.getInt("db.port").orElseThrow(),
                    source.getDuration("db.timeout").orElseThrow(),
                    source.getStringList("db.replicas"),
                    source.getEnum("db.mode", Mode.class).orElseThrow());
        }

        String missing() {
            return source.require("db.absent");
        }

        int badPort() {
            return source.getInt("db.bad").orElseThrow();
        }

        Set<String> names(String prefix) {
            return source.keys(prefix);
        }
    }

    /** A source that writes only the two abstract methods. */
    private static final class TwoMethodSource implements ConfigSource {
        private final Map<String, String> entries;

        TwoMethodSource(Map<String, String> entries) {
            this.entries = new HashMap<>(entries);
        }

        @Override
        public Optional<String> get(String key) {
            ConfigKeys.requireKey(key);
            return Optional.ofNullable(entries.get(key));
        }

        @Override
        public Set<String> keys(String prefix) {
            ConfigKeys.requirePrefix(prefix);
            List<String> head = prefix.isEmpty() ? List.of() : ConfigKeys.segments(prefix);
            Set<String> names = new TreeSet<>();
            for (String key : entries.keySet()) {
                List<String> parts = ConfigKeys.segments(key);
                if (parts.size() > head.size() && parts.subList(0, head.size()).equals(head)) {
                    names.add(parts.get(head.size()));
                }
            }
            return names;
        }
    }

    private static Map<String, String> flat() {
        Map<String, String> entries = new HashMap<>();
        entries.put("db.host", "localhost");
        entries.put("db.port", "5432");
        entries.put("db.timeout", "PT30S");
        entries.put("db.replicas.0", "a");
        entries.put("db.replicas.1", "b");
        entries.put("db.mode", "LIVE");
        entries.put("db.bad", "abc");
        return entries;
    }

    private static InMemoryConfigRepository repository() {
        InMemoryConfigRepository repository = new InMemoryConfigRepository();
        repository.set("db.host", ConfigValues.copyForSet("db.host", "localhost"));
        repository.set("db.port", 5432);
        repository.set("db.timeout", Duration.ofSeconds(30));
        repository.set("db.replicas", List.of("a", "b"));
        repository.set("db.mode", Mode.LIVE);
        repository.set("db.bad", "abc");
        return repository;
    }

    private static List<ConfigSource> sources() {
        return List.of(new InMemoryConfigSource(flat()), repository(), new TwoMethodSource(flat()));
    }

    private static <E extends DiwanContractsConfigException> E failure(
            Class<E> type, Supplier<?> read) {
        return assertThrows(type, read::get);
    }

    @Test
    void everySourceGivesTheConsumerTheSameSettings() {
        Settings expected =
                new Settings(
                        "localhost",
                        5432,
                        Duration.ofSeconds(30),
                        List.of("a", "b"),
                        Mode.LIVE);

        for (ConfigSource source : sources()) {
            assertEquals(expected, new Consumer(source).read(), source.getClass().getName());
        }
    }

    @Test
    void everySourceRaisesTheSameCodeAndKindForAMissingKey() {
        DiwanContractsConfigKeyMissingException reference =
                failure(
                        DiwanContractsConfigKeyMissingException.class,
                        () -> new Consumer(sources().get(0)).missing());

        for (ConfigSource source : sources()) {
            DiwanContractsConfigKeyMissingException error =
                failure(
                        DiwanContractsConfigKeyMissingException.class,
                        () -> new Consumer(source).missing());
            assertEquals(reference.errorCode().code(), error.errorCode().code());
            assertEquals(reference.errorCode().kind(), error.errorCode().kind());
        }
    }

    @Test
    void everySourceRaisesTheSameCodeAndKindForABadValue() {
        DiwanContractsConfigValueInvalidException reference =
                failure(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> new Consumer(sources().get(0)).badPort());

        for (ConfigSource source : sources()) {
            DiwanContractsConfigValueInvalidException error =
                failure(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> new Consumer(source).badPort());
            assertEquals(reference.errorCode().code(), error.errorCode().code());
            assertEquals(reference.errorCode().kind(), error.errorCode().kind());
        }
    }

    @Test
    void everySourceListsTheSameNamesUnderAPrefix() {
        Set<String> expected = Set.of("host", "port", "timeout", "replicas", "mode", "bad");

        for (ConfigSource source : sources()) {
            assertEquals(expected, new Consumer(source).names("db"), source.getClass().getName());
            assertEquals(Set.of("db"), new Consumer(source).names(""));
        }
    }
}

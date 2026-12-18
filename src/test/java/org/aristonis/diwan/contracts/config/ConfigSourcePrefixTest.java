// --- about start ---
// desc: Tests that the ConfigSource defaults name the full key of a prefixed source and that the
//   snapshot method is abstract while prefix is a default.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class ConfigSourcePrefixTest {

    private static final String PREFIX = "app.db";

    /** A source over a flat map of full keys, read relative to its prefix. */
    private static final class PrefixedSource implements ConfigSource {
        private final Map<String, String> entries;
        private final String prefix;

        PrefixedSource(Map<String, String> entries, String prefix) {
            this.entries = entries;
            this.prefix = prefix;
        }

        @Override
        public String prefix() {
            return prefix;
        }

        @Override
        public Optional<String> get(String key) {
            ConfigKeys.requireKey(ConfigKeys.join(prefix, key), maxKeyDepth());
            return Optional.ofNullable(entries.get(ConfigKeys.join(prefix, key)));
        }

        @Override
        public Set<String> keys(String child) {
            String full = ConfigKeys.joinPrefix(prefix, child);
            ConfigKeys.requirePrefix(full, maxKeyDepth());
            String head = full.isEmpty() ? "" : full + ".";
            Set<String> names = new TreeSet<>();
            for (String stored : entries.keySet()) {
                if (stored.startsWith(head) && stored.length() > head.length()) {
                    names.add(stored.substring(head.length()).split("\\.", 2)[0]);
                }
            }
            return Collections.unmodifiableSet(names);
        }

        @Override
        public ConfigSource snapshot(String child) {
            ConfigKeys.requirePrefix(ConfigKeys.joinPrefix(prefix, child), maxKeyDepth());
            return new PrefixedSource(entries, ConfigKeys.joinPrefix(prefix, child));
        }
    }

    private static PrefixedSource source(String prefix, String... keysAndValues) {
        Map<String, String> entries = new TreeMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            entries.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return new PrefixedSource(entries, prefix);
    }

    @Test
    void requireNamesTheFullKey() {
        // Arrange
        ConfigSource config = source(PREFIX);

        // Act
        DiwanContractsConfigException error =
                assertThrows(DiwanContractsConfigException.class, () -> config.require("host"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MISSING, error.errorCode());
        assertEquals("app.db.host", error.context().get("key"));
    }

    @Test
    void getWithTypeNamesTheFullKeyWhenTheValueIsInvalid() {
        // Arrange
        ConfigSource config = source(PREFIX, "app.db.port", "abc");

        // Act
        DiwanContractsConfigException error =
                assertThrows(DiwanContractsConfigException.class, () -> config.getInt("port"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertEquals("app.db.port", error.context().get("key"));
    }

    @Test
    void getStringListNamesTheFullKeyWhenTheKeyIsNotAList() {
        // Arrange
        ConfigSource config = source(PREFIX, "app.db.hosts", "single");

        // Act
        DiwanContractsConfigException error =
                assertThrows(
                        DiwanContractsConfigException.class, () -> config.getStringList("hosts"));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_NOT_A_LIST, error.errorCode());
        assertEquals("app.db.hosts", error.context().get("key"));
    }

    @Test
    void readsStayRelativeToThePrefix() {
        // Arrange
        ConfigSource config =
                source(
                        PREFIX,
                        "app.db.host", "localhost",
                        "app.db.hosts.0", "a",
                        "app.db.hosts.1", "b",
                        "other", "x");

        // Act and Assert
        assertEquals(Optional.of("localhost"), config.getString("host"));
        assertEquals(Optional.empty(), config.getString("other"));
        assertEquals(List.of("a", "b"), config.getStringList("hosts"));
        assertEquals(new TreeSet<>(List.of("host", "hosts")), config.keys(""));
    }

    @Test
    void depthCountsThePrefixAndTheKey() {
        // Arrange
        String longPrefix = "p.".repeat(29) + "p";
        String key = "k.k.k";
        ConfigSource config = source(longPrefix);
        int expectedDepth = 30 + 3;

        // Act
        DiwanContractsConfigException error =
                assertThrows(DiwanContractsConfigException.class, () -> config.get(key));

        // Assert
        assertEquals(ConfigSource.DEFAULT_MAX_KEY_DEPTH + 1, expectedDepth);
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertEquals(expectedDepth, error.context().get("depth"));
        assertEquals(config.maxKeyDepth(), error.context().get("limit"));
    }

    @Test
    void prefixIsEmptyByDefault() {
        // Arrange
        ConfigSource config =
                new ConfigSource() {
                    @Override
                    public Optional<String> get(String key) {
                        return Optional.empty();
                    }

                    @Override
                    public Set<String> keys(String prefix) {
                        return Set.of();
                    }

                    @Override
                    public ConfigSource snapshot(String prefix) {
                        return this;
                    }
                };

        // Act and Assert
        assertEquals("", config.prefix());
    }

    @Test
    void snapshotIsAbstractAndPrefixIsADefault() throws NoSuchMethodException {
        // Arrange
        java.lang.reflect.Method snapshot = ConfigSource.class.getMethod("snapshot", String.class);
        java.lang.reflect.Method prefix = ConfigSource.class.getMethod("prefix");

        // Act and Assert
        assertTrue(Modifier.isAbstract(snapshot.getModifiers()));
        assertFalse(Modifier.isAbstract(prefix.getModifiers()));
        assertTrue(prefix.isDefault());
        assertSame(ConfigSource.class, snapshot.getReturnType());
    }
}

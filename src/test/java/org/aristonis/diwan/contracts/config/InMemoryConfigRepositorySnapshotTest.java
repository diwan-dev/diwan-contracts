// --- about start ---
// desc: Tests that a snapshot of the in-memory repository is a read-only source fixed at the call
// and does not see a later write.
// outline: InMemoryConfigRepositorySnapshotTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;

class InMemoryConfigRepositorySnapshotTest {

    private static InMemoryConfigRepository filled() {
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("app.name", "diwan");
        config.set("app.db.host", "localhost");
        config.set("app.db.port", "5432");
        config.set("tags", List.of("a", "b"));
        return config;
    }

    private static InMemoryConfigRepository withEleven() {
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        for (int index = 0; index < 11; index++) {
            config.push("list", "v" + index);
        }
        return config;
    }

    @Test
    void snapshotIsNotARepository() {
        ConfigSource snapshot = filled().snapshot("app");

        assertFalse(snapshot instanceof ConfigRepository);
    }

    @Test
    void snapshotOfEmptyPrefixDoesNotSeeLaterWrites() {
        InMemoryConfigRepository config = filled();
        Set<String> expectedTop = Set.of("app", "tags");
        ConfigSource snapshot = config.snapshot("");

        config.set("app.name", "other");
        config.setAll(Map.of("extra.a", "1", "app.db.port", "1"));
        config.push("tags", "c");
        config.prepend("tags", "z");

        assertEquals(Optional.of("diwan"), snapshot.get("app.name"));
        assertEquals(Optional.of("5432"), snapshot.get("app.db.port"));
        assertEquals(Optional.empty(), snapshot.get("extra.a"));
        assertEquals(expectedTop, snapshot.keys(""));
        assertEquals(List.of("a", "b"), snapshot.getStringList("tags"));
        assertEquals("", snapshot.prefix());
    }

    @Test
    void snapshotOfMapBranchDoesNotSeeLaterWrites() {
        InMemoryConfigRepository config = filled();
        ConfigSource snapshot = config.snapshot("app.db");

        config.set("app.db.host", "remote");
        config.set("app.db.user", "root");
        config.setAll(Map.of("app.db.port", "1"));

        assertEquals(Optional.of("localhost"), snapshot.get("host"));
        assertEquals(Optional.of("5432"), snapshot.get("port"));
        assertEquals(Optional.empty(), snapshot.get("user"));
        assertEquals(Set.of("host", "port"), snapshot.keys(""));
        assertEquals("app.db", snapshot.prefix());
    }

    @Test
    void snapshotOfListBranchKeepsKeysAndElements() {
        InMemoryConfigRepository config = withEleven();
        List<String> expectedKeys =
                List.of("0", "1", "10", "2", "3", "4", "5", "6", "7", "8", "9");
        List<String> expectedList =
                List.of("v0", "v1", "v2", "v3", "v4", "v5", "v6", "v7", "v8", "v9", "v10");
        ConfigSource snapshot = config.snapshot("list");
        ConfigSource whole = config.snapshot("");

        config.push("list", "late");
        config.prepend("list", "first");
        config.set("list.0", "changed");

        assertEquals(expectedKeys, List.copyOf(snapshot.keys("")));
        assertEquals(Optional.of("v0"), snapshot.get("0"));
        assertEquals(expectedList, whole.getStringList("list"));
        assertEquals(Optional.empty(), snapshot.get("11"));
    }

    @Test
    void snapshotReadsAListFromOneTree() {
        InMemoryConfigRepository config = filled();
        ConfigSource snapshot = config.snapshot("");

        config.push("tags", "c");

        assertEquals(List.of("a", "b"), snapshot.getStringList("tags"));
        assertEquals(List.of("a", "b", "c"), config.getStringList("tags"));
    }

    @Test
    void snapshotNestsOverTheSameState() {
        InMemoryConfigRepository config = filled();
        ConfigSource outer = config.snapshot("app");
        ConfigSource inner = outer.snapshot("db");

        config.set("app.db.host", "remote");

        assertEquals("app.db", inner.prefix());
        assertEquals(Optional.of("localhost"), inner.get("host"));
        assertEquals(Set.of("host", "port"), new TreeSet<>(inner.keys("")));
        assertNotSame(outer, inner);
    }

    @Test
    void storedNullPrefixGivesAnEmptySource() {
        InMemoryConfigRepository config = new InMemoryConfigRepository();
        config.set("nothing", null);
        config.set("here", "x");

        ConfigSource snapshot = config.snapshot("nothing");

        assertTrue(snapshot.keys("").isEmpty());
        assertEquals(Optional.empty(), snapshot.get("a"));
        assertEquals("nothing", snapshot.prefix());
    }

    @Test
    void missingPrefixGivesAnEmptySource() {
        ConfigSource snapshot = filled().snapshot("absent.branch");

        assertTrue(snapshot.keys("").isEmpty());
        assertEquals(List.of(), snapshot.getStringList("x"));
    }

    @Test
    void snapshotRefusesANullPrefix() {
        assertThrows(NullPointerException.class, () -> filled().snapshot(null));
    }

    @Test
    void snapshotRefusesAMalformedPrefix() {
        DiwanContractsConfigException error =
                assertThrows(
                        DiwanContractsConfigException.class, () -> filled().snapshot("a..b"));

        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @Test
    void snapshotRefusesATooDeepPrefix() {
        InMemoryConfigRepository config = new InMemoryConfigRepository(3);

        DiwanContractsConfigException error =
                assertThrows(
                        DiwanContractsConfigException.class, () -> config.snapshot("a.b.c.d"));

        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
    }

    @Test
    void snapshotCountsTheFullKeyAgainstTheLimit() {
        InMemoryConfigRepository config = new InMemoryConfigRepository(3);
        config.set("a.b.c", "v");
        ConfigSource snapshot = config.snapshot("a.b");

        assertEquals(3, snapshot.maxKeyDepth());
        assertEquals(Optional.of("v"), snapshot.get("c"));
        DiwanContractsConfigException error =
                assertThrows(DiwanContractsConfigException.class, () -> snapshot.get("c.d"));
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertThrows(DiwanContractsConfigException.class, () -> snapshot.keys("c.d"));
        assertThrows(DiwanContractsConfigException.class, () -> snapshot.getStringList("c.d"));
    }

    @Test
    void snapshotRefusesAMalformedKey() {
        ConfigSource snapshot = filled().snapshot("app");

        DiwanContractsConfigException error =
                assertThrows(DiwanContractsConfigException.class, () -> snapshot.get("a..b"));

        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
        assertThrows(NullPointerException.class, () -> snapshot.get(null));
    }

    @Test
    void repositoryKeepsTheEmptyPrefix() {
        InMemoryConfigRepository config = filled();

        config.snapshot("app");

        assertEquals("", config.prefix());
    }

    @Test
    void toStringShowsNoValues() {
        ConfigSource snapshot = filled().snapshot("app.db");

        assertFalse(snapshot.toString().contains("localhost"));
        assertFalse(snapshot.toString().contains("5432"));
    }
}

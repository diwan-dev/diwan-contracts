// --- about start ---
// desc: Tests that a snapshot of the in-memory test source reads like the parent's full keys.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.junit.jupiter.api.Test;

class InMemoryConfigSourceSnapshotTest {

    private static Map<String, String> entries() {
        Map<String, String> map = new HashMap<>();
        map.put("a.b.x", "1");
        map.put("a.b.y.z", "2");
        map.put("a.b.w", "4");
        map.put("a.c", "3");
        return map;
    }

    @Test
    void snapshotReadsEqualTheParentReadsOfTheFullKey() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());

        // Act
        ConfigSource branch = parent.snapshot("a.b");

        // Assert
        assertEquals(parent.get("a.b.x"), branch.get("x"));
        assertEquals(parent.get("a.b.y.z"), branch.get("y.z"));
        assertEquals(parent.keys("a.b"), branch.keys(""));
        assertEquals(parent.keys("a.b.y"), branch.keys("y"));
        assertEquals("a.b", branch.prefix());
        assertEquals(parent.maxKeyDepth(), branch.maxKeyDepth());
    }

    @Test
    void snapshotKeyErrorsAreTheParentErrorsOfTheFullKey() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());
        ConfigSource branch = parent.snapshot("a.b");

        // Act
        DiwanContractsConfigKeyMalformedException expected =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class,
                        () -> parent.get("a.b..x"));
        DiwanContractsConfigKeyMalformedException actual =
                assertThrows(
                        DiwanContractsConfigKeyMalformedException.class, () -> branch.get(".x"));

        // Assert
        assertEquals(expected.getMessage(), actual.getMessage());
    }

    @Test
    void aNestedSnapshotEqualsTheSnapshotOfTheJoinedPrefix() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());

        // Act
        ConfigSource nested = parent.snapshot("a").snapshot("b");
        ConfigSource direct = parent.snapshot("a.b");

        // Assert
        assertEquals(direct.prefix(), nested.prefix());
        assertEquals(direct.keys(""), nested.keys(""));
        assertEquals(direct.get("x"), nested.get("x"));
    }

    @Test
    void theEmptyPrefixGivesTheWholeSource() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());

        // Act
        ConfigSource whole = parent.snapshot("");

        // Assert
        assertEquals("", whole.prefix());
        assertEquals(parent.keys(""), whole.keys(""));
        assertEquals(Optional.of("3"), whole.get("a.c"));
    }

    @Test
    void aNullPrefixFailsWithNullPointerException() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());

        // Act and Assert
        NullPointerException thrown =
                assertThrows(NullPointerException.class, () -> parent.snapshot(null));
        assertEquals("prefix", thrown.getMessage());
    }

    @Test
    void aMissingPrefixGivesAnEmptySource() {
        // Arrange
        InMemoryConfigSource parent = new InMemoryConfigSource(entries());

        // Act
        ConfigSource none = parent.snapshot("nothing.here");

        // Assert
        assertEquals(Set.of(), none.keys(""));
        assertEquals(Optional.empty(), none.get("x"));
    }

    @Test
    void aLaterChangeToTheCallersMapIsNotSeen() {
        // Arrange
        Map<String, String> map = entries();
        InMemoryConfigSource parent = new InMemoryConfigSource(map);
        ConfigSource branch = parent.snapshot("a.b");

        // Act
        map.put("a.b.late", "9");

        // Assert
        assertEquals(Optional.empty(), branch.get("late"));
        assertFalse(branch.keys("").contains("late"));
    }
}

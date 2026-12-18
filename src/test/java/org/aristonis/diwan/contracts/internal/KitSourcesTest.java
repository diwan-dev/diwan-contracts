// --- about start ---
// desc: Tests that KitSources walks kit sub-folders, keeps the flat listing flat and fails on a
// missing folder, and that SourceFiles finds the repository root from the kit folder.
// outline: KitSourcesTest
// --- about end ---
package org.aristonis.diwan.contracts.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Pins the source-scan helpers that every kit group scan relies on.
 *
 * <p>Thread safety: the property test sets and restores a system property, so it runs alone in
 * its own try block; the other tests keep no state.
 */
class KitSourcesTest {

    private static final String CONFIG_FILE = "ConfigSourceContract.java";
    private static final String ROOT_PROPERTY = "diwan.sourceRoot";

    @Test
    void javaFilesUnderFindsAFileInTheConfigGroupFolder() throws IOException {
        // Arrange
        Path group = KitSources.kitGroup("config");

        // Act
        List<String> names = KitSources.namesOf(KitSources.javaFilesUnder(group));

        // Assert
        assertTrue(names.contains(CONFIG_FILE), "The group scan did not reach " + CONFIG_FILE);
    }

    @Test
    void javaFilesUnderWalksSubFoldersOfTheKitRoot() throws IOException {
        // Arrange
        Path kitRoot = KitSources.kitGroup("");

        // Act
        List<String> names = KitSources.namesOf(KitSources.javaFilesUnder(kitRoot));

        // Assert
        assertTrue(names.contains(CONFIG_FILE), "The walk missed a sub-folder file");
    }

    @Test
    void javaFilesUnderReturnsASortedList() throws IOException {
        // Arrange
        Path kitRoot = KitSources.kitGroup("");

        // Act
        List<Path> files = KitSources.javaFilesUnder(kitRoot);

        // Assert
        List<Path> sorted = new ArrayList<>(files);
        sorted.sort(null);
        assertEquals(sorted, files, "The walk is not sorted");
    }

    @Test
    void javaFilesInOnTheKitRootDoesNotListAGroupFile() throws IOException {
        // Arrange
        Path kitRoot = KitSources.kitGroup("");

        // Act
        List<String> names = KitSources.namesOf(KitSources.javaFilesIn(kitRoot));

        // Assert
        assertFalse(names.contains(CONFIG_FILE), "The flat listing went into a sub-folder");
    }

    @Test
    void sourceRootIsTheRepositoryRootFromTheRootAndFromTheKitFolder() {
        // Arrange
        Path root = SourceFiles.sourceRootFrom(Path.of(""));
        Path kitFolder = root.resolve("testing");

        // Act
        Path fromKit = SourceFiles.sourceRootFrom(kitFolder);

        // Assert
        assertTrue(
                Files.isRegularFile(root.resolve("settings.gradle.kts")), "Not the root: " + root);
        assertEquals(root, fromKit, "The kit folder gave a different root");
    }

    @Test
    void theRootPropertyWinsWhenSet() {
        // Arrange
        String before = System.getProperty(ROOT_PROPERTY);
        Path other = Path.of("some", "other", "folder").toAbsolutePath();
        System.setProperty(ROOT_PROPERTY, other.toString());

        // Act
        Path root;
        try {
            root = SourceFiles.sourceRoot();
        } finally {
            restore(before);
        }

        // Assert
        assertEquals(other, root, "The property did not win");
    }

    @Test
    void aMissingFolderFailsWithItsPath() {
        // Arrange
        Path missing = KitSources.kitGroup("no-such-group");

        // Act
        AssertionError failure =
                assertThrows(AssertionError.class, () -> KitSources.javaFilesUnder(missing));

        // Assert
        assertTrue(failure.getMessage().contains("no-such-group"), "No path in " + failure);
    }

    private static void restore(String before) {
        if (before == null) {
            System.clearProperty(ROOT_PROPERTY);
        } else {
            System.setProperty(ROOT_PROPERTY, before);
        }
    }
}

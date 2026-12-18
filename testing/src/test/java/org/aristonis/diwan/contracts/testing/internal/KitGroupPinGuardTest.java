// --- about start ---
// desc: Tests that every kit group folder has a check-name pin: a names file and a pin test class.
// outline: KitGroupPinGuardTest, kitHoldsTheConfigGroupAmongItsGroups, everyKitGroupHasANamesFile,
// everyKitGroupHasAPinTestClass, groups
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.SourceFiles.sourceRoot;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class KitGroupPinGuardTest {

    private static final String INTERNAL_GROUP = "internal";
    private static final String TEST_PACKAGE_PATH =
            "testing/src/test/java/org/aristonis/diwan/contracts/testing/";
    private static final String RESOURCE_PATH =
            "testing/src/test/resources/org/aristonis/diwan/contracts/testing/";

    @Test
    void kitHoldsTheConfigGroupAmongItsGroups() throws IOException {
        // Arrange & Act
        List<String> groups = groups();

        // Assert
        assertTrue(!groups.isEmpty(), "no kit group folder found under " + kitGroup(""));
        assertTrue(groups.contains("config"), "the config kit group is missing: " + groups);
    }

    @Test
    void everyKitGroupHasANamesFile() throws IOException {
        // Arrange
        List<String> groups = groups();

        // Act & Assert
        for (String group : groups) {
            Path names = sourceRoot().resolve(RESOURCE_PATH + group + "/kit-check-names.txt");
            assertTrue(Files.isRegularFile(names),
                    "kit group '" + group + "' has no check-name pin file: " + names);
        }
    }

    @Test
    void everyKitGroupHasAPinTestClass() throws IOException {
        // Arrange
        List<String> groups = groups();

        // Act & Assert
        for (String group : groups) {
            String className = Character.toUpperCase(group.charAt(0)) + group.substring(1)
                    + "KitCheckNamesPinTest";
            Path pinTest = sourceRoot().resolve(TEST_PACKAGE_PATH + group + "/" + className
                    + ".java");
            assertTrue(Files.isRegularFile(pinTest),
                    "kit group '" + group + "' has no pin test class: " + pinTest);
        }
    }

    private static List<String> groups() throws IOException {
        try (Stream<Path> children = Files.list(kitGroup(""))) {
            return children.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> !INTERNAL_GROUP.equals(name))
                    .sorted()
                    .toList();
        }
    }
}

// --- about start ---
// desc: Tests the compiled console classes for Java 17 class-file version and for no reflection
// or service-loading references, reading the class bytes without loading them.
// outline: ConsoleClassFileTest, allNamedClassesAreFound, everyClassHasJava17MajorVersion,
// noClassReferencesReflectionOrServiceLoading
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.internal.ClassFiles;
import org.junit.jupiter.api.Test;

class ConsoleClassFileTest {

    private static final String CONSOLE_DIR = "org/aristonis/diwan/contracts/console/";
    private static final String MISSING_CLASS = "every named class must be on the classpath";
    private static final List<String> CLASS_NAMES = List.of(
            CONSOLE_DIR + "ConsoleKernel");

    @Test
    void allNamedClassesAreFound() throws IOException {
        // Arrange
        List<String> names = CLASS_NAMES;

        // Act
        Map<String, byte[]> found = ClassFiles.load(names);

        // Assert
        assertEquals(names.size(), found.size(), MISSING_CLASS);
    }

    @Test
    void everyClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertJava17(found);
    }

    @Test
    void noClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertNoReflection(found);
    }
}

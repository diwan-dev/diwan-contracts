// --- about start ---
// desc: Text scans of the error main code: no reflection or discovery, no JSON library name, no
// implementation or construction of the JSON interfaces.
// outline: ErrorMainSourceRulesTest, mainFiles
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.aristonis.diwan.contracts.internal.KitSources.REFLECTION_PATTERNS;
import static org.aristonis.diwan.contracts.internal.KitSources.SUPERTYPE_HEADER;
import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.SourceFiles.sourceRoot;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the error folder of the
 * contracts main sources as text, so a reflection call, a JSON library name or an
 * implementation of the JSON interfaces fails the build. Comments are removed before each scan,
 * so documentation may use the plain words that the patterns ban as code.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ErrorMainSourceRulesTest {

    private static final Path GROUP_DIR =
            sourceRoot().resolve("src/main/java/org/aristonis/diwan/contracts/error");
    private static final String EXPECTED_FILE = "ErrorCode.java";
    @Test
    void errorMainUsesNoReflectionAndNoDiscovery() throws IOException {
        // Arrange
        List<Path> files = mainFiles();
        List<Pattern> banned = REFLECTION_PATTERNS;

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertTrue(namesOf(files).contains(EXPECTED_FILE),
                "The scan did not reach " + EXPECTED_FILE);
        assertTrue(hits.isEmpty(), "Reflection or discovery in error main: " + hits);
    }

    @Test
    void errorMainNamesNoJsonLibrary() throws IOException {
        // Arrange
        List<Path> files = mainFiles();
        List<Pattern> libraries = Arrays.asList(
                Pattern.compile("(?i)jackson"),
                Pattern.compile("(?i)\\bgson\\b"),
                Pattern.compile("\\bcom\\.google\\.gson\\b"));

        // Act
        List<String> hits = findHits(files, libraries);

        // Assert
        assertFalse(files.isEmpty(), "No error main file was scanned");
        assertTrue(hits.isEmpty(), "JSON library named in error main code: " + hits);
    }

    @Test
    void errorMainImplementsNeitherJsonInterfaceNorBuildsOne() throws IOException {
        // Arrange
        List<Path> files = mainFiles();
        List<Pattern> rules = Arrays.asList(
                Pattern.compile(SUPERTYPE_HEADER + "(?:Jsonable|JsonEncoder)\\b"),
                Pattern.compile("\\bnew\\s+(?:Jsonable|JsonEncoder)\\s*(?:<[^>]*>)?\\s*\\("));

        // Act
        List<String> hits = findHits(files, rules);

        // Assert
        assertFalse(files.isEmpty(), "No error main file was scanned");
        assertTrue(hits.isEmpty(), "Implementation of a JSON interface in error main: " + hits);
    }

    private static List<Path> mainFiles() throws IOException {
        List<Path> files = javaFilesIn(GROUP_DIR);
        return files;
    }
}

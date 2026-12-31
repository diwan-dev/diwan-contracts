// --- about start ---
// desc: Text scans of the config kit group folder: no reflection or discovery, no test
// framework, ordered data only, no Locale.setDefault, and no file over 800 lines.
// outline: ConfigKitSourceRulesTest, kitFiles
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.aristonis.diwan.contracts.internal.KitSources.MAX_FILE_LINES;
import static org.aristonis.diwan.contracts.internal.KitSources.REFLECTION_PATTERNS;
import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the config kit group folder as text, so a reflection call, a service discovery, a test
 * framework import, an unordered map, a change of the JVM locale or an oversized file in the kit
 * fails the build. Comments are removed before each scan, so documentation may name a banned
 * call.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ConfigKitSourceRulesTest {

    private static final String KIT_GROUP = "config";
    private static final String SEEN_FILE = "ConfigSourceContract.java";

    @Test
    void scanSeesTheConfigKitFiles() throws IOException {
        // Arrange
        List<Path> files = kitFiles();

        // Act
        List<String> names = namesOf(files);

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(names.contains(SEEN_FILE), "Missing kit file " + SEEN_FILE + " in " + names);
    }

    @Test
    void kitUsesNoReflectionAndNoDiscovery() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> banned = REFLECTION_PATTERNS;

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(hits.isEmpty(), "Reflection or discovery in the config kit: " + hits);
    }

    @Test
    void kitImportsNoTestFramework() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> banned = Arrays.asList(
                importOf("org\\.junit"), importOf("org\\.testng"),
                importOf("io\\.kotest"), importOf("org\\.assertj"));

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(hits.isEmpty(), "Test framework import in the config kit: " + hits);
    }

    @Test
    void kitDataIsOrderedOnly() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> unordered = Arrays.asList(
                Pattern.compile("\\bSet\\.of\\s*\\("),
                Pattern.compile("\\bMap\\.of\\s*\\("),
                Pattern.compile("\\bList\\.of\\s*\\("),
                Pattern.compile("\\bHashMap\\b"));

        // Act
        List<String> hits = findHits(files, unordered);

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(hits.isEmpty(), "Unordered collection in the config kit: " + hits);
    }

    @Test
    void kitChangesNoJvmLocale() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> setter =
                Arrays.asList(Pattern.compile("\\bLocale\\s*\\.\\s*setDefault\\s*\\("));

        // Act
        List<String> hits = findHits(files, setter);

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(hits.isEmpty(), "Locale.setDefault in the config kit group: " + hits);
    }

    @Test
    void noKitFileIsOver800Lines() throws IOException {
        // Arrange
        List<Path> files = kitFiles();

        // Act
        List<String> tooLong = new ArrayList<>();
        for (Path file : files) {
            String text = readSource(file);
            int lines = text.length() - text.replace("\n", "").length();
            if (lines > MAX_FILE_LINES) {
                tooLong.add(file + " has " + lines + " lines");
            }
        }

        // Assert
        assertFalse(files.isEmpty(), "No config kit file was scanned");
        assertTrue(tooLong.isEmpty(), "Files over " + MAX_FILE_LINES + " lines: " + tooLong);
    }

    private static Pattern importOf(String packageRegex) {
        return Pattern.compile("\\bimport\\s+(?:static\\s+)?" + packageRegex + "\\b");
    }

    private static List<Path> kitFiles() throws IOException {
        return javaFilesUnder(kitGroup(KIT_GROUP));
    }
}

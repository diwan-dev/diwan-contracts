// --- about start ---
// desc: Text scans of the shared kit sources, the kit root and the internal helper folder: no
// reflection or discovery, no file over the line limit, and no global-state change outside the
// locale helper.
// outline: KitSharedSourceRulesTest, rootFiles, internalFiles, allFiles
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import static org.aristonis.diwan.contracts.internal.KitSources.MAX_FILE_LINES;
import static org.aristonis.diwan.contracts.internal.KitSources.REFLECTION_PATTERNS;
import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the kit root folder and the kit internal folder as text, so reflection, discovery, an
 * oversized file or a global-state change outside the locale helper fails the build. Comments
 * are removed before each scan, so documentation may name a banned call.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class KitSharedSourceRulesTest {

    private static final String ROOT_FILE = "ContractCheck.java";
    private static final String INTERNAL_FILE = "Verify.java";
    private static final String LOCALE_FILE = "KitLocale.java";

    private static final List<Pattern> GLOBAL_CHANGE = Arrays.asList(
            Pattern.compile("\\bLocale\\.setDefault\\b"),
            Pattern.compile("\\bTimeZone\\.setDefault\\b"),
            Pattern.compile("\\bSystem\\.(?:setProperty|setProperties|clearProperty)\\b"),
            Pattern.compile("\\bSystem\\.(?:setOut|setErr|setIn)\\b"));

    @Test
    void eachScannedFolderHoldsItsNamedFile() throws IOException {
        // Arrange
        List<String> rootNames = namesOf(rootFiles());
        List<String> internalNames = namesOf(internalFiles());

        // Act
        boolean hasRootFile = rootNames.contains(ROOT_FILE);
        boolean hasInternalFile = internalNames.contains(INTERNAL_FILE);

        // Assert
        assertTrue(hasRootFile, "Kit root folder misses " + ROOT_FILE + ": " + rootNames);
        assertTrue(hasInternalFile,
                "Kit internal folder misses " + INTERNAL_FILE + ": " + internalNames);
    }

    @Test
    void sharedKitFilesUseNoReflectionAndNoDiscovery() throws IOException {
        // Arrange
        List<Path> files = allFiles();

        // Act
        List<String> hits = findHits(files, REFLECTION_PATTERNS);

        // Assert
        assertFalse(files.isEmpty(), "No shared kit file was scanned");
        assertTrue(hits.isEmpty(), "Reflection or discovery in the shared kit: " + hits);
    }

    @Test
    void noSharedKitFileIsOverTheLineLimit() throws IOException {
        // Arrange
        List<Path> files = allFiles();

        // Act
        List<String> tooLong = new ArrayList<>();
        for (Path file : files) {
            String text = readSource(file);
            int lines = text.length() - text.replace("\n", "").length();
            if (lines > MAX_FILE_LINES) {
                tooLong.add(file.getFileName() + " has " + lines + " lines");
            }
        }

        // Assert
        assertFalse(files.isEmpty(), "No shared kit file was scanned");
        assertTrue(tooLong.isEmpty(), "Files over " + MAX_FILE_LINES + " lines: " + tooLong);
    }

    @Test
    void onlyTheLocaleHelperChangesGlobalState() throws IOException {
        // Arrange
        List<Path> files = allFiles();
        List<Path> allowed = new ArrayList<>();
        List<Path> others = new ArrayList<>();
        for (Path file : files) {
            if (file.getFileName().toString().equals(LOCALE_FILE)) {
                allowed.add(file);
            } else {
                others.add(file);
            }
        }

        // Act
        List<String> hitsOutside = findHits(others, GLOBAL_CHANGE);
        List<String> hitsInside = findHits(allowed, GLOBAL_CHANGE);

        // Assert
        assertEquals(Set.of(LOCALE_FILE), Set.copyOf(namesOf(allowed)),
                "The allowed set is exactly the locale helper, and it was scanned");
        assertEquals(1, allowed.size(), "More than one file matches " + LOCALE_FILE);
        assertFalse(others.isEmpty(), "No file outside the locale helper was scanned");
        assertFalse(hitsInside.isEmpty(), "The locale helper no longer changes the locale");
        assertTrue(hitsOutside.isEmpty(),
                "Global state change outside " + LOCALE_FILE + ": " + hitsOutside);
    }

    private static List<Path> rootFiles() throws IOException {
        return javaFilesIn(kitGroup(""));
    }

    private static List<Path> internalFiles() throws IOException {
        return javaFilesUnder(kitGroup("internal"));
    }

    private static List<Path> allFiles() throws IOException {
        List<Path> files = new ArrayList<>(rootFiles());
        files.addAll(internalFiles());
        return files;
    }
}

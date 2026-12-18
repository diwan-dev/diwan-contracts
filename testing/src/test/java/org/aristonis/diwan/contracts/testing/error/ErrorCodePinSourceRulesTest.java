// --- about start ---
// desc: Text scans of the error kit group: banned APIs, test imports, case folding, locale-
// dependent calls and file size, plus the dependency guard on the testing build file.
// outline: ErrorCodePinSourceRulesTest, kitFiles, pinTestFiles, assertSaw
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import static org.aristonis.diwan.contracts.internal.KitSources.MAX_FILE_LINES;
import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.aristonis.diwan.contracts.internal.KitSources.stripComments;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.aristonis.diwan.contracts.internal.SourceFiles;
import org.junit.jupiter.api.Test;

/**
 * Scans the sources of the error kit group as text, so a banned call or a stray dependency
 * fails the build. Comments are removed before each scan, so documentation may name a banned call.
 */
class ErrorCodePinSourceRulesTest {

    private static final String KIT_GROUP = "error";
    private static final String PIN_TEST_DIR =
            "testing/src/test/java/org/aristonis/diwan/contracts/testing/error";
    private static final String TESTING_BUILD = "testing/build.gradle.kts";
    private static final String THIS_FILE = "ErrorCodePinSourceRulesTest.java";

    private static final String KIT_FILE_SEEN = "ErrorCodePin.java";
    private static final String TEST_FILE_SEEN = "ErrorCodePinShapeTest.java";

    @Test
    void kitSourcesUseNoBannedApi() throws IOException {
        // Arrange
        List<Pattern> banned = bannedApiPatterns();

        // Act
        List<String> hits = findHits(kitFiles(), banned);

        // Assert
        assertTrue(hits.isEmpty(), "Banned API in the kit sources: " + hits);
    }

    @Test
    void kitSourcesImportNoTestFramework() throws IOException {
        // Arrange
        Pattern framework = Pattern.compile("^\\s*import\\s+(static\\s+)?org\\." + "junit",
                Pattern.MULTILINE);

        // Act
        List<String> hits = findHits(kitFiles(), Arrays.asList(framework));

        // Assert
        assertTrue(hits.isEmpty(), "Test framework import in the kit sources: " + hits);
    }

    @Test
    void testingBuildDeclaresOnlyTheContractsAndItsTestFixtures() throws IOException {
        // Arrange
        Path build = SourceFiles.sourceRoot().resolve(TESTING_BUILD);
        Pattern declaration = Pattern.compile(
                "^\\s*(api|implementation|compileOnly|runtimeOnly|annotationProcessor"
                        + "|test\\w*)\\s*\\(.*$", Pattern.MULTILINE);

        // Act
        String text = stripComments(readSource(build));
        List<String> declarations = new ArrayList<>();
        Matcher found = declaration.matcher(text);
        while (found.find()) {
            declarations.add(found.group().trim());
        }

        // Assert
        assertEquals(Arrays.asList("api(project(\":\"))",
                "testImplementation(testFixtures(project(\":\")))"), declarations,
                "Dependencies declared in " + build);
    }

    @Test
    void kitMainSourceHasNoCaseFolding() throws IOException {
        // Arrange
        List<Pattern> folding = Arrays.asList(
                word("to", "UpperCase"), word("to", "LowerCase"), word("equals", "IgnoreCase"));

        // Act
        List<String> hits = findHits(kitFiles(), folding);

        // Assert
        assertTrue(hits.isEmpty(), "Case folding in the kit main sources: " + hits);
    }

    @Test
    void kitSourcesAndKitTestsCallNoLocaleDependentMethod() throws IOException {
        // Arrange
        List<Pattern> localeCalls = Arrays.asList(
                word("to", "UpperCase"), word("to", "LowerCase"),
                Pattern.compile("\\bString\\." + "format\\((?!\\s*[\\w.]*[Ll]ocale)"),
                Pattern.compile("\\bLocale\\." + "setDefault\\b"));
        List<Path> files = new ArrayList<>(kitFiles());
        files.addAll(pinTestFiles());

        // Act
        List<String> hits = findHits(files, localeCalls);

        // Assert
        assertTrue(hits.isEmpty(), "Locale-dependent call: " + hits);
    }

    @Test
    void noKitFileIsOver800Lines() throws IOException {
        // Arrange
        List<Path> files = new ArrayList<>(kitFiles());
        files.addAll(javaFilesIn(pinTestDir()));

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
        assertTrue(tooLong.isEmpty(), "Files over " + MAX_FILE_LINES + " lines: " + tooLong);
    }

    private static List<Pattern> bannedApiPatterns() {
        return Arrays.asList(
                Pattern.compile("\\bList\\." + "of\\("),
                Pattern.compile("\\bList\\." + "copyOf\\("),
                Pattern.compile("\\bSet\\." + "of\\("), Pattern.compile("\\bSet\\." + "copyOf\\("),
                Pattern.compile("\\bMap\\." + "of\\("), Pattern.compile("\\.to" + "List\\(\\)"),
                Pattern.compile("Collectors\\." + "toUnmodifiable"),
                Pattern.compile("\\.st" + "rip\\("), Pattern.compile("\\.li" + "nes\\("),
                Pattern.compile("\\.isBl" + "ank\\("), Pattern.compile("\\.rep" + "eat\\("),
                Pattern.compile("\\bFi" + "les\\."), word("readAll", "Bytes"),
                word("readN", "Bytes"), word("transfer", "To"),
                Pattern.compile("Optional[^;]*\\.is" + "Empty\\("),
                word("requireNonNull", "Else"),
                Pattern.compile("\\bre" + "cord\\s+\\w+\\s*[(<]"),
                Pattern.compile("\\bString\\." + "format\\("),
                Pattern.compile("java\\.lang\\." + "reflect"),
                Pattern.compile("\\bset" + "Accessible\\("),
                Pattern.compile("\\bProcess" + "Builder\\b"),
                Pattern.compile("\\bRuntime\\." + "getRuntime\\("));
    }

    private static Pattern word(String first, String second) {
        return Pattern.compile("\\b" + first + second + "\\b");
    }

    private static List<Path> kitFiles() throws IOException {
        List<Path> files = javaFilesUnder(kitGroup(KIT_GROUP));
        assertSaw(files, KIT_FILE_SEEN);
        return files;
    }

    private static List<Path> pinTestFiles() throws IOException {
        List<Path> all = javaFilesIn(pinTestDir());
        assertSaw(all, TEST_FILE_SEEN);
        List<Path> files = new ArrayList<>();
        for (Path file : all) {
            if (!file.getFileName().toString().equals(THIS_FILE)) {
                files.add(file);
            }
        }
        return files;
    }

    private static Path pinTestDir() {
        return SourceFiles.sourceRoot().resolve(PIN_TEST_DIR);
    }

    private static void assertSaw(List<Path> files, String name) {
        assertTrue(namesOf(files).contains(name), "Scan did not see " + name + " in " + files);
    }
}

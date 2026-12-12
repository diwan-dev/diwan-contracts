// --- about start ---
// desc: Text scans of the pin kit sources: banned APIs, test imports, case folding.
// outline: ErrorCodePinSourceRulesTest, stripComments, readSource, kitFiles, pinTestFiles
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the sources of the pin kit as text, so a banned call or a stray dependency fails the
 * build. Comments are removed before each scan, so documentation may name a banned call.
 */
class ErrorCodePinSourceRulesTest {

    private static final String KIT_DIR =
            "testing/src/main/java/org/aristonis/diwan/contracts/testing";
    private static final String PIN_TEST_DIR = "src/test/java/org/aristonis/diwan/contracts/pin";
    private static final String TESTING_BUILD = "testing/build.gradle.kts";
    private static final String THIS_FILE = "ErrorCodePinSourceRulesTest.java";
    private static final int MAX_LINES = 800;

    private static final List<String> NEW_KIT_FILES = Arrays.asList(
            "ErrorCodePin.java", "PinSpec.java", "PinLine.java", "PinFile.java",
            "PinConstant.java", "PinFileChecks.java", "PinEnumChecks.java");

    /** The locale scan skips this kit file: its one check changes the default locale on purpose. */
    private static final String LOCALE_CHECK_FILE = "SourceTypedChecks.java";

    @Test
    void kitSourcesUseNoBannedApi() throws IOException {
        // Arrange
        List<Pattern> banned = bannedApiPatterns();
        List<String> files = new ArrayList<>(NEW_KIT_FILES);
        files.add("Verify.java");

        // Act
        List<String> hits = findHits(kitFiles(files), banned);

        // Assert
        assertTrue(hits.isEmpty(), "Banned API in the kit sources: " + hits);
    }

    @Test
    void kitSourcesImportNoTestFramework() throws IOException {
        // Arrange
        Pattern framework = Pattern.compile("^\\s*import\\s+(static\\s+)?org\\." + "junit",
                Pattern.MULTILINE);
        List<String> files = new ArrayList<>(NEW_KIT_FILES);
        files.add("Verify.java");

        // Act
        List<String> hits = findHits(kitFiles(files), Arrays.asList(framework));

        // Assert
        assertTrue(hits.isEmpty(), "Test framework import in the kit sources: " + hits);
    }

    @Test
    void testingBuildHasOnlyTheContractsDependency() throws IOException {
        // Arrange
        Path build = Paths.get(TESTING_BUILD);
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
        assertEquals(Arrays.asList("api(project(\":\"))"), declarations,
                "Dependencies declared in " + build);
    }

    @Test
    void kitMainSourceHasNoCaseFolding() throws IOException {
        // Arrange
        List<Pattern> folding = Arrays.asList(
                word("to", "UpperCase"), word("to", "LowerCase"), word("equals", "IgnoreCase"));

        // Act
        List<String> hits = findHits(kitFiles(NEW_KIT_FILES), folding);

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
        List<Path> files = new ArrayList<>();
        for (Path file : javaFilesIn(Paths.get(KIT_DIR))) {
            if (!file.getFileName().toString().equals(LOCALE_CHECK_FILE)) {
                files.add(file);
            }
        }
        files.addAll(pinTestFiles());

        // Act
        List<String> hits = findHits(files, localeCalls);

        // Assert
        assertTrue(hits.isEmpty(), "Locale-dependent call: " + hits);
    }

    @Test
    void noKitFileIsOver800Lines() throws IOException {
        // Arrange
        List<Path> files = new ArrayList<>(javaFilesIn(Paths.get(KIT_DIR)));
        files.addAll(javaFilesIn(Paths.get(PIN_TEST_DIR)));

        // Act
        List<String> tooLong = new ArrayList<>();
        for (Path file : files) {
            String text = readSource(file);
            int lines = text.length() - text.replace("\n", "").length();
            if (lines > MAX_LINES) {
                tooLong.add(file + " has " + lines + " lines");
            }
        }

        // Assert
        assertTrue(tooLong.isEmpty(), "Files over " + MAX_LINES + " lines: " + tooLong);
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

    private static List<Path> kitFiles(List<String> names) {
        List<Path> files = new ArrayList<>();
        for (String name : names) {
            files.add(Paths.get(KIT_DIR, name));
        }
        return files;
    }

    private static List<Path> pinTestFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path file : javaFilesIn(Paths.get(PIN_TEST_DIR))) {
            if (!file.getFileName().toString().equals(THIS_FILE)) {
                files.add(file);
            }
        }
        return files;
    }

    private static List<Path> javaFilesIn(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            fail("Source folder not found: " + directory.toAbsolutePath());
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.java")) {
            for (Path file : stream) {
                files.add(file);
            }
        }
        files.sort(null);
        return files;
    }

    private static List<String> findHits(List<Path> files, List<Pattern> patterns)
            throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path file : files) {
            String text = stripComments(readSource(file));
            for (Pattern pattern : patterns) {
                if (pattern.matcher(text).find()) {
                    hits.add(file.getFileName() + " matches " + pattern.pattern());
                }
            }
        }
        return hits;
    }

    private static String readSource(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            fail("Source file not found: " + file.toAbsolutePath());
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            while (line != null) {
                text.append(line).append('\n');
                line = reader.readLine();
            }
        }
        return text.toString();
    }

    /**
     * Removes line and block comments, keeping string and character literals as they are.
     *
     * @param source the text of a Java or Kotlin script file
     * @return the text with every comment replaced by nothing, line breaks kept
     */
    private static String stripComments(String source) {
        StringBuilder out = new StringBuilder(source.length());
        int i = 0;
        int length = source.length();
        while (i < length) {
            char c = source.charAt(i);
            char next = i + 1 < length ? source.charAt(i + 1) : '\0';
            if (c == '/' && next == '/') {
                while (i < length && source.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && next == '*') {
                int end = source.indexOf("*/", i + 2);
                int stop = end < 0 ? length : end + 2;
                for (int k = i; k < stop; k++) {
                    if (source.charAt(k) == '\n') {
                        out.append('\n');
                    }
                }
                i = stop;
            } else if (c == '"' || c == '\'') {
                i = copyLiteral(source, i, out);
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static int copyLiteral(String source, int start, StringBuilder out) {
        char quote = source.charAt(start);
        out.append(quote);
        int i = start + 1;
        while (i < source.length()) {
            char c = source.charAt(i);
            out.append(c);
            i++;
            if (c == '\\' && i < source.length()) {
                out.append(source.charAt(i));
                i++;
            } else if (c == quote || c == '\n') {
                break;
            }
        }
        return i;
    }
}

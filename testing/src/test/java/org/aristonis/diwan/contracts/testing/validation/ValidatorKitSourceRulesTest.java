// --- about start ---
// desc: Text scans of the validation kit group sources: no kit test class or test framework,
// ordered data only, package-private sample rules, no global state, no file over 500 code lines.
// outline: ValidatorKitSourceRulesTest, kitFiles, kitTestFiles
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.aristonis.diwan.contracts.internal.KitSources.stripComments;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * Scans the sources of the validation kit group as text, so a kit test class, a test framework, an
 * unordered collection or a global-state change in the group fails the build. Comments are removed
 * before each scan, so documentation may name a banned call.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ValidatorKitSourceRulesTest {

    private static final String KIT_GROUP = "validation";
    private static final String KIT_TEST_DIR =
            "testing/src/test/java/org/aristonis/diwan/contracts/testing/validation";
    private static final String KIT_TEST_FILE = "ValidatorKitTest.java";
    private static final String TEST_PACKAGE =
            "org\\.aristonis\\.diwan\\.contracts\\.testing\\.validation";
    private static final String VALIDATOR_PREFIX = "Validator";
    private static final String RULES_FILE = "ValidatorRules.java";
    private static final int MIN_VALIDATOR_FILES = 10;
    private static final int MAX_CODE_LINES = 500;

    private static final List<String> EXPECTED_KIT_FILES = Arrays.asList(
            "ValidatorContract.java", "ValidatorKit.java", "ValidatorRules.java",
            "ResultCall.java");

    private static final List<String> REQUIRED_SAMPLE_RULES = Arrays.asList(
            "Counting", "Failing", "KitFault", "KitError", "Throwing", "ReentryProbe");

    private static final Pattern NESTED_TYPE = Pattern.compile(
            "^\\s+(?:(?:public|protected|private|static|final|abstract)\\s+)*"
                    + "(?:class|interface|enum)\\s+(\\w+)", Pattern.MULTILINE);
    private static final Pattern BLOCK_COMMENT =
            Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    @Test
    void kitImportsNoRootTestClass() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        // The kit and its tests share the package name, so the ban lists the test classes by
        // name instead of the whole package.
        List<Pattern> kitTests = new ArrayList<>();
        for (Path test : kitTestFiles()) {
            String name = test.getFileName().toString().replace(".java", "");
            kitTests.add(importOf(TEST_PACKAGE + "\\." + name + "\\b"));
        }
        kitTests.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.internal\\."));

        // Act
        List<String> hits = findHits(files, kitTests);

        // Assert
        assertTrue(hits.isEmpty(), "Kit test class imported by the validation kit group: " + hits);
    }

    @Test
    void kitHasNoTestFrameworkImport() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> frameworks = Arrays.asList(
                importOf("org\\.junit"), importOf("org\\.testng"),
                importOf("io\\.kotest"), importOf("org\\.assertj"));

        // Act
        List<String> hits = findHits(files, frameworks);

        // Assert
        assertTrue(hits.isEmpty(), "Test framework imported by the validation kit group: " + hits);
    }

    @Test
    void requiredSampleRulesExistAndEveryNestedTypeIsPackagePrivate() throws IOException {
        // Arrange
        Path rules = kitFiles().stream()
                .filter(file -> file.getFileName().toString().equals(RULES_FILE))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing kit file " + RULES_FILE));
        String text = stripComments(readSource(rules));

        // Act
        List<String> nested = new ArrayList<>();
        List<String> exposed = new ArrayList<>();
        Matcher matcher = NESTED_TYPE.matcher(text);
        while (matcher.find()) {
            nested.add(matcher.group(1));
            if (matcher.group().matches("(?s).*\\b(public|protected|private)\\b.*")) {
                exposed.add(matcher.group(1));
            }
        }

        // Assert
        List<String> missing = new ArrayList<>(REQUIRED_SAMPLE_RULES);
        missing.removeAll(nested);
        assertTrue(missing.isEmpty(), RULES_FILE + " must declare the sample rules " + missing
                + " as nested types; found " + nested);
        assertTrue(exposed.isEmpty(), "Nested types in " + RULES_FILE + " must be package-private"
                + " (drop the public, protected or private modifier): " + exposed);
    }

    @Test
    void kitDataIsOrderedOnly() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> unordered = Arrays.asList(
                Pattern.compile("\\bSet\\.of\\s*\\("),
                Pattern.compile("\\bMap\\.of\\s*\\("),
                Pattern.compile("\\bnew\\s+Hash(?:Map|Set)\\b"));

        // Act
        List<String> hits = findHits(files, unordered);

        // Assert
        assertTrue(hits.isEmpty(), "Unordered collection in the validation kit group: " + hits);
    }

    @Test
    void kitChangesNoGlobalStateAndStartsNoThread() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        List<Pattern> banned = Arrays.asList(
                Pattern.compile("\\bnew\\s+Thread\\b"),
                Pattern.compile("\\bExecutors?\\b"),
                Pattern.compile("\\bLocale\\.setDefault\\b"),
                Pattern.compile("\\bTimeZone\\.setDefault\\b"),
                Pattern.compile("\\bSystem\\.(?:setProperty|setProperties|clearProperty)\\b"));

        // Act
        List<String> hits = findHits(files, banned);

        // Assert
        assertTrue(hits.isEmpty(), "Global state or thread in the validation kit group: " + hits);
    }

    @Test
    void noKitFileOver500CodeLines() throws IOException {
        // Arrange
        List<Path> files = kitFiles();

        // Act
        List<String> oversized = new ArrayList<>();
        for (Path file : files) {
            int count = codeLines(readSource(file));
            if (count > MAX_CODE_LINES) {
                oversized.add(file.getFileName() + " has " + count + " code lines (limit "
                        + MAX_CODE_LINES + "): split it by responsibility into smaller files");
            }
        }

        // Assert
        assertFalse(files.isEmpty(), "No kit file was scanned");
        assertTrue(oversized.isEmpty(), "Kit files over the code-line limit: " + oversized);
    }

    /** Counts code lines the way the {@code codeSize} task does. */
    private static int codeLines(String text) {
        String withoutBlocks = BLOCK_COMMENT.matcher(text).replaceAll("");
        int count = 0;
        for (String line : withoutBlocks.split("\n", -1)) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("//")) {
                count++;
            }
        }
        return count;
    }

    private static Pattern importOf(String packagePrefix) {
        return Pattern.compile(
                "^\\s*import\\s+(?:static\\s+)?" + packagePrefix, Pattern.MULTILINE);
    }

    /**
     * Lists the files of the validation kit group and fails when the set is empty or misses an
     * expected file.
     */
    private static List<Path> kitFiles() throws IOException {
        List<Path> selected = javaFilesUnder(kitGroup(KIT_GROUP));
        int validatorFiles = 0;
        for (Path file : selected) {
            if (file.getFileName().toString().startsWith(VALIDATOR_PREFIX)) {
                validatorFiles++;
            }
        }
        List<String> names = namesOf(selected);
        assertFalse(selected.isEmpty(), "No validation kit file found in " + kitGroup(KIT_GROUP));
        assertTrue(names.containsAll(EXPECTED_KIT_FILES),
                "Kit files " + names + " miss one of " + EXPECTED_KIT_FILES);
        assertTrue(validatorFiles >= MIN_VALIDATOR_FILES,
                "Only " + validatorFiles + " Validator* kit files found");
        return selected;
    }

    /** Lists the test files of the group and fails when the named test file is missing. */
    private static List<Path> kitTestFiles() throws IOException {
        List<Path> tests = javaFilesIn(SourceFiles.sourceRoot().resolve(KIT_TEST_DIR));
        assertTrue(namesOf(tests).contains(KIT_TEST_FILE),
                "Kit test folder " + KIT_TEST_DIR + " misses " + KIT_TEST_FILE);
        return tests;
    }
}

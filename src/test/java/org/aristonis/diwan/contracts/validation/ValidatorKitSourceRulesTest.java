// --- about start ---
// desc: Text scans of the validator kit sources: no root test class or test framework, ordered
// data only, package-private sample rules, no global state, no file over 500 code lines.
// outline: ValidatorKitSourceRulesTest, kitFiles
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.aristonis.diwan.contracts.config.KitSources.findHits;
import static org.aristonis.diwan.contracts.config.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.config.KitSources.readSource;
import static org.aristonis.diwan.contracts.config.KitSources.stripComments;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the sources of the validator kit as text, so a root test class, a test framework, an
 * unordered collection or a global-state change in the kit fails the build. Comments are removed
 * before each scan, so documentation may name a banned call.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ValidatorKitSourceRulesTest {

    private static final String KIT_DIR =
            "testing/src/main/java/org/aristonis/diwan/contracts/testing";
    private static final String VALIDATOR_PREFIX = "Validator";
    private static final String RULES_FILE = "ValidatorRules.java";
    private static final int MIN_VALIDATOR_FILES = 10;
    private static final int MAX_CODE_LINES = 500;

    private static final List<String> NAMED_KIT_FILES =
            Arrays.asList("ResultCall.java", "ReadOnlyProbe.java", "KitTrace.java");

    private static final List<String> EXPECTED_KIT_FILES = Arrays.asList(
            "ValidatorContract.java", "ValidatorChecks.java", "ValidatorRules.java",
            "ResultCall.java", "ReadOnlyProbe.java", "KitTrace.java");

    private static final List<String> REQUIRED_SAMPLE_RULES = Arrays.asList(
            "Counting", "Failing", "KitFault", "KitError", "Throwing", "ReentryProbe");

    private static final Pattern NESTED_TYPE = Pattern.compile(
            "^\\s+(?:(?:public|protected|private|static|final|abstract)\\s+)*"
                    + "(?:class|interface|enum)\\s+(\\w+)", Pattern.MULTILINE);
    private static final Pattern BLOCK_COMMENT =
            Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    private static final String ROOT_TEST_DIR =
            "src/test/java/org/aristonis/diwan/contracts/validation";

    @Test
    void kitImportsNoRootTestClass() throws IOException {
        // Arrange
        List<Path> files = kitFiles();
        // The contract and the root tests share the package name, so the ban lists the root
        // test classes by name instead of the whole package.
        List<Pattern> rootTests = new ArrayList<>();
        for (Path test : javaFilesIn(Paths.get(ROOT_TEST_DIR))) {
            String name = test.getFileName().toString().replace(".java", "");
            rootTests.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.validation\\." + name
                    + "\\b"));
        }
        assertFalse(rootTests.isEmpty(), "no root test class found under " + ROOT_TEST_DIR);
        rootTests.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.config\\.Kit"));

        // Act
        List<String> hits = findHits(files, rootTests);

        // Assert
        assertTrue(hits.isEmpty(), "Root test class imported by the validator kit: " + hits);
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
        assertTrue(hits.isEmpty(), "Test framework imported by the validator kit: " + hits);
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
        assertTrue(hits.isEmpty(), "Unordered collection in the validator kit: " + hits);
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
        assertTrue(hits.isEmpty(), "Global state or thread in the validator kit: " + hits);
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
        return Pattern.compile("^\\s*import\\s+(?:static\\s+)?" + packagePrefix, Pattern.MULTILINE);
    }

    /** Lists the validator kit files and fails when the set is empty or misses an expected file. */
    private static List<Path> kitFiles() throws IOException {
        List<Path> selected = new ArrayList<>();
        int validatorFiles = 0;
        for (Path file : javaFilesIn(Paths.get(KIT_DIR))) {
            String name = file.getFileName().toString();
            if (name.startsWith(VALIDATOR_PREFIX)) {
                selected.add(file);
                validatorFiles++;
            } else if (NAMED_KIT_FILES.contains(name)) {
                selected.add(file);
            }
        }
        List<String> names = new ArrayList<>();
        for (Path file : selected) {
            names.add(file.getFileName().toString());
        }
        assertFalse(selected.isEmpty(), "No validator kit file found in " + KIT_DIR);
        assertTrue(names.containsAll(EXPECTED_KIT_FILES),
                "Kit files " + names + " miss one of " + EXPECTED_KIT_FILES);
        assertTrue(validatorFiles >= MIN_VALIDATOR_FILES,
                "Only " + validatorFiles + " Validator* kit files found");
        return selected;
    }
}

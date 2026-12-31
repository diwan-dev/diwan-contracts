// --- about start ---
// desc: Text scans of the console kit group folder: no clock or sleep, ordered data only, no
// record or sealed type, no reflection, no global change such as Locale.setDefault, threads only
// through the shared runner, no test framework, package-private nested types, no file over 500
// code lines, and no ConsoleKernel implementation in the kit. A second half feeds each banned
// pattern to the scan helpers to prove they report it.
// outline: KernelKitSourceRulesTest, kernelFiles, allKitFiles, scan, codeLines, lineOf
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import static org.aristonis.diwan.contracts.internal.KitSources.REFLECTION_PATTERNS;
import static org.aristonis.diwan.contracts.internal.KitSources.SUPERTYPE_HEADER;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.internal.KitSources.javaFilesUnder;
import static org.aristonis.diwan.contracts.internal.KitSources.kitGroup;
import static org.aristonis.diwan.contracts.internal.KitSources.namesOf;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.aristonis.diwan.contracts.internal.KitSources.stripComments;
import static org.aristonis.diwan.contracts.internal.SourceFiles.sourceRoot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the sources of the console kernel kit as text, so a clock, an unordered collection, a
 * reflection call, a global change, a stray thread, a test framework or a kernel implementation
 * in the kit fails the build. Comments are removed before each scan, so documentation may name a
 * banned call. Failure messages list the file and line of each hit and the rule that matched.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class KernelKitSourceRulesTest {

    private static final String KIT_GROUP = "console";
    private static final String BUILD_FILE = "testing/build.gradle.kts";
    private static final String ROOT_TEST_DIR =
            "testing/src/test/java/org/aristonis/diwan/contracts/testing/console";
    private static final String OWN_TEST_FILE = "KernelKitSourceRulesTest.java";
    private static final String KERNEL_PREFIX = "Kernel";
    private static final String COMMAND_FILE = "KitCommand.java";
    private static final String JAVA_SUFFIX = ".java";
    private static final int MIN_KERNEL_FILES = 20;
    private static final int MAX_CODE_LINES = 500;

    private static final List<String> EXPECTED_KERNEL_FILES = Arrays.asList(
            "KernelContract.java", "KernelFixture.java", "KernelFixtureImpl.java",
            "KernelScene.java", "KernelThreads.java", "KernelLocaleChecks.java",
            "KernelDepthChecks.java", "KernelBootstrapChecks.java", COMMAND_FILE);

    private static final List<Pattern> TIMING = Arrays.asList(
            Pattern.compile("\\bsleep\\s*\\("),
            Pattern.compile("\\bnanoTime\\b"),
            Pattern.compile("\\bcurrentTimeMillis\\b"));

    private static final List<Pattern> UNORDERED = Arrays.asList(
            Pattern.compile("\\bSet\\.of\\s*\\("),
            Pattern.compile("\\bMap\\.of\\s*\\("),
            Pattern.compile("\\bList\\.of\\s*\\("),
            Pattern.compile("\\bHash(?:Map|Set)\\b"));

    private static final List<Pattern> RECORD_OR_SEALED = Arrays.asList(
            Pattern.compile("\\brecord\\s+[A-Z]\\w*\\s*[(<]"),
            Pattern.compile("\\bsealed\\s+(?:class|interface)\\b"),
            Pattern.compile("\\bnon-sealed\\b"),
            Pattern.compile("\\bpermits\\s+[A-Z]"));

    private static final List<Pattern> GLOBAL_CHANGE = Arrays.asList(
            Pattern.compile("\\bLocale\\.setDefault\\b"),
            Pattern.compile("\\bTimeZone\\.setDefault\\b"),
            Pattern.compile("\\bSystem\\.(?:setProperty|setProperties|clearProperty)\\b"),
            Pattern.compile("\\bSystem\\.(?:setOut|setErr|setIn)\\b"));

    private static final List<Pattern> THREAD_START = Arrays.asList(
            Pattern.compile("\\bnew\\s+Thread\\b"),
            Pattern.compile("\\bExecutors?\\b"));

    private static final List<Pattern> TEST_FRAMEWORK = Arrays.asList(
            importOf("org\\.junit"), importOf("org\\.testng"),
            importOf("io\\.kotest"), importOf("org\\.assertj"));

    private static final List<Pattern> KERNEL_IMPLEMENTATION = Arrays.asList(
            Pattern.compile(SUPERTYPE_HEADER + "ConsoleKernel\\b"),
            Pattern.compile("\\bnew\\s+ConsoleKernel\\s*(?:<[^>]*>)?\\s*\\("));

    private static final Pattern NESTED_TYPE = Pattern.compile(
            "^[ \\t]+(?:(?:public|protected|private|static|final|abstract)\\s+)*"
                    + "(?:class|interface|enum)\\s+(\\w+)", Pattern.MULTILINE);
    private static final Pattern BLOCK_COMMENT =
            Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern FRAMEWORK_BUILD_LINE = Pattern.compile(
            "(?i)junit|testng|assertj|mockito|kotest");

    @Test
    void scannedFileSetIsNotEmptyAndHoldsTheExpectedFiles() throws IOException {
        // Arrange
        List<String> expected = EXPECTED_KERNEL_FILES;

        // Act
        List<String> kernelNames = namesOf(kernelFiles());
        List<String> allNames = namesOf(allKitFiles());

        // Assert
        assertTrue(kernelNames.containsAll(expected),
                "Kernel kit files " + kernelNames + " miss one of " + expected);
        assertTrue(kernelNames.size() >= MIN_KERNEL_FILES,
                "Only " + kernelNames.size() + " kernel kit files found");
        assertTrue(allNames.containsAll(kernelNames), "Kernel files are not in the kit folder");
    }

    @Test
    void kernelFilesUseNoSleepAndNoClock() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> hits = scan(files, TIMING);

        // Assert
        assertTrue(hits.isEmpty(), "Sleep or clock in the kernel kit: " + hits);
    }

    @Test
    void kernelFilesKeepOrderedDataOnly() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> hits = scan(files, UNORDERED);

        // Assert
        assertTrue(hits.isEmpty(), "Unordered or Java 9 collection in the kernel kit: " + hits);
    }

    @Test
    void kernelFilesDeclareNoRecordAndNoSealedType() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> hits = scan(files, RECORD_OR_SEALED);

        // Assert
        assertTrue(hits.isEmpty(), "Record or sealed type in the kernel kit: " + hits);
    }

    @Test
    void kernelFilesUseNoReflectionAndNoDiscovery() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> hits = scan(files, REFLECTION_PATTERNS);

        // Assert
        assertTrue(hits.isEmpty(), "Reflection or discovery in the kernel kit: " + hits);
    }

    @Test
    void noConsoleKitFileChangesGlobalState() throws IOException {
        // Arrange
        List<Path> files = allKitFiles();

        // Act
        List<String> hits = scan(files, GLOBAL_CHANGE);

        // Assert
        assertTrue(namesOf(files).contains(COMMAND_FILE), "Missing kit file " + COMMAND_FILE);
        assertTrue(hits.isEmpty(), "Global state change (Locale.setDefault and the like) in the"
                + " console kit: " + hits);
    }

    @Test
    void kernelFilesStartNoThreadOfTheirOwn() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> hits = scan(files, THREAD_START);

        // Assert
        assertTrue(hits.isEmpty(), "Thread started outside ConcurrentRun: " + hits);
    }

    @Test
    void kernelFilesImportNoTestFrameworkAndNoRootTestClass() throws IOException {
        // Arrange
        List<Pattern> banned = new ArrayList<>(TEST_FRAMEWORK);
        List<Path> tests = javaFilesIn(sourceRoot().resolve(ROOT_TEST_DIR));
        for (Path test : tests) {
            String name = test.getFileName().toString().replace(JAVA_SUFFIX, "");
            banned.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.testing\\.console\\."
                    + name + "\\b"));
        }
        banned.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.internal\\.Kit"));
        banned.add(importOf("org\\.aristonis\\.diwan\\.contracts\\.internal\\.SourceFiles"));

        // Act
        List<String> hits = scan(kernelFiles(), banned);

        // Assert
        assertTrue(namesOf(tests).contains(OWN_TEST_FILE), "Missing test file " + OWN_TEST_FILE);
        assertTrue(banned.size() > TEST_FRAMEWORK.size() + 2, "No root test class was listed");
        assertTrue(hits.isEmpty(), "Test framework or root test class in the kit: " + hits);
    }

    @Test
    void kitBuildFileListsNoTestFramework() throws IOException {
        // Arrange
        Path build = sourceRoot().resolve(BUILD_FILE);

        // Act
        List<String> hits = buildHits(readSource(build));

        // Assert
        assertTrue(Files.isRegularFile(build), "Missing build file " + BUILD_FILE);
        assertTrue(hits.isEmpty(), "Test framework in " + BUILD_FILE + ": " + hits);
    }

    @Test
    void everyNestedTypeIsPackagePrivateOrPrivate() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

        // Act
        List<String> exposed = new ArrayList<>();
        for (Path file : files) {
            exposed.addAll(exposedNested(file.getFileName().toString(), readSource(file)));
        }

        // Assert
        assertTrue(exposed.isEmpty(), "Nested types must be package-private or private (drop"
                + " the public or protected modifier): " + exposed);
    }

    @Test
    void noKernelFileHasMoreThan500CodeLines() throws IOException {
        // Arrange
        List<Path> files = kernelFiles();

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

    @Test
    void noKitClassImplementsConsoleKernel() throws IOException {
        // Arrange
        List<Path> files = allKitFiles();

        // Act
        List<String> hits = scan(files, KERNEL_IMPLEMENTATION);

        // Assert
        assertTrue(namesOf(files).contains(COMMAND_FILE), "Missing kit file " + COMMAND_FILE);
        assertTrue(hits.isEmpty(), "A kit class implements ConsoleKernel: " + hits);
    }

    @Test
    void scanReportsEachBannedPatternWithItsLine() {
        // Arrange
        String[] samples = {
            "int a;\nlong t = System.nanoTime();", "Thread.sleep(5);",
            "long t = System.currentTimeMillis();", "var s = Set.of(1);", "var m = Map.of();",
            "var l = List.of(1);", "Map<String, String> m = new HashMap<>();",
            "Set<String> s = new HashSet<>();", "record Pair(int a, int b) {}",
            "sealed interface Shape {}", "import java.lang.reflect.Method;",
            "Class.forName(\"x\");", "ServiceLoader.load(X.class);",
            "Locale.setDefault(Locale.ROOT);", "TimeZone.setDefault(null);",
            "System.setProperty(\"a\", \"b\");", "System.setOut(null);",
            "System.setErr(null);", "Thread t = new Thread(task);",
            "Executors.newFixedThreadPool(2);", "import org.junit.jupiter.api.Test;",
            "final class K implements ConsoleKernel {", "ConsoleKernel k = new ConsoleKernel() {"
        };
        List<List<Pattern>> groups = Arrays.asList(TIMING, UNORDERED, RECORD_OR_SEALED,
                REFLECTION_PATTERNS, GLOBAL_CHANGE, THREAD_START, TEST_FRAMEWORK, KERNEL_IMPLEMENTATION);

        // Act
        List<String> missed = new ArrayList<>();
        for (String sample : samples) {
            boolean found = false;
            for (List<Pattern> group : groups) {
                found = found || !hitsIn("Sample.java", sample, group).isEmpty();
            }
            if (!found) {
                missed.add(sample);
            }
        }

        // Assert
        assertTrue(missed.isEmpty(), "Banned samples the scan did not report: " + missed);
        assertEquals(Arrays.asList("Sample.java:2 matches " + TIMING.get(1).pattern()),
                hitsIn("Sample.java", samples[0], TIMING));
    }

    @Test
    void scanIgnoresCommentsAndAllowedForms() {
        // Arrange
        String source = "// Thread.sleep(5); List.of(1)\n/* nanoTime\n Locale.setDefault */\n"
                + "Function<KernelFixture, ? extends ConsoleKernel> factory;\n"
                + "private static final class Probe {}\n";

        // Act
        List<String> hits = new ArrayList<>();
        for (List<Pattern> group : Arrays.asList(TIMING, UNORDERED, GLOBAL_CHANGE,
                KERNEL_IMPLEMENTATION)) {
            hits.addAll(hitsIn("Sample.java", source, group));
        }
        List<String> exposed = exposedNested("Sample.java", source);

        // Assert
        assertTrue(hits.isEmpty(), "Comment or allowed form reported: " + hits);
        assertTrue(exposed.isEmpty(), "Private nested type reported: " + exposed);
    }

    @Test
    void nestedAndSizeAndBuildHelpersReportTheirBanned() {
        // Arrange
        String exposedSource = "class A {\n    public static final class B {}\n}\n";
        StringBuilder big = new StringBuilder();
        for (int i = 0; i <= MAX_CODE_LINES; i++) {
            big.append("int v").append(i).append(";\n");
        }
        String build = "dependencies {\n    api(project(\":\"))\n"
                + "    testImplementation(\"org.junit:junit\")\n}\n";

        // Act
        List<String> exposed = exposedNested("Sample.java", exposedSource);
        int count = codeLines(big.toString());
        List<String> buildHits = buildHits(build);

        // Assert
        assertEquals(1, exposed.size(), "Public nested type not reported");
        assertTrue(count > MAX_CODE_LINES, "Oversized source not counted: " + count);
        assertEquals(1, buildHits.size(), "Test framework build line not reported");
        assertTrue(buildHits.get(0).startsWith("line 3"), "Wrong build line: " + buildHits);
    }

    private static List<String> buildHits(String build) {
        List<String> hits = new ArrayList<>();
        String[] lines = build.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].trim().startsWith("//")
                    && FRAMEWORK_BUILD_LINE.matcher(lines[i]).find()) {
                hits.add("line " + (i + 1) + " names a test framework");
            }
        }
        return hits;
    }

    private static List<String> exposedNested(String name, String source) {
        String text = stripComments(source);
        List<String> exposed = new ArrayList<>();
        Matcher matcher = NESTED_TYPE.matcher(text);
        while (matcher.find()) {
            if (matcher.group().matches("(?s).*\\b(public|protected)\\b.*")) {
                exposed.add(name + ":" + lineOf(text, matcher.start(1)));
            }
        }
        return exposed;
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

    private static List<String> scan(List<Path> files, List<Pattern> patterns)
            throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path file : files) {
            hits.addAll(hitsIn(file.getFileName().toString(), readSource(file), patterns));
        }
        return hits;
    }

    /** Lists each hit as file:line plus the pattern, scanning the text without comments. */
    private static List<String> hitsIn(String name, String source, List<Pattern> patterns) {
        String text = stripComments(source);
        List<String> hits = new ArrayList<>();
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(text);
            while (matcher.find()) {
                hits.add(name + ":" + lineOf(text, matcher.start()) + " matches "
                        + pattern.pattern());
            }
        }
        return hits;
    }

    private static int lineOf(String text, int index) {
        int line = 1;
        for (int i = 0; i < index; i++) {
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }

    private static Pattern importOf(String packagePrefix) {
        return Pattern.compile("^\\s*import\\s+(?:static\\s+)?" + packagePrefix,
                Pattern.MULTILINE);
    }

    /** Lists every file of the console kit group folder, sub-folders included. */
    private static List<Path> allKitFiles() throws IOException {
        return javaFilesUnder(kitGroup(KIT_GROUP));
    }

    /** Lists the kernel kit files: names starting Kernel, plus the command file. */
    private static List<Path> kernelFiles() throws IOException {
        List<Path> selected = new ArrayList<>();
        for (Path file : allKitFiles()) {
            String name = file.getFileName().toString();
            if (name.startsWith(KERNEL_PREFIX) || name.equals(COMMAND_FILE)) {
                selected.add(file);
            }
        }
        assertFalse(selected.isEmpty(),
                "No kernel kit file found in the " + KIT_GROUP + " kit group");
        return selected;
    }
}

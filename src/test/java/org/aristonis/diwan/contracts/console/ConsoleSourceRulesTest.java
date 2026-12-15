// --- about start ---
// desc: Text scans of the console main folder: two files only, no record or sealed type, no
// reflection or discovery, no implementation of ConsoleKernel, imports limited to PrintWriter and
// List, no exception class and no unfinished-work wording.
// outline: ConsoleSourceRulesTest, consoleFiles, mainTreeFiles, importsOf, namesOf
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.aristonis.diwan.contracts.config.KitSources.findHits;
import static org.aristonis.diwan.contracts.config.KitSources.javaFilesIn;
import static org.aristonis.diwan.contracts.config.KitSources.readSource;
import static org.aristonis.diwan.contracts.config.KitSources.stripComments;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Scans the console main sources as text, so a record or sealed type, a reflection or discovery
 * call, an implementation of the kernel, a foreign import, an exception class or unfinished-work
 * wording in the console package fails the build. Comments are removed before each code scan, so
 * documentation may use the plain words that the patterns ban as code.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ConsoleSourceRulesTest {

    private static final String MAIN_ROOT = "src/main/java/org/aristonis/diwan/contracts";
    private static final String CONSOLE_DIR = MAIN_ROOT + "/console";
    private static final String KERNEL_FILE = "ConsoleKernel.java";
    private static final String PACKAGE_FILE = "package-info.java";
    private static final List<String> EXPECTED_FILES = Arrays.asList(KERNEL_FILE, PACKAGE_FILE);
    private static final List<String> ALLOWED_IMPORTS =
            Arrays.asList("java.io.PrintWriter", "java.util.List");
    private static final Pattern IMPORT_LINE =
            Pattern.compile("^import\\s+(?:static\\s+)?([^;\\s]+)\\s*;", Pattern.MULTILINE);

    private static final Pattern RECORD_DECLARATION =
            Pattern.compile("\\brecord\\s+\\w+\\s*[(<]");
    private static final Pattern SEALED_MODIFIER =
            Pattern.compile("\\b(?:sealed|non-sealed)\\s+(?:class|interface|abstract)\\b");
    private static final Pattern PERMITS_CLAUSE = Pattern.compile("\\bpermits\\s+\\w+");
    private static final Pattern REFLECT_USE =
            Pattern.compile("\\bjava\\.lang\\.reflect\\b");
    private static final Pattern CLASS_FOR_NAME = Pattern.compile("\\bClass\\s*\\.\\s*forName\\b");
    private static final Pattern SERVICE_LOADER = Pattern.compile("\\bServiceLoader\\b");
    private static final Pattern ANNOTATION_USE =
            Pattern.compile("(?m)^\\s*@(?!interface\\b)[A-Za-z_][\\w.]*");
    private static final Pattern ANNOTATION_DECLARATION = Pattern.compile("@interface\\b");
    private static final Pattern KERNEL_IMPLEMENTATION = Pattern.compile(
            "\\b(?:class|enum|record)\\s+\\w+[^{;]*\\bimplements\\s+[^{;]*\\bConsoleKernel\\b");
    private static final Pattern EXCEPTION_CLASS = Pattern.compile(
            "\\bclass\\s+\\w*(?:Exception|Error|Throwable)\\b"
                    + "|\\bclass\\s+\\w+\\s+extends\\s+\\w*(?:Exception|Error|Throwable)\\b");
    private static final Pattern UNFINISHED_WORDING = Pattern.compile(
            "\\b(?:TODO|FIXME|XXX|TBD)\\b|placeholder|not implemented yet",
            Pattern.CASE_INSENSITIVE);

    private static final String BAD_SAMPLE = String.join("\n",
            "package sample;",
            "",
            "import java.lang.reflect.Method;",
            "",
            "public record Point(int x, int y) {}",
            "",
            "final class Kernel implements ConsoleKernel {",
            "}",
            "");

    @Test
    void consoleFolderHoldsExactlyTheKernelAndThePackageInfo() throws IOException {
        // Arrange
        Path folder = Paths.get(CONSOLE_DIR);

        // Act
        List<String> names = namesOf(consoleFiles(folder));

        // Assert
        assertEquals(EXPECTED_FILES, names, "Console folder files");
    }

    @Test
    void consoleSourcesDeclareNoRecordAndNoSealedType() throws IOException {
        // Arrange
        List<Path> files = consoleFiles(Paths.get(CONSOLE_DIR));
        List<Pattern> patterns =
                Arrays.asList(RECORD_DECLARATION, SEALED_MODIFIER, PERMITS_CLAUSE);

        // Act
        List<String> hits = findHits(files, patterns);

        // Assert
        assertTrue(hits.isEmpty(), "Record or sealed type in the console folder: " + hits);
    }

    @Test
    void consoleSourcesUseNoReflectionNoDiscoveryAndNoAnnotation() throws IOException {
        // Arrange
        List<Path> files = consoleFiles(Paths.get(CONSOLE_DIR));
        List<Pattern> patterns = Arrays.asList(
                REFLECT_USE, CLASS_FOR_NAME, SERVICE_LOADER, ANNOTATION_USE,
                ANNOTATION_DECLARATION);

        // Act
        List<String> hits = findHits(files, patterns);

        // Assert
        assertTrue(hits.isEmpty(), "Reflection, discovery or annotation use: " + hits);
    }

    @Test
    void noMainSourceFileImplementsTheKernel() throws IOException {
        // Arrange
        List<Path> files = mainTreeFiles();

        // Act
        List<String> hits = findHits(files, Arrays.asList(KERNEL_IMPLEMENTATION));

        // Assert
        assertTrue(namesOf(files).contains(KERNEL_FILE), "The scan did not reach the kernel");
        assertTrue(hits.isEmpty(), "A main file implements ConsoleKernel: " + hits);
    }

    @Test
    void kernelImportsOnlyPrintWriterAndList() throws IOException {
        // Arrange
        Path kernel = Paths.get(CONSOLE_DIR, KERNEL_FILE);

        // Act
        List<String> imports = importsOf(kernel);

        // Assert
        assertFalse(imports.isEmpty(), "No import was found in " + KERNEL_FILE);
        List<String> sorted = new ArrayList<>(imports);
        Collections.sort(sorted);
        assertEquals(ALLOWED_IMPORTS, sorted, "Imports of " + KERNEL_FILE);
    }

    @Test
    void consoleFolderDeclaresNoExceptionClass() throws IOException {
        // Arrange
        List<Path> files = consoleFiles(Paths.get(CONSOLE_DIR));

        // Act
        List<String> hits = findHits(files, Arrays.asList(EXCEPTION_CLASS));

        // Assert
        assertTrue(hits.isEmpty(), "Exception class in the console folder: " + hits);
    }

    @Test
    void consoleSourcesCarryNoUnfinishedWorkWording() throws IOException {
        // Arrange
        List<Path> files = consoleFiles(Paths.get(CONSOLE_DIR));
        List<String> hits = new ArrayList<>();

        // Act
        for (Path file : files) {
            Matcher matcher = UNFINISHED_WORDING.matcher(readSource(file));
            if (matcher.find()) {
                hits.add(file.getFileName() + " has " + matcher.group());
            }
        }

        // Assert
        assertFalse(files.isEmpty(), "No console file was scanned");
        assertTrue(hits.isEmpty(), "Unfinished-work wording in the console folder: " + hits);
    }

    @Test
    void hitFinderFindsARecordAKernelImplementationAndAReflectImport() throws IOException {
        // Arrange
        Path sample = Files.createTempFile("ConsoleSample", ".java");
        try {
            Files.write(sample, BAD_SAMPLE.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            // Act
            List<String> records = findHits(Arrays.asList(sample),
                    Arrays.asList(RECORD_DECLARATION));
            List<String> implementations = findHits(Arrays.asList(sample),
                    Arrays.asList(KERNEL_IMPLEMENTATION));
            List<String> reflect = findHits(Arrays.asList(sample),
                    Arrays.asList(REFLECT_USE));

            // Assert
            assertEquals(1, records.size(), "Record declaration not found: " + records);
            assertEquals(1, implementations.size(),
                    "ConsoleKernel implementation not found: " + implementations);
            assertEquals(1, reflect.size(), "java.lang.reflect import not found: " + reflect);
        } finally {
            Files.deleteIfExists(sample);
        }
    }

    /** Lists the files of the console folder; fails when it finds none. */
    private static List<Path> consoleFiles(Path folder) throws IOException {
        List<Path> files = javaFilesIn(folder);
        assertFalse(files.isEmpty(), "No console main file found in " + folder);
        return files;
    }

    /** Lists the Java files of the main source folder and of each package folder below it. */
    private static List<Path> mainTreeFiles() throws IOException {
        Path root = Paths.get(MAIN_ROOT);
        List<Path> folders = new ArrayList<>();
        folders.add(root);
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, Files::isDirectory)) {
            for (Path folder : stream) {
                folders.add(folder);
            }
        }
        Collections.sort(folders);
        List<Path> files = new ArrayList<>();
        for (Path folder : folders) {
            files.addAll(javaFilesIn(folder));
        }
        assertFalse(files.isEmpty(), "No contracts main file found in " + MAIN_ROOT);
        return files;
    }

    private static List<String> importsOf(Path file) throws IOException {
        Matcher matcher = IMPORT_LINE.matcher(stripComments(readSource(file)));
        List<String> imports = new ArrayList<>();
        while (matcher.find()) {
            imports.add(matcher.group(1));
        }
        return imports;
    }

    private static List<String> namesOf(List<Path> files) {
        List<String> names = new ArrayList<>();
        for (Path file : files) {
            names.add(file.getFileName().toString());
        }
        return names;
    }
}

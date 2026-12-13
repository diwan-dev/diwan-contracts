// --- about start ---
// desc: Checks that each public validation and support type declares a Thread safety paragraph
// in its type-level Javadoc, found by scanning the source folders, not by a fixed list.
// outline: ThreadSafetyStatementTest, typeJavadocHasThreadSafetyParagraph,
// scanFindsTheKnownPublicTypes, publicTypes, sourceRoot, sourceFile, typeJavadoc,
// typeSimpleName
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ThreadSafetyStatementTest {

    private static final String SOURCE_DIR = "src/main/java/org/aristonis/diwan/contracts/";
    private static final String ROOT_PROPERTY = "diwan.sourceRoot";
    private static final List<String> SCANNED_PACKAGES = List.of("validation", "support");
    private static final String JAVA_SUFFIX = ".java";
    private static final String JAVADOC_START = "/**";
    private static final String JAVADOC_END = "*/";
    private static final Pattern THREAD_SAFETY_LINE =
            Pattern.compile("^\\s*\\*\\s*(<p>\\s*)?Thread safety:", Pattern.MULTILINE);
    private static final Pattern TYPE_DECLARATION = Pattern.compile(
            "^public (?:[a-z]+ )*(?:class|interface|enum|@interface) ", Pattern.MULTILINE);

    @ParameterizedTest
    @MethodSource("publicTypes")
    void typeJavadocHasThreadSafetyParagraph(String relativeName) throws IOException {
        // Arrange
        Path source = sourceFile(relativeName);
        String text = Files.readString(source, StandardCharsets.UTF_8);

        // Act
        String javadoc = typeJavadoc(text);

        // Assert
        assertTrue(
                THREAD_SAFETY_LINE.matcher(javadoc).find(),
                "type " + typeSimpleName(relativeName)
                        + " lacks a Thread safety paragraph in its type Javadoc (" + source + ")");
    }

    @Test
    void scanFindsTheKnownPublicTypes() throws IOException {
        // Arrange
        Set<String> expected = Set.of("validation/Validator", "support/MessageBag");

        // Act
        Set<String> found = publicTypes().collect(Collectors.toSet());

        // Assert
        assertTrue(found.containsAll(expected), "scan found only " + found);
    }

    /**
     * Lists the public top-level types of the validation and support packages.
     *
     * @return the types as package-relative names without the suffix, never null
     * @throws IOException when a package folder cannot be read
     */
    static Stream<String> publicTypes() throws IOException {
        List<String> names = new ArrayList<>();
        for (String packageName : SCANNED_PACKAGES) {
            Path folder = sourceRoot().resolve(SOURCE_DIR + packageName);
            try (Stream<Path> files = Files.list(folder)) {
                for (Path file : (Iterable<Path>) files.sorted()::iterator) {
                    String name = file.getFileName().toString();
                    if (!name.endsWith(JAVA_SUFFIX) || name.equals("package-info.java")) {
                        continue;
                    }
                    String simple = name.substring(0, name.length() - JAVA_SUFFIX.length());
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    if (TYPE_DECLARATION.matcher(text).find()) {
                        names.add(packageName + "/" + simple);
                    }
                }
            }
        }
        return names.stream();
    }

    private static Path sourceRoot() {
        String property = System.getProperty(ROOT_PROPERTY);
        if (property != null && !property.isEmpty()) {
            return Path.of(property);
        }
        Path current = Path.of("").toAbsolutePath();
        while (current != null) {
            if (Files.isDirectory(current.resolve(SOURCE_DIR))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "no folder holding " + SOURCE_DIR + " above the working folder");
    }

    private static Path sourceFile(String relativeName) {
        Path root = sourceRoot();
        Path source = root.resolve(SOURCE_DIR + relativeName + JAVA_SUFFIX);
        assertTrue(
                Files.isRegularFile(source),
                "missing source file " + source + " (looked in root " + root + ")");
        return source;
    }

    /**
     * Returns the Javadoc block directly above the top-level public declaration.
     *
     * @param text the full source text of the file, never null
     * @return the Javadoc block text, or an empty string when none precedes the declaration,
     *     never null
     */
    private static String typeJavadoc(String text) {
        Matcher declaration = TYPE_DECLARATION.matcher(text);
        if (!declaration.find()) {
            return "";
        }
        String beforeType = text.substring(0, declaration.start());
        int blockEnd = beforeType.lastIndexOf(JAVADOC_END);
        if (blockEnd < 0) {
            return "";
        }
        int blockStart = beforeType.lastIndexOf(JAVADOC_START, blockEnd);
        if (blockStart < 0) {
            return "";
        }
        return beforeType.substring(blockStart, blockEnd + JAVADOC_END.length());
    }

    private static String typeSimpleName(String relativeName) {
        return relativeName.substring(relativeName.lastIndexOf('/') + 1);
    }
}

// --- about start ---
// desc: Checks that each public validation and support type declares a Thread safety paragraph
// in its type-level Javadoc, found by scanning the source folders, not by a fixed list.
// outline: ThreadSafetyStatementTest, typeJavadocHasThreadSafetyParagraph,
// scanFindsTheKnownPublicTypes, publicTypes, typeSimpleName
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.aristonis.diwan.contracts.validation.SourceFiles.JAVA_SUFFIX;
import static org.aristonis.diwan.contracts.validation.SourceFiles.SOURCE_DIR;
import static org.aristonis.diwan.contracts.validation.SourceFiles.TYPE_DECLARATION;
import static org.aristonis.diwan.contracts.validation.SourceFiles.sourceFile;
import static org.aristonis.diwan.contracts.validation.SourceFiles.sourceRoot;
import static org.aristonis.diwan.contracts.validation.SourceFiles.typeJavadoc;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ThreadSafetyStatementTest {

    private static final List<String> SCANNED_PACKAGES = List.of("validation", "support");
    private static final Pattern THREAD_SAFETY_LINE =
            Pattern.compile("^\\s*\\*\\s*(<p>\\s*)?Thread safety:", Pattern.MULTILINE);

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

    private static String typeSimpleName(String relativeName) {
        return relativeName.substring(relativeName.lastIndexOf('/') + 1);
    }
}

// --- about start ---
// desc: Finds the main source folder and the source file of a named type, and reads the Javadoc
// block above its public declaration, for the source-scanning tests.
// outline: SourceFiles, sourceRoot, sourceFile, typeJavadoc, SOURCE_DIR, JAVA_SUFFIX,
// TYPE_DECLARATION
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Locates the main source files that the source-scanning tests read.
 *
 * <p>The class is a test helper. It holds no state and is never instantiated.
 */
public final class SourceFiles {

    static final String SOURCE_DIR = "src/main/java/org/aristonis/diwan/contracts/";
    static final String JAVA_SUFFIX = ".java";
    static final Pattern TYPE_DECLARATION = Pattern.compile(
            "^public (?:[a-z]+ )*(?:class|interface|enum|@interface) ", Pattern.MULTILINE);

    private static final String ROOT_PROPERTY = "diwan.sourceRoot";
    private static final String JAVADOC_START = "/**";
    private static final String JAVADOC_END = "*/";

    private SourceFiles() {
    }

    /**
     * Returns the folder that holds the main source folder of this project.
     *
     * @return the project folder as a path, never null
     * @throws IllegalStateException when no folder above the working folder holds the source
     *     folder and the root property is not set
     */
    public static Path sourceRoot() {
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

    /**
     * Returns the main source file of a type, given its package-relative name.
     *
     * @param relativeName the package and simple name, such as {@code validation/Validator}, never
     *     null
     * @return the path of the source file, never null
     * @throws AssertionError when the source file does not exist
     */
    public static Path sourceFile(String relativeName) {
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
    public static String typeJavadoc(String text) {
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
}

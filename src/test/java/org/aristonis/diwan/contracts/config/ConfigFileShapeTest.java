// --- about start ---
// desc: Pins the shape of ConfigFile: two abstract methods and nothing else, by compiling an
// implementation and by scanning the source text, plus Java 17 and no reflection in its class.
// outline: ConfigFileShapeTest, anImplementationNeedsOnlyKeyAndValues,
// theSourceHasNoDefaultNoStaticNoFieldAndNoThrows, theClassHasJava17MajorVersion,
// theClassReferencesNoReflection
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.aristonis.diwan.contracts.internal.KitSources.findHits;
import static org.aristonis.diwan.contracts.internal.KitSources.readSource;
import static org.aristonis.diwan.contracts.internal.KitSources.stripComments;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.aristonis.diwan.contracts.internal.ClassFiles;
import org.junit.jupiter.api.Test;

/**
 * Checks that {@link ConfigFile} stays an interface with exactly two abstract methods.
 *
 * <p>Thread safety: the class keeps no state, so its tests are independent.
 */
class ConfigFileShapeTest {

    private static final String SOURCE_FILE =
            "src/main/java/org/aristonis/diwan/contracts/config/ConfigFile.java";
    private static final List<String> CLASS_NAMES =
            List.of("org/aristonis/diwan/contracts/config/ConfigFile");
    private static final String PREFIX = "sample";
    private static final String MISSING_CLASS = "ConfigFile.class must be on the classpath";

    private static final Pattern DEFAULT_METHOD = Pattern.compile("\\bdefault\\b");
    private static final Pattern STATIC_MEMBER = Pattern.compile("\\bstatic\\b");
    private static final Pattern FIELD = Pattern.compile("=");
    private static final Pattern THROWS_CLAUSE = Pattern.compile("\\bthrows\\b");

    @Test
    void anImplementationNeedsOnlyKeyAndValues() {
        // Arrange
        Map<String, Object> tree = Map.of("port", 5432);
        ConfigFile file = new ConfigFile() {
            @Override
            public String key() {
                return PREFIX;
            }

            @Override
            public Map<String, Object> values(ConfigSource env) {
                return tree;
            }
        };

        // Act
        String key = file.key();
        Map<String, Object> values = file.values(null);

        // Assert
        assertEquals(PREFIX, key);
        assertSame(tree, values);
    }

    @Test
    void theSourceHasNoDefaultNoStaticNoFieldAndNoThrows() throws IOException {
        // Arrange
        Path file = Paths.get(SOURCE_FILE);
        String code = stripComments(readSource(file));
        assertTrue(code.contains("interface ConfigFile"), "The scan did not reach ConfigFile");
        List<Pattern> patterns =
                Arrays.asList(DEFAULT_METHOD, STATIC_MEMBER, FIELD, THROWS_CLAUSE);

        // Act
        List<String> hits = findHits(List.of(file), patterns);

        // Assert
        assertTrue(hits.isEmpty(), "ConfigFile has a forbidden member: " + hits);
    }

    @Test
    void theClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertJava17(found);
    }

    @Test
    void theClassReferencesNoReflection() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertNoReflection(found);
    }
}

// --- about start ---
// desc: Tests that every shipped stable kit check name is still listed by the kits, and that no
// stable name is missing from the pin file.
// outline: KitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class KitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/config/kit-check-names.txt";
    private static final String COMMENT_PREFIX = "#";
    private static final String GRAMMAR_PREFIX = "source.grammar.";

    @Test
    void sourceKitStillHoldsEveryPinnedSourceName() throws IOException {
        // Arrange
        Set<String> names =
                stableNames(new ConfigSourceContract(InMemoryConfigSource::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix("source.");
        missing.removeAll(names);

        // Assert
        assertTrue(missing.isEmpty(),
                "a shipped source kit check name is gone or renamed: " + missing);
    }

    @Test
    void repositoryKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names = stableNames(
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix("repository.");
        missing.removeAll(names);

        // Assert
        assertTrue(missing.isEmpty(), "a shipped repository kit check name is gone: " + missing);
    }

    @Test
    void everyStableSourceNameIsPinned() throws IOException {
        // Arrange
        Set<String> names =
                stableNames(new ConfigSourceContract(InMemoryConfigSource::new).checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void everyStableRepositoryNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void pinFileIsNotEmpty() throws IOException {
        // Arrange & Act
        Set<String> pinned = readPinned();

        // Assert
        assertFalse(pinned.isEmpty(), "the pin file holds no names");
    }

    private static Set<String> stableNames(List<ContractCheck> checks) {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            if (!check.name().startsWith(GRAMMAR_PREFIX)) {
                names.add(check.name());
            }
        }
        return names;
    }

    private static Set<String> pinnedWithPrefix(String prefix) throws IOException {
        Set<String> names = new LinkedHashSet<>();
        for (String name : readPinned()) {
            if (name.startsWith(prefix)) {
                names.add(name);
            }
        }
        return names;
    }

    private static Set<String> readPinned() throws IOException {
        Set<String> names = new LinkedHashSet<>();
        try (InputStream in = KitCheckNamesPinTest.class.getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "missing resource " + RESOURCE);
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith(COMMENT_PREFIX)) {
                        names.add(trimmed);
                    }
                }
            }
        }
        return names;
    }
}

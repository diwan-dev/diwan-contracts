// --- about start ---
// desc: Tests that every shipped stable check name of the source, repository and configFile kits
// is still listed by its kit, and that no stable name is missing from the pin file.
// outline: ConfigKitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.pinnedWithPrefix;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.readPinned;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.stableNames;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class ConfigKitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/testing/config/kit-check-names.txt";
    private static final String GRAMMAR_PREFIX = "source.grammar.";

    @Test
    void sourceKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names =
                stable(new ConfigSourceContract(InMemoryConfigSource::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "source.");
        missing.removeAll(names);

        // Assert
        assertTrue(missing.isEmpty(),
                "a shipped source kit check name is gone or renamed: " + missing);
    }

    @Test
    void repositoryKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names =
                stable(new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "repository.");
        missing.removeAll(names);

        // Assert
        assertTrue(missing.isEmpty(),
                "a shipped repository kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableSourceNameIsPinned() throws IOException {
        // Arrange
        Set<String> names =
                stable(new ConfigSourceContract(InMemoryConfigSource::new).checks());

        // Act
        names.removeAll(readPinned(RESOURCE));

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void everyStableRepositoryNameIsPinned() throws IOException {
        // Arrange
        Set<String> names =
                stable(new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Act
        names.removeAll(readPinned(RESOURCE));

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void pinFileIsNotEmpty() throws IOException {
        // Arrange & Act
        Set<String> pinned = readPinned(RESOURCE);

        // Assert
        assertFalse(pinned.isEmpty(), "the pin file holds no names");
    }

    @Test
    void configFileKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix(RESOURCE, "configFile."));

        // Act
        List<String> actual = new ArrayList<>(
                stable(new ConfigFileContract(ConfigFileFixtures::good).checks()));

        // Assert
        assertEquals(4, pinned.size());
        assertEquals(pinned, actual, "a configFile kit check name was renamed, added or moved");
    }

    @Test
    void everyStableConfigFileNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stable(new ConfigFileContract(ConfigFileFixtures::good).checks());

        // Act
        names.removeAll(readPinned(RESOURCE));

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    private static Set<String> stable(List<ContractCheck> checks) {
        return stableNames(checks, GRAMMAR_PREFIX);
    }
}

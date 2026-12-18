// --- about start ---
// desc: Tests that the kernel kit holds exactly its pinned check names in order, and that no
// stable name is missing from the pin file.
// outline: ConsoleKitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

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
import org.junit.jupiter.api.Test;

class ConsoleKitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/testing/console/kit-check-names.txt";

    @Test
    void kernelKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix(RESOURCE, "kernel."));

        // Act
        List<String> actual = new ArrayList<>(
                stableNames(new KernelContract(fixture -> null).checks()));

        // Assert
        assertEquals(56, pinned.size());
        assertEquals(pinned, actual, "a kernel kit check name was renamed, added or moved");
    }

    @Test
    void everyStableKernelNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new KernelContract(fixture -> null).checks());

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
}

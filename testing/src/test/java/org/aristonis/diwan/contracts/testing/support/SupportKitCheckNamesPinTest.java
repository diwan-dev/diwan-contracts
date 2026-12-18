// --- about start ---
// desc: Tests that the bag kit still holds every pinned check name, that the encoder and Jsonable
// kits hold exactly their pinned names in order, and that no stable name is missing from the pin
// file.
// outline: SupportKitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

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
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.junit.jupiter.api.Test;

class SupportKitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/testing/support/kit-check-names.txt";

    @Test
    void bagKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names = stableNames(new MessageBagContract(InMemoryMessageBag::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "bag.");
        missing.removeAll(names);

        // Assert
        assertEquals(52, pinnedWithPrefix(RESOURCE, "bag.").size());
        assertTrue(missing.isEmpty(),
                "a shipped bag kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableBagNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new MessageBagContract(InMemoryMessageBag::new).checks());

        // Act
        names.removeAll(readPinned(RESOURCE));

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void encoderKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix(RESOURCE, "encoder."));

        // Act
        List<String> actual = new ArrayList<>(
                stableNames(new JsonEncoderContract(() -> null).checks()));

        // Assert
        assertEquals(64, pinned.size());
        assertEquals(pinned, actual, "an encoder kit check name was renamed, added or moved");
    }

    @Test
    void jsonableKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix(RESOURCE, "jsonable."));

        // Act
        List<String> actual = new ArrayList<>(
                stableNames(new JsonableContract(() -> null, null).checks()));

        // Assert
        assertEquals(5, pinned.size());
        assertEquals(pinned, actual, "a Jsonable kit check name was renamed, added or moved");
    }

    @Test
    void everyStableEncoderAndJsonableNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new JsonEncoderContract(() -> null).checks());
        names.addAll(stableNames(new JsonableContract(() -> null, null).checks()));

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

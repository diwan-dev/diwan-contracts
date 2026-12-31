// --- about start ---
// desc: Tests that the pin kit still holds every pinned check name, that the column-less kit has
// the eight unordered names, and that no stable name is missing from the pin file.
// outline: ErrorKitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.pinnedWithPrefix;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.readPinned;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.stableNames;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.junit.jupiter.api.Test;

class ErrorKitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/testing/error/kit-check-names.txt";

    @Test
    void pinKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names = stableNames(pinKit().withColumn("extra", code -> "x").checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "pin.");
        missing.removeAll(names);

        // Assert
        assertEquals(9, pinnedWithPrefix(RESOURCE, "pin.").size());
        assertTrue(missing.isEmpty(),
                "a shipped pin kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStablePinNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(pinKit().withColumn("extra", code -> "x").checks());
        names.addAll(stableNames(pinKit().checks()));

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
    void pinKitWithoutAColumnHasEightNamesAndNoOrderCheck() {
        // Arrange
        List<String> expected = Arrays.asList(
                "pin.file.present", "pin.file.notEmpty", "pin.file.wellFormed",
                "pin.file.noDuplicateCodes", "pin.enum.noUnpinnedCode",
                "pin.enum.noRemovedCode", "pin.enum.kind", "pin.enum.contextKeys");

        // Act
        List<String> actual = new ArrayList<>(stableNames(pinKit().checks()));

        // Assert
        assertEquals(expected, actual);
        assertFalse(actual.contains("pin.enum.order"));
    }

    private static ErrorCodePin pinKit() {
        return new ErrorCodePin(() -> null, "pin.txt", DiwanCoreErrorCode.class);
    }
}

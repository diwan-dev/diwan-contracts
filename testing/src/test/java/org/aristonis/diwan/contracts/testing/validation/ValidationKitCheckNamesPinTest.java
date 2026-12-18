// --- about start ---
// desc: Tests that every shipped stable check name of the verifier and validator kits is still
// listed by its kit, and that no stable name is missing from the pin file.
// outline: ValidationKitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.pinnedWithPrefix;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.readPinned;
import static org.aristonis.diwan.contracts.testing.internal.KitCheckNames.stableNames;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ValidationKitCheckNamesPinTest {

    private static final String RESOURCE =
            "/org/aristonis/diwan/contracts/testing/validation/kit-check-names.txt";

    @Test
    void verifierKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names = stableNames(verifierKit().checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "verifier.");
        missing.removeAll(names);

        // Assert
        assertEquals(8, pinnedWithPrefix(RESOURCE, "verifier.").size());
        assertTrue(missing.isEmpty(),
                "a shipped verifier kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableVerifierNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(verifierKit().checks());

        // Act
        names.removeAll(readPinned(RESOURCE));

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void validatorKitStillHoldsEveryPinnedName() throws IOException {
        // Arrange
        Set<String> names = stableNames(new ValidatorContract(() -> null).checks());

        // Act
        Set<String> missing = pinnedWithPrefix(RESOURCE, "validator.");
        missing.removeAll(names);

        // Assert
        assertTrue(missing.isEmpty(),
                "a shipped validator kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableValidatorNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new ValidatorContract(() -> null).checks());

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

    private static UncompromisedVerifierContract verifierKit() {
        return new UncompromisedVerifierContract(source -> (value, threshold) -> true);
    }
}

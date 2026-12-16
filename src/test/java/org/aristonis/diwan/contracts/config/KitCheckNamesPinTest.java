// --- about start ---
// desc: Tests that every shipped stable kit check name (source, repository, pin, bag, verifier,
// validator, encoder, Jsonable, kernel and configFile kits) is still listed by the kits, and that
// no stable name is missing from the pin file.
// outline: KitCheckNamesPinTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.testing.ConfigFileContract;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.aristonis.diwan.contracts.testing.JsonEncoderContract;
import org.aristonis.diwan.contracts.testing.JsonableContract;
import org.aristonis.diwan.contracts.testing.KernelContract;
import org.aristonis.diwan.contracts.testing.MessageBagContract;
import org.aristonis.diwan.contracts.testing.UncompromisedVerifierContract;
import org.aristonis.diwan.contracts.testing.ValidatorContract;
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

    @Test
    void pinKitStillHoldsEveryPinnedPinName() throws IOException {
        // Arrange
        Set<String> names = stableNames(pinKit().withColumn("extra", code -> "x").checks());

        // Act
        Set<String> missing = pinnedWithPrefix("pin.");
        missing.removeAll(names);

        // Assert
        assertEquals(9, pinnedWithPrefix("pin.").size());
        assertTrue(missing.isEmpty(),
                "a shipped pin kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStablePinNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(pinKit().withColumn("extra", code -> "x").checks());
        names.addAll(stableNames(pinKit().checks()));

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void bagKitStillHoldsEveryPinnedBagName() throws IOException {
        // Arrange
        Set<String> names = stableNames(new MessageBagContract(InMemoryMessageBag::new).checks());

        // Act
        Set<String> missing = pinnedWithPrefix("bag.");
        missing.removeAll(names);

        // Assert
        assertEquals(52, pinnedWithPrefix("bag.").size());
        assertTrue(missing.isEmpty(),
                "a shipped bag kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableBagNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new MessageBagContract(InMemoryMessageBag::new).checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void verifierKitStillHoldsEveryPinnedVerifierName() throws IOException {
        // Arrange
        Set<String> names = stableNames(verifierKit().checks());

        // Act
        Set<String> missing = pinnedWithPrefix("verifier.");
        missing.removeAll(names);

        // Assert
        assertEquals(8, pinnedWithPrefix("verifier.").size());
        assertTrue(missing.isEmpty(),
                "a shipped verifier kit check name is gone or renamed: " + missing);
    }

    @Test
    void everyStableVerifierNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(verifierKit().checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void validatorKitStillHoldsEveryPinnedValidatorName() throws IOException {
        // Arrange
        Set<String> names = stableNames(new ValidatorContract(() -> null).checks());

        // Act
        Set<String> missing = pinnedWithPrefix("validator.");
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
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void encoderKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix("encoder."));

        // Act
        List<String> actual =
                new ArrayList<>(stableNames(new JsonEncoderContract(() -> null).checks()));

        // Assert
        assertEquals(64, pinned.size());
        assertEquals(pinned, actual, "an encoder kit check name was renamed, added or moved");
    }

    @Test
    void jsonableKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix("jsonable."));

        // Act
        List<String> actual =
                new ArrayList<>(stableNames(new JsonableContract(() -> null, null).checks()));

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
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void kernelKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix("kernel."));

        // Act
        List<String> actual =
                new ArrayList<>(stableNames(new KernelContract(fixture -> null).checks()));

        // Assert
        assertEquals(56, pinned.size());
        assertEquals(pinned, actual, "a kernel kit check name was renamed, added or moved");
    }

    @Test
    void everyStableKernelNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new KernelContract(fixture -> null).checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
    }

    @Test
    void configFileKitHoldsExactlyThePinnedNamesInOrder() throws IOException {
        // Arrange
        List<String> pinned = new ArrayList<>(pinnedWithPrefix("configFile."));

        // Act
        List<String> actual = new ArrayList<>(
                stableNames(new ConfigFileContract(ConfigFileFixtures::good).checks()));

        // Assert
        assertEquals(4, pinned.size());
        assertEquals(pinned, actual, "a configFile kit check name was renamed, added or moved");
    }

    @Test
    void everyStableConfigFileNameIsPinned() throws IOException {
        // Arrange
        Set<String> names = stableNames(new ConfigFileContract(ConfigFileFixtures::good).checks());

        // Act
        names.removeAll(readPinned());

        // Assert
        assertTrue(names.isEmpty(),
                "append these new stable names to kit-check-names.txt: " + names);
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

    private static UncompromisedVerifierContract verifierKit() {
        return new UncompromisedVerifierContract(source -> (value, threshold) -> true);
    }

    private static ErrorCodePin pinKit() {
        return new ErrorCodePin(() -> null, "pin.txt", DiwanCoreErrorCode.class);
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

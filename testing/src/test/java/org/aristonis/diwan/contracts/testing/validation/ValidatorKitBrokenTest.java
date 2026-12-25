// --- about start ---
// desc: Tests the validator kit against every broken variant: each variant fails exactly the
// checks listed for it, no more and no fewer, and verifyAll names each of them.
// outline: ValidatorKitBrokenTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.aristonis.diwan.contracts.validation.Factory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ValidatorKitBrokenTest {

    static List<BrokenCase<Factory>> allCases() {
        List<BrokenCase<Factory>> all = new ArrayList<>();
        all.addAll(BrokenRun.cases());
        all.addAll(BrokenRegister.cases());
        all.addAll(BrokenInput.cases());
        all.addAll(BrokenMissing.cases());
        all.addAll(BrokenPath.cases());
        all.addAll(BrokenResult.cases());
        all.addAll(BrokenReadOnly.cases());
        all.addAll(BrokenType.cases());
        all.addAll(BrokenStop.cases());
        all.addAll(BrokenCasts.cases());
        all.addAll(BrokenFields.cases());
        all.addAll(BrokenKeys.cases());
        return all;
    }

    static Stream<Arguments> brokenVariants() {
        return allCases().stream().map(variant -> Arguments.of(variant.name(), variant));
    }

    private static final int RUN_ROWS = 16;
    private static final int REGISTER_ROWS = 10;
    private static final int INPUT_ROWS = 16;
    private static final int MISSING_ROWS = 5;
    private static final int PATH_ROWS = 9;
    private static final int RESULT_ROWS = 18;
    private static final int READ_ONLY_ROWS = 5;
    private static final int TYPE_ROWS = 10;
    private static final int STOP_ROWS = 21;
    private static final int CAST_ROWS = 15;
    private static final int FIELD_ROWS = 20;
    private static final int KEY_ROWS = 10;

    @Test
    void holdersKeepTheirRowCounts() {
        // Act and Assert
        assertEquals(RUN_ROWS, BrokenRun.cases().size());
        assertEquals(REGISTER_ROWS, BrokenRegister.cases().size());
        assertEquals(INPUT_ROWS, BrokenInput.cases().size());
        assertEquals(MISSING_ROWS, BrokenMissing.cases().size());
        assertEquals(PATH_ROWS, BrokenPath.cases().size());
        assertEquals(RESULT_ROWS, BrokenResult.cases().size());
        assertEquals(READ_ONLY_ROWS, BrokenReadOnly.cases().size());
        assertEquals(TYPE_ROWS, BrokenType.cases().size());
        assertEquals(STOP_ROWS, BrokenStop.cases().size());
        assertEquals(CAST_ROWS, BrokenCasts.cases().size());
        assertEquals(FIELD_ROWS, BrokenFields.cases().size());
        assertEquals(KEY_ROWS, BrokenKeys.cases().size());
    }

    @Test
    void holdersListEveryVariantOnceByName() {
        // Arrange
        List<BrokenCase<Factory>> all = allCases();

        // Act
        Set<String> names = new LinkedHashSet<>();
        all.forEach(variant -> names.add(variant.name()));

        // Assert
        assertTrue(!all.isEmpty(), "no broken variant is listed");
        assertEquals(all.size(), names.size(), "two broken variants share a name");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenVariants")
    void brokenVariantFailsExactlyItsListedChecks(String name, BrokenCase<Factory> variant) {
        // Arrange
        Set<String> expected = variant.expectedFailed();
        ValidatorContract kit = new ValidatorContract(variant::factory);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        assertEquals(
                expected,
                failed,
                name + ": missing " + KitCheckNames.minus(expected, failed)
                        + ", extra " + KitCheckNames.minus(failed, expected));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenVariants")
    void verifyAllNamesEveryFailedCheckOfTheVariant(String name, BrokenCase<Factory> variant) {
        // Arrange
        ValidatorContract kit = new ValidatorContract(variant::factory);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll, name);

        // Assert
        String message = String.valueOf(failure.getMessage());
        for (String check : variant.expectedFailed()) {
            assertTrue(message.contains(check), name + ": message misses " + check);
        }
    }
}

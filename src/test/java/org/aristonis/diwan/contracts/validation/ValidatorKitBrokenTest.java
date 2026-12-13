// --- about start ---
// desc: Tests the validator kit against every broken variant: each variant fails exactly the
// checks listed for it, no more and no fewer, and verifyAll names each of them.
// outline: ValidatorKitBrokenTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.testing.ValidatorContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ValidatorKitBrokenTest {

    static List<BrokenCase> allCases() {
        List<BrokenCase> all = new ArrayList<>();
        all.addAll(BrokenRun.cases());
        all.addAll(BrokenRegister.cases());
        all.addAll(BrokenInput.cases());
        all.addAll(BrokenPath.cases());
        all.addAll(BrokenResult.cases());
        all.addAll(BrokenReadOnly.cases());
        return all;
    }

    static Stream<Arguments> brokenVariants() {
        return allCases().stream().map(variant -> Arguments.of(variant.name(), variant));
    }

    private static Set<String> missing(Set<String> expected, Set<String> actual) {
        Set<String> result = new LinkedHashSet<>(expected);
        result.removeAll(actual);
        return result;
    }

    @Test
    void holdersListEveryVariantOnceByName() {
        // Arrange
        List<BrokenCase> all = allCases();

        // Act
        Set<String> names = new LinkedHashSet<>();
        all.forEach(variant -> names.add(variant.name()));

        // Assert
        assertTrue(!all.isEmpty(), "no broken variant is listed");
        assertEquals(all.size(), names.size(), "two broken variants share a name");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenVariants")
    void brokenVariantFailsExactlyItsListedChecks(String name, BrokenCase variant) {
        // Arrange
        Set<String> expected = new LinkedHashSet<>(variant.expectedFailed());
        ValidatorContract kit = new ValidatorContract(variant::factory);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        assertEquals(
                expected,
                failed,
                name + ": missing " + missing(expected, failed)
                        + ", extra " + missing(failed, expected));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenVariants")
    void verifyAllNamesEveryFailedCheckOfTheVariant(String name, BrokenCase variant) {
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

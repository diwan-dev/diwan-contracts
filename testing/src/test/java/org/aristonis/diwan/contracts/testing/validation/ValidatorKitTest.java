// --- about start ---
// desc: Tests the validator kit: the reference passes every group, the 127 check names and
// their order are fixed, and a broken or leaking implementation fails by name.
// outline: ValidatorKitTest, TwoDefects, LeakingFactory
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ValidatorKitTest {

    private static final String SECRET = "secret-value-42";
    private static final int CHECK_COUNT = 127;
    private static final List<String> GROUPS = Arrays.asList("run", "throwing", "progress",
            "sometimes", "after", "report", "errors", "input", "make", "wildcard", "path",
            "messages", "validated", "order", "readOnly", "leak", "type", "allowsNull",
            "stopsOnFailure", "implicit", "stopOnFirstFailure", "casts", "fields");

    private static List<ContractCheck> checksWithPrefix(ValidatorContract kit, String prefix) {
        return kit.checks().stream()
                .filter(check -> check.name().startsWith(prefix))
                .collect(Collectors.toList());
    }

    @Test
    void referenceFactoryPassesVerifyAll() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(ReferenceFactory::new);

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void checksAreUnmodifiable() {
        // Arrange
        List<ContractCheck> checks = new ValidatorContract(ReferenceFactory::new).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void nullSupplierThrowsNullPointer() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> new ValidatorContract(null));
    }

    @Test
    void checksHaveUniqueNamesInTheFixedOrder() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(ReferenceFactory::new);

        // Act
        List<String> names = kit.checks().stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());
        List<String> groups = new ArrayList<>();
        for (String name : names) {
            String group = name.split("\\.")[1];
            if (groups.isEmpty() || !groups.get(groups.size() - 1).equals(group)) {
                groups.add(group);
            }
        }

        // Assert
        assertEquals(CHECK_COUNT, names.size());
        assertEquals(names.size(), new HashSet<>(names).size());
        assertTrue(names.stream().allMatch(name -> name.startsWith("validator.")));
        assertEquals(GROUPS, groups);
    }

    @ParameterizedTest
    @ValueSource(strings = {"run", "throwing", "progress", "sometimes", "after", "report",
        "errors", "input", "make", "wildcard", "path", "messages", "validated", "order",
        "readOnly", "leak", "type", "allowsNull", "stopsOnFailure", "implicit",
        "stopOnFirstFailure", "casts", "fields"})
    void eachGroupPrefixPassesOnTheReference(String group) {
        // Arrange
        List<ContractCheck> checks = checksWithPrefix(
                new ValidatorContract(ReferenceFactory::new), "validator." + group + ".");

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertFalse(checks.isEmpty());
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    @Test
    void noOpValidatorFailsEveryCheck() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(NoOpFactory::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        List<String> passed = kit.checks().stream()
                .map(ContractCheck::name)
                .filter(name -> !failed.contains(name))
                .collect(Collectors.toList());
        assertTrue(passed.isEmpty(), "checks the no-op validator passed: " + passed);
        assertEquals(CHECK_COUNT, failed.size());
    }

    @Test
    void supplierReturningNullFailsEveryCheck() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(() -> null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        assertEquals(CHECK_COUNT, failed.size());
    }

    @Test
    void twoBrokenRulesAreReportedByName() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(() -> new ReferenceFactory(TwoDefects::new));

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        String message = failure.getMessage();
        assertTrue(failed.contains("validator.run.makeRunsNothing"), failed.toString());
        assertTrue(failed.contains("validator.run.sameResultOnLaterCalls"), failed.toString());
        assertTrue(message.contains(failed.size() + " of " + CHECK_COUNT
                + " validator rules failed:"), message);
        failed.forEach(name -> assertTrue(message.contains(name), name));
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    @Test
    void leakingImplementationFailureCarriesNoMarker() {
        // Arrange
        ValidatorContract kit = new ValidatorContract(LeakingFactory::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    /**
     * Runs at make and answers an empty error result from the second call on; kept here because
     * the Broken* variants are private and cannot be combined.
     */
    private static final class TwoDefects extends ReferenceValidator {

        private int errorCalls;

        TwoDefects(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            fails();
        }

        @Override
        public ValidationErrors errors() {
            errorCalls++;
            if (errorCalls > 1) {
                return ReferenceErrors.of(Collections.<ValidationError>emptyList());
            }
            return super.errors();
        }
    }

    /** A factory whose every make fails with the marker value in the exception text. */
    private static final class LeakingFactory implements Factory {

        @Override
        public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            throw new IllegalStateException(SECRET);
        }
    }
}

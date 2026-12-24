// --- about start ---
// desc: Tests the validation exception base and its other cases: code, kind, message, context
//   and no cause.
// outline: DiwanContractsValidationExceptionTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;
import org.junit.jupiter.api.Test;

class DiwanContractsValidationExceptionTest {

    @Test
    void alreadyRunHasCodeKindMessageEmptyContextAndNoCause() {
        // Arrange
        DiwanContractsValidationAlreadyRunException error = assertThrows(
                DiwanContractsValidationAlreadyRunException.class, () -> {
                    throw new DiwanContractsValidationAlreadyRunException();
                });

        // Act and Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_ALREADY_RUN, error.errorCode());
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals("diwan.contracts.VALIDATION_ALREADY_RUN: The validator has already run;"
                + " add rules and options before the first result", error.getMessage());
        assertTrue(error.context().isEmpty());
        assertNull(error.getCause());
    }

    @Test
    void verifierUnavailableHasCodeKindMessageEmptyContextAndNoCause() {
        // Arrange
        DiwanContractsValidationVerifierUnavailableException error = assertThrows(
                DiwanContractsValidationVerifierUnavailableException.class, () -> {
                    throw new DiwanContractsValidationVerifierUnavailableException();
                });

        // Act and Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE, error.errorCode());
        assertEquals(ErrorKind.TRANSIENT, error.errorCode().kind());
        assertEquals("diwan.contracts.VALIDATION_VERIFIER_UNAVAILABLE:"
                + " The compromised-value source could not be reached", error.getMessage());
        assertTrue(error.context().isEmpty());
        assertNull(error.getCause());
    }

    @Test
    void runInProgressHasCodeKindMessageEmptyContextAndNoCause() {
        // Arrange
        DiwanContractsValidationRunInProgressException error = assertThrows(
                DiwanContractsValidationRunInProgressException.class, () -> {
                    throw new DiwanContractsValidationRunInProgressException();
                });

        // Act and Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS, error.errorCode());
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals("diwan.contracts.VALIDATION_RUN_IN_PROGRESS:"
                + " A result was requested before the validation run finished",
                error.getMessage());
        assertTrue(error.context().isEmpty());
        assertNull(error.getCause());
    }

    @Test
    void typeRuleDuplicateHasCodeKindEmptyContextAndNoCause() {
        // Arrange
        DiwanContractsValidationTypeRuleDuplicateException error =
                new DiwanContractsValidationTypeRuleDuplicateException();

        // Act and Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_TYPE_RULE_DUPLICATE, error.errorCode());
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(Collections.emptyMap(), error.context());
        assertNull(error.getCause());
    }

    @Test
    void typeRuleDuplicateMessageIsConstant() {
        // Arrange
        DiwanContractsValidationTypeRuleDuplicateException error =
                new DiwanContractsValidationTypeRuleDuplicateException();

        // Act
        String message = error.getMessage();

        // Assert
        assertEquals("diwan.contracts.VALIDATION_TYPE_RULE_DUPLICATE: A rule list holds more"
                + " than one type rule; keep one type rule per field", message);
    }

    @Test
    void ruleMisplacedHasCodeKindRuleContextAndNoCause() {
        // Arrange
        DiwanContractsValidationRuleMisplacedException error =
                new DiwanContractsValidationRuleMisplacedException("required_if");

        // Act and Assert
        assertSame(DiwanContractsErrorCode.VALIDATION_RULE_MISPLACED, error.errorCode());
        assertEquals(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(Map.of("rule", "required_if"), error.context());
        assertNull(error.getCause());
    }

    @Test
    void ruleMisplacedMessageIsConstantAndNamesNoRule() {
        // Arrange
        DiwanContractsValidationRuleMisplacedException error =
                new DiwanContractsValidationRuleMisplacedException("required_if");

        // Act
        String message = error.getMessage();

        // Assert
        assertEquals("diwan.contracts.VALIDATION_RULE_MISPLACED: A rule cannot work where it was"
                + " placed; ask for no more stars than the rule key has, give a rule that"
                + " works on a field to a rule list, not to after, and give a rule that needs a"
                + " field name a key that does not end in a star", message);
    }

    @Test
    void ruleMisplacedRefusesANullRule() {
        // Arrange and Act and Assert
        assertThrows(NullPointerException.class,
                () -> new DiwanContractsValidationRuleMisplacedException(null));
    }

    @Test
    void everyCaseIsCaughtThroughTheBase() {
        // Arrange
        List<Supplier<DiwanContractsValidationException>> cases = new ArrayList<>();
        cases.add(() -> new DiwanContractsValidationFailedException(LiveListErrors.twoErrors()));
        cases.add(DiwanContractsValidationAlreadyRunException::new);
        cases.add(DiwanContractsValidationVerifierUnavailableException::new);
        cases.add(DiwanContractsValidationRunInProgressException::new);
        cases.add(DiwanContractsValidationTypeRuleDuplicateException::new);
        cases.add(() -> new DiwanContractsValidationRuleMisplacedException("required_if"));

        // Act and Assert
        for (Supplier<DiwanContractsValidationException> thrown : cases) {
            assertThrows(DiwanContractsValidationException.class, () -> {
                throw thrown.get();
            });
        }
    }
}

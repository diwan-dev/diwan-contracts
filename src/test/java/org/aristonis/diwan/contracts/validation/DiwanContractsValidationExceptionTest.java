// --- about start ---
// desc: Tests the validation exception base and its other cases: code, kind, message, empty
//   context and no cause.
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
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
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
                + " add sometimes and after before the first result", error.getMessage());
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
                + " A result was requested while the validation run is in progress",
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
    void everyCaseIsCaughtThroughTheBase() {
        // Arrange
        List<Supplier<DiwanContractsValidationException>> cases = new ArrayList<>();
        cases.add(() -> new DiwanContractsValidationFailedException(LiveListErrors.twoErrors()));
        cases.add(DiwanContractsValidationAlreadyRunException::new);
        cases.add(DiwanContractsValidationVerifierUnavailableException::new);
        cases.add(DiwanContractsValidationRunInProgressException::new);
        cases.add(DiwanContractsValidationTypeRuleDuplicateException::new);

        // Act and Assert
        for (Supplier<DiwanContractsValidationException> thrown : cases) {
            assertThrows(DiwanContractsValidationException.class, () -> {
                throw thrown.get();
            });
        }
    }
}

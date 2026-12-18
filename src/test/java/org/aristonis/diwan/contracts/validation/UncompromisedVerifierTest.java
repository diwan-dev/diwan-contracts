// --- about start ---
// desc: Tests the UncompromisedVerifier contract through a reference verifier and a fake source.
// outline: UncompromisedVerifierTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;
import org.junit.jupiter.api.Test;

class UncompromisedVerifierTest {

    private static final String SECRET = "secret-value-42";
    private static final String ADDRESS_MARKER = "http";
    private static final String ADDRESS = "https://breach.example.invalid/range/ABCDE";

    private static HitSource fixed(int count, AtomicInteger calls) {
        return value -> {
            calls.incrementAndGet();
            return count;
        };
    }

    private static DiwanContractsValidationVerifierUnavailableException unavailableFrom(
            HitSource source) {
        UncompromisedVerifier verifier = new ReferenceVerifier(source);
        return assertThrows(DiwanContractsValidationVerifierUnavailableException.class,
                () -> verifier.verify(SECRET, 0));
    }

    @Test
    void countEqualToThresholdPasses() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(3, new AtomicInteger()));

        // Act
        boolean result = verifier.verify(SECRET, 3);

        // Assert
        assertTrue(result);
    }

    @Test
    void countOneAboveThresholdFails() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(4, new AtomicInteger()));

        // Act
        boolean result = verifier.verify(SECRET, 3);

        // Assert
        assertFalse(result);
    }

    @Test
    void zeroCountWithZeroThresholdPasses() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, new AtomicInteger()));

        // Act
        boolean result = verifier.verify(SECRET, 0);

        // Assert
        assertTrue(result);
    }

    @Test
    void negativeThresholdThrowsIllegalArgument() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, new AtomicInteger()));

        // Act
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> verifier.verify(SECRET, -1));

        // Assert
        assertFalse(String.valueOf(thrown.getMessage()).contains(SECRET));
    }

    @Test
    void nullValueThrowsNullPointer() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, new AtomicInteger()));

        // Act and Assert
        assertThrows(NullPointerException.class, () -> verifier.verify(null, 0));
    }

    @Test
    void emptyValueReturnsFalse() {
        // Arrange
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, new AtomicInteger()));

        // Act
        boolean result = verifier.verify("", 5);

        // Assert
        assertFalse(result);
    }

    @Test
    void emptyValueDoesNotAskTheSource() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, calls));

        // Act
        verifier.verify("", 5);

        // Assert
        assertEquals(0, calls.get());
    }

    @Test
    void zeroTextIsAskedOnce() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, calls));

        // Act
        verifier.verify("0", 5);

        // Assert
        assertEquals(1, calls.get());
    }

    @Test
    void spaceIsAValueAndIsAsked() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        UncompromisedVerifier verifier = new ReferenceVerifier(fixed(0, calls));

        // Act
        verifier.verify(" ", 0);

        // Assert
        assertEquals(1, calls.get());
    }

    @Test
    void unreachableSourceThrowsUnavailableCode() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE, error.errorCode());
    }

    @Test
    void unreachableSourceErrorKindIsTransient() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertEquals(ErrorKind.TRANSIENT, error.errorCode().kind());
    }

    @Test
    void unreachableSourceErrorHasNoCause() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void unreachableSourceErrorHasEmptyRootCause() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertTrue(error.rootCause().isEmpty());
    }

    @Test
    void unreachableSourceMessageHoldsNoValueAndNoAddress() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        String message = String.valueOf(error.getMessage());
        assertFalse(message.contains(SECRET));
        assertFalse(message.contains(ADDRESS_MARKER));
    }

    @Test
    void unreachableSourceContextHoldsNoValueAndNoAddress() {
        // Arrange
        HitSource source = value -> {
            throw new HitSourceUnreachable();
        };

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        String context = String.valueOf(error.context());
        assertFalse(context.contains(SECRET));
        assertFalse(context.contains(ADDRESS_MARKER));
    }

    private static HitSource leakySource() {
        return value -> {
            HitSourceUnreachable failure = new HitSourceUnreachable(
                    SECRET + " at " + ADDRESS,
                    new IllegalStateException(SECRET + " " + ADDRESS));
            failure.addSuppressed(new IllegalStateException(SECRET + " " + ADDRESS));
            throw failure;
        };
    }

    @Test
    void leakySourceThrowsUnavailableCode() {
        // Arrange
        HitSource source = leakySource();

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE, error.errorCode());
    }

    @Test
    void leakySourceErrorHasNoCause() {
        // Arrange
        HitSource source = leakySource();

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void leakySourceErrorHasNoSuppressed() {
        // Arrange
        HitSource source = leakySource();

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        assertEquals(0, error.getSuppressed().length);
    }

    @Test
    void leakySourceErrorTraceHoldsNoValueAndNoAddress() {
        // Arrange
        HitSource source = leakySource();

        // Act
        DiwanContractsValidationVerifierUnavailableException error = unavailableFrom(source);

        // Assert
        KitFailureTrace.assertNoValue(error, SECRET);
        KitFailureTrace.assertNoValue(error, ADDRESS);
    }

    @Test
    void runInProgressHasNoCause() {
        // Arrange and Act
        DiwanContractsValidationRunInProgressException error =
                new DiwanContractsValidationRunInProgressException();

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void runInProgressHasConstantMessage() {
        // Arrange and Act
        DiwanContractsValidationRunInProgressException error =
                new DiwanContractsValidationRunInProgressException();

        // Assert
        assertEquals("diwan.contracts.VALIDATION_RUN_IN_PROGRESS: "
                + "A result was requested while the validation run is in progress",
                error.getMessage());
    }

    @Test
    void runInProgressHasItsCode() {
        // Arrange and Act
        DiwanContractsValidationRunInProgressException error =
                new DiwanContractsValidationRunInProgressException();

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_RUN_IN_PROGRESS, error.errorCode());
    }

    @Test
    void genericRuntimeExceptionIsNotSwallowed() {
        // Arrange
        IllegalStateException failure = new IllegalStateException("boom");
        HitSource source = value -> {
            throw failure;
        };
        UncompromisedVerifier verifier = new ReferenceVerifier(source);

        // Act
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> verifier.verify(SECRET, 0));

        // Assert
        assertSame(failure, thrown);
    }
}

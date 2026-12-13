// --- about start ---
// desc: Tests ValidationException: frozen error copy, code, kind, constant message and counts.
// outline: ValidationExceptionTest, CountingErrors
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class ValidationExceptionTest {

    private static final String SECRET = "secret-value-42";

    private static LiveListErrors twoErrors() {
        ValidationError first = new ReferenceError(
                "name", SECRET, "required", new SampleRules.Required());
        ValidationError second = new ReferenceError(
                "title", SECRET, "too long", new SampleRules.MaxLength());
        return new LiveListErrors(Arrays.asList(first, second));
    }

    @Test
    void copyIgnoresLaterChangesOfTheSource() {
        // Arrange
        LiveListErrors source = twoErrors();
        ValidationException error = ValidationException.failed(source);

        // Act
        source.live().add(new ReferenceError("extra", SECRET, "x", new SampleRules.Required()));
        source.toMap().clear();
        source.live().clear();

        // Assert
        assertEquals(2, error.errors().all().size());
        assertEquals(2, error.errors().toMap().size());
        assertTrue(error.errors().toMap().containsKey("name"));
        assertTrue(error.errors().toMap().containsKey("title"));
    }

    @Test
    void changingTheCopyThrowsForAll() {
        // Arrange
        ValidationException error = ValidationException.failed(twoErrors());
        ValidationError extra = new ReferenceError(
                "extra", SECRET, "x", new SampleRules.Required());

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> error.errors().all().add(extra));
    }

    @Test
    void changingTheCopyThrowsForAFieldList() {
        // Arrange
        ValidationException error = ValidationException.failed(twoErrors());
        ValidationError extra = new ReferenceError(
                "name", SECRET, "x", new SampleRules.Required());

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> error.errors().toMap().get("name").add(extra));
    }

    @Test
    void errorsIsNeverNull() {
        // Arrange
        List<Supplier<ValidationException>> factories = new ArrayList<>();
        factories.add(() -> ValidationException.failed(twoErrors()));
        factories.add(() -> ValidationException.failed(ReferenceErrors.empty()));
        factories.add(ValidationException::alreadyRun);
        factories.add(ValidationException::verifierUnavailable);
        factories.add(ValidationException::runInProgress);

        // Act and Assert
        for (Supplier<ValidationException> factory : factories) {
            assertNotNull(factory.get().errors());
        }
    }

    @Test
    void errorsIsTheSameInstanceEachCall() {
        // Arrange
        ValidationException error = ValidationException.failed(twoErrors());

        // Act
        ValidationErrors first = error.errors();
        ValidationErrors second = error.errors();

        // Assert
        assertSame(first, second);
    }

    @Test
    void emptyErrorsForAlreadyRun() {
        // Arrange
        ValidationException error = ValidationException.alreadyRun();

        // Act
        ValidationErrors errors = error.errors();

        // Assert
        assertEquals(0, errors.count());
        assertTrue(errors.fields().isEmpty());
    }

    @Test
    void emptyErrorsForVerifierUnavailable() {
        // Arrange
        ValidationException error = ValidationException.verifierUnavailable();

        // Act
        ValidationErrors errors = error.errors();

        // Assert
        assertEquals(0, errors.count());
        assertTrue(errors.fields().isEmpty());
    }

    @Test
    void nullArgumentIsNpe() {
        // Arrange
        ValidationErrors missing = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> ValidationException.failed(missing));
    }

    @Test
    void emptyInputAllowedWithZeroCounts() {
        // Arrange
        ValidationErrors empty = ReferenceErrors.empty();

        // Act
        ValidationException error = ValidationException.failed(empty);

        // Assert
        assertEquals(Integer.valueOf(0), error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(0), error.context().get("errorCount"));
        assertEquals(0, error.errors().count());
    }

    @Test
    void codeOfFailedIsValidationFailed() {
        // Arrange and Act
        ValidationException error = ValidationException.failed(twoErrors());

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_FAILED, error.errorCode());
    }

    @Test
    void kindOfFailedIsData() {
        // Arrange and Act
        ValidationException error = ValidationException.failed(twoErrors());

        // Assert
        assertEquals(ErrorKind.DATA, error.errorCode().kind());
    }

    @Test
    void messageOfFailedIsConstantText() {
        // Arrange and Act
        ValidationException error = ValidationException.failed(twoErrors());

        // Assert
        assertEquals("diwan.contracts.VALIDATION_FAILED: Validation failed", error.getMessage());
    }

    @Test
    void contextOfFailedHoldsTheSnapshotCountsAsIntegers() {
        // Arrange and Act
        ValidationException error = ValidationException.failed(twoErrors());

        // Assert
        assertEquals(2, error.context().size());
        assertEquals(Integer.valueOf(error.errors().fields().size()),
                error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(error.errors().count()), error.context().get("errorCount"));
        assertEquals(Integer.valueOf(2), error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(2), error.context().get("errorCount"));
    }

    @Test
    void failedHasNoCause() {
        // Arrange and Act
        ValidationException error = ValidationException.failed(twoErrors());

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void alreadyRunHasNoCause() {
        // Arrange and Act
        ValidationException error = ValidationException.alreadyRun();

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void verifierUnavailableHasNoCause() {
        // Arrange and Act
        ValidationException error = ValidationException.verifierUnavailable();

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void contextCountsEqualTheSnapshotWhenTheSourceDisagreesWithItsMap() {
        // Arrange
        CountingErrors source = new CountingErrors(twoErrors());

        // Act
        ValidationException error = ValidationException.failed(source);

        // Assert
        assertEquals(Integer.valueOf(error.errors().fields().size()),
                error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(error.errors().count()), error.context().get("errorCount"));
        assertEquals(Integer.valueOf(2), error.context().get("errorCount"));
    }

    @Test
    void failedReadsTheSourceMapExactlyOnce() {
        // Arrange
        CountingErrors source = new CountingErrors(twoErrors());

        // Act
        ValidationException.failed(source);

        // Assert
        assertEquals(1, source.toMapCalls);
    }

    @Test
    void snapshotOfASnapshotReturnsTheSameInstance() {
        // Arrange
        ValidationErrors snapshot = ValidationException.failed(twoErrors()).errors();

        // Act
        ValidationErrors again = ErrorsSnapshot.of(snapshot);

        // Assert
        assertSame(snapshot, again);
    }

    @Test
    void snapshotOfAForeignErrorsIsADifferentFrozenInstance() {
        // Arrange
        LiveListErrors foreign = twoErrors();
        ValidationError extra = new ReferenceError(
                "extra", SECRET, "x", new SampleRules.Required());

        // Act
        ValidationErrors copy = ErrorsSnapshot.of(foreign);

        // Assert
        assertNotSame(foreign, copy);
        assertThrows(UnsupportedOperationException.class, () -> copy.all().add(extra));
    }

    /** A source whose count, all and fields disagree with its map, and that counts toMap reads. */
    private static final class CountingErrors extends LiveListErrors {

        private final LiveListErrors inner;
        private int toMapCalls;

        CountingErrors(LiveListErrors inner) {
            super(java.util.Collections.<ValidationError>emptyList());
            this.inner = inner;
        }

        @Override
        public int count() {
            return 99;
        }

        @Override
        public List<ValidationError> all() {
            return java.util.Collections.emptyList();
        }

        @Override
        public Set<String> fields() {
            return java.util.Collections.singleton("bogus");
        }

        @Override
        public Map<String, List<ValidationError>> toMap() {
            toMapCalls++;
            return inner.toMap();
        }
    }
}

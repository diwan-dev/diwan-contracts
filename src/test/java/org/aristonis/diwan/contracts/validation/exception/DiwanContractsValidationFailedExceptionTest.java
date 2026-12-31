// --- about start ---
// desc: Tests DiwanContractsValidationFailedException: the frozen error copy, code, kind,
//   message, counts and the snapshot it keeps.
// outline: DiwanContractsValidationFailedExceptionTest, CountingErrors
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.validation.LiveListErrors;
import org.aristonis.diwan.contracts.validation.ReferenceError;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.SampleRules;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.junit.jupiter.api.Test;

class DiwanContractsValidationFailedExceptionTest {

    private static final String SECRET = "secret-value-42";

    @Test
    void copyIgnoresLaterChangesOfTheSource() {
        // Arrange
        LiveListErrors source = LiveListErrors.twoErrors();
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(source);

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
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());
        ValidationError extra = new ReferenceError(
                "extra", SECRET, "x", new SampleRules.Required());

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> error.errors().all().add(extra));
    }

    @Test
    void changingTheCopyThrowsForAFieldList() {
        // Arrange
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());
        ValidationError extra = new ReferenceError(
                "name", SECRET, "x", new SampleRules.Required());

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> error.errors().toMap().get("name").add(extra));
    }

    @Test
    void errorsIsNeverNull() {
        // Arrange and Act
        DiwanContractsValidationFailedException filled =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());
        DiwanContractsValidationFailedException empty =
                new DiwanContractsValidationFailedException(ReferenceErrors.empty());

        // Assert
        assertNotNull(filled.errors());
        assertNotNull(empty.errors());
    }

    @Test
    void mutatingTheCallersErrorsAfterConstructionLeavesErrorsUnchanged() {
        // Arrange
        LiveListErrors source = LiveListErrors.twoErrors();
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(source);
        ValidationErrors captured = error.errors();

        // Act
        source.live().add(new ReferenceError("extra", SECRET, "x", new SampleRules.Required()));
        source.live().clear();

        // Assert
        assertSame(captured, error.errors());
        assertEquals(2, error.errors().count());
        assertEquals(Integer.valueOf(2), error.context().get("errorCount"));
    }

    @Test
    void errorsIsTheSameInstanceEachCall() {
        // Arrange
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Act
        ValidationErrors first = error.errors();
        ValidationErrors second = error.errors();

        // Assert
        assertSame(first, second);
    }

    @Test
    void nullArgumentIsNpe() {
        // Arrange
        ValidationErrors missing = null;

        // Act and Assert
        assertThrows(NullPointerException.class,
                () -> new DiwanContractsValidationFailedException(missing));
    }

    @Test
    void emptyInputAllowedWithZeroCounts() {
        // Arrange
        ValidationErrors empty = ReferenceErrors.empty();

        // Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(empty);

        // Assert
        assertEquals(Integer.valueOf(0), error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(0), error.context().get("errorCount"));
        assertEquals(0, error.errors().count());
    }

    @Test
    void codeOfFailedIsValidationFailed() {
        // Arrange and Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Assert
        assertEquals(DiwanContractsErrorCode.VALIDATION_FAILED, error.errorCode());
    }

    @Test
    void kindOfFailedIsData() {
        // Arrange and Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Assert
        assertEquals(ErrorKind.DATA, error.errorCode().kind());
    }

    @Test
    void messageOfFailedIsConstantText() {
        // Arrange and Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Assert
        assertEquals("diwan.contracts.VALIDATION_FAILED: Validation failed", error.getMessage());
    }

    @Test
    void contextOfFailedHoldsTheSnapshotCountsAsIntegers() {
        // Arrange and Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Assert
        assertEquals(2, error.context().size());
        assertEquals(
                List.of("fieldCount", "errorCount"), new ArrayList<>(error.context().keySet()));
        assertEquals(Integer.valueOf(error.errors().fields().size()),
                error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(error.errors().count()), error.context().get("errorCount"));
        assertEquals(Integer.valueOf(2), error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(2), error.context().get("errorCount"));
    }

    @Test
    void failedHasNoCause() {
        // Arrange and Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors());

        // Assert
        assertNull(error.getCause());
    }

    @Test
    void contextCountsEqualTheSnapshotWhenTheSourceDisagreesWithItsMap() {
        // Arrange
        CountingErrors source = new CountingErrors(LiveListErrors.twoErrors());

        // Act
        DiwanContractsValidationFailedException error =
                new DiwanContractsValidationFailedException(source);

        // Assert
        assertEquals(Integer.valueOf(error.errors().fields().size()),
                error.context().get("fieldCount"));
        assertEquals(Integer.valueOf(error.errors().count()), error.context().get("errorCount"));
        assertEquals(Integer.valueOf(2), error.context().get("errorCount"));
    }

    @Test
    void failedReadsTheSourceMapExactlyOnce() {
        // Arrange
        CountingErrors source = new CountingErrors(LiveListErrors.twoErrors());

        // Act
        new DiwanContractsValidationFailedException(source);

        // Assert
        assertEquals(1, source.toMapCalls);
    }

    @Test
    void snapshotOfASnapshotReturnsTheSameInstance() {
        // Arrange
        ValidationErrors snapshot =
                new DiwanContractsValidationFailedException(LiveListErrors.twoErrors()).errors();

        // Act
        ValidationErrors again = ErrorsSnapshot.of(snapshot);

        // Assert
        assertSame(snapshot, again);
    }

    @Test
    void snapshotOfAForeignErrorsIsADifferentFrozenInstance() {
        // Arrange
        LiveListErrors foreign = LiveListErrors.twoErrors();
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

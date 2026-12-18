// --- about start ---
// desc: Proves that an input value never appears in any text of a validation failure or a bag.
// outline: NoValueLeakTest, failedWith, failedAtPath, unavailable
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;
import org.junit.jupiter.api.Test;

class NoValueLeakTest {

    private static final String SECRET = "secret-value-42";

    private static final String PATH_WITH_MARKER = "a\n" + SECRET;

    private static DiwanContractsValidationFailedException failedWith(
            String field, Object value, String ruleKey) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(field, value);
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(
                ruleKey,
                Collections.<ValidationRule>singletonList(
                        new SampleRules.Failing("max", "too long")));
        Validator validator = new ReferenceFactory().make(data, rules);
        return assertThrows(DiwanContractsValidationFailedException.class, validator::validate);
    }

    private static DiwanContractsValidationFailedException failedAtPath() {
        return failedWith(PATH_WITH_MARKER, "x", "*");
    }

    private static DiwanContractsValidationFailedException failedByValue() {
        return failedWith("name", SECRET, "name");
    }

    private static DiwanContractsValidationVerifierUnavailableException unavailable() {
        ReferenceVerifier verifier = new ReferenceVerifier(value -> {
            throw new HitSourceUnreachable();
        });
        return assertThrows(DiwanContractsValidationVerifierUnavailableException.class,
                () -> verifier.verify(SECRET, 0));
    }

    private static void assertAbsent(String text) {
        assertFalse(text.contains(SECRET), "the text carries the marker");
    }

    private static void assertNoErrorText(ValidationErrors errors) {
        assertAbsent(errors.toString());
        for (String field : errors.fields()) {
            assertAbsent(errors.field(field).toString());
        }
        for (ValidationError error : errors.all()) {
            assertAbsent(error.toString());
        }
    }

    @Test
    void errorMessageOfARuleDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act
        String message = error.errors().all().get(0).message();

        // Assert
        assertAbsent(message);
    }

    @Test
    void exceptionMessageDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act
        String message = error.getMessage();

        // Assert
        assertAbsent(message);
    }

    @Test
    void exceptionToStringDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act
        String text = error.toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void snapshotFieldAndErrorTextsDoNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act and Assert
        assertNoErrorText(error.errors());
    }

    @Test
    void exceptionContextValuesDoNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act
        String text = error.context().values().toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void fullTraceOfTheExceptionDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationFailedException error = failedByValue();

        // Act and Assert
        KitFailureTrace.assertNoValue(error, SECRET);
    }

    @Test
    void verifierUnavailableMessageDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationVerifierUnavailableException error = unavailable();

        // Act
        String message = error.getMessage();

        // Assert
        assertAbsent(message);
    }

    @Test
    void verifierUnavailableContextDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationVerifierUnavailableException error = unavailable();

        // Act
        String text = error.context().toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void verifierUnavailableTraceDoesNotHoldTheInput() {
        // Arrange
        DiwanContractsValidationVerifierUnavailableException error = unavailable();

        // Act and Assert
        KitFailureTrace.assertNoValue(error, SECRET);
    }

    @Test
    void bagToStringDoesNotHoldAMessageThatCarriesTheInput() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();
        bag.add("name", SECRET);

        // Act
        String text = bag.toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void fieldPathWithNewlineAndMarkerStaysOutOfExceptionMessage() {
        // Arrange
        DiwanContractsValidationFailedException error = failedAtPath();

        // Act
        String message = error.getMessage();

        // Assert
        assertAbsent(message);
    }

    @Test
    void fieldPathWithNewlineAndMarkerStaysOutOfExceptionToString() {
        // Arrange
        DiwanContractsValidationFailedException error = failedAtPath();

        // Act
        String text = error.toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void fieldPathWithNewlineAndMarkerStaysOutOfExceptionContextValues() {
        // Arrange
        DiwanContractsValidationFailedException error = failedAtPath();

        // Act
        String text = error.context().values().toString();

        // Assert
        assertAbsent(text);
    }

    @Test
    void fieldPathWithNewlineAndMarkerStaysOutOfErrorsFieldsAndErrorTexts() {
        // Arrange
        DiwanContractsValidationFailedException error = failedAtPath();

        // Act and Assert
        assertNoErrorText(error.errors());
    }

    @Test
    void fieldPathWithNewlineAndMarkerStaysOutOfTheFullTrace() {
        // Arrange
        DiwanContractsValidationFailedException error = failedAtPath();

        // Act and Assert
        KitFailureTrace.assertNoValue(error, SECRET);
    }

    @Test
    void bagWithNewlineAndMarkerKeyKeepsTheMarkerOutOfToString() {
        // Arrange
        InMemoryMessageBag bag = new InMemoryMessageBag();
        bag.add(PATH_WITH_MARKER, "too long");

        // Act
        String text = bag.toString();

        // Assert
        assertAbsent(text);
    }
}

// --- about start ---
// desc: Tests the compiled validation and support classes for Java 17 class-file version and
// for no reflection or service-loading references, reading the class bytes without loading them.
// outline: ValidationClassFileTest, allNamedClassesAreFound, everyClassHasJava17MajorVersion,
// noClassReferencesReflectionOrServiceLoading
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.internal.ClassFiles;
import org.junit.jupiter.api.Test;

class ValidationClassFileTest {

    private static final String VALIDATION_DIR = "org/aristonis/diwan/contracts/validation/";
    private static final String SUPPORT_DIR = "org/aristonis/diwan/contracts/support/";
    private static final String MISSING_CLASS = "every named class must be on the classpath";
    private static final List<String> CLASS_NAMES = List.of(
            VALIDATION_DIR + "ValidationRule",
            VALIDATION_DIR + "Failures",
            VALIDATION_DIR + "FieldAwareRule",
            VALIDATION_DIR + "InputValues",
            VALIDATION_DIR + "DataAwareRule",
            VALIDATION_DIR + "CastAwareRule",
            VALIDATION_DIR + "CastValues",
            VALIDATION_DIR + "UncompromisedVerifier",
            VALIDATION_DIR + "Validator",
            VALIDATION_DIR + "Factory",
            VALIDATION_DIR + "ValidatesWhenResolved",
            VALIDATION_DIR + "ValidationErrors",
            VALIDATION_DIR + "FieldErrors",
            VALIDATION_DIR + "ValidationError",
            VALIDATION_DIR + "DiwanContractsValidationException",
            VALIDATION_DIR + "exception/DiwanContractsValidationFailedException",
            VALIDATION_DIR + "exception/DiwanContractsValidationAlreadyRunException",
            VALIDATION_DIR + "exception/DiwanContractsValidationVerifierUnavailableException",
            VALIDATION_DIR + "exception/DiwanContractsValidationRunInProgressException",
            VALIDATION_DIR + "exception/DiwanContractsValidationTypeRuleDuplicateException",
            VALIDATION_DIR + "exception/ErrorsSnapshot",
            VALIDATION_DIR + "exception/ErrorsSnapshot$Errors",
            VALIDATION_DIR + "exception/ErrorsSnapshot$Field",
            VALIDATION_DIR + "exception/ErrorsSnapshot$Item",
            SUPPORT_DIR + "MessageProvider",
            SUPPORT_DIR + "MessageBag",
            SUPPORT_DIR + "DiwanContractsMessageBagException",
            SUPPORT_DIR + "exception/DiwanContractsMessageEmptyException");

    @Test
    void allNamedClassesAreFound() throws IOException {
        // Arrange
        List<String> names = CLASS_NAMES;

        // Act
        Map<String, byte[]> found = ClassFiles.load(names);

        // Assert
        assertEquals(names.size(), found.size(), MISSING_CLASS);
    }

    @Test
    void everyClassHasJava17MajorVersion() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertJava17(found);
    }

    @Test
    void noClassReferencesReflectionOrServiceLoading() throws IOException {
        // Arrange
        Map<String, byte[]> found = ClassFiles.load(CLASS_NAMES);

        // Act and Assert
        assertEquals(CLASS_NAMES.size(), found.size(), MISSING_CLASS);
        ClassFiles.assertNoReflection(found);
    }
}

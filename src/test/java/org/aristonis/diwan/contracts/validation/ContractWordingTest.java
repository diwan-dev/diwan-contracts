// --- about start ---
// desc: Checks the wording of the validation contract Javadoc: the finished-sentence rule of the
// rule contract, the index grammar of the factory, the Throwable and list shape of the validator,
// the error and runtime-exception tags of the validator result methods, and the pass-through of a
// virtual machine error.
// outline: ContractWordingTest, validationRuleJavadocSaysFinishedSentence,
// factoryJavadocHasNoMessagesAndAttributes, validatorJavadocNamesThrowableAndListShape,
// validatorResultMethodsDocumentErrorAndRuntimeException, methodJavadoc, readSource,
// validatorJavadocSaysVirtualMachineErrorPassesThroughUnstored,
// factoryJavadocLimitsIndexGrammarToListsAndMatchesMapKeysByEquals
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.aristonis.diwan.contracts.validation.SourceFiles.sourceFile;
import static org.aristonis.diwan.contracts.validation.SourceFiles.typeJavadoc;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContractWordingTest {

    private static final String VALIDATION_RULE = "validation/ValidationRule";
    private static final String FACTORY = "validation/Factory";
    private static final String VALIDATOR = "validation/Validator";
    private static final String FINISHED_SENTENCE = "finished sentence";
    private static final String NEVER_NAMES = "never names";
    private static final String ATTRIBUTES_WORD = "attributes";
    private static final String ATTRIBUTE_PLACEHOLDER = ":attribute";
    private static final String INDEX_GRAMMAR = "0|[1-9][0-9]*";
    private static final String THROWABLE = "An exception or an {@link Error}";
    private static final String LIST_SHAPE = "parent maps or lists";
    private static final String ERROR_TAG = "@throws Error";
    private static final String RUNTIME_TAG = "@throws RuntimeException";
    private static final String BLOCK_START = "/**";
    private static final String BLOCK_END = "*/";
    private static final String MEMBER_INDENT = "    ";

    @Test
    void validationRuleJavadocSaysFinishedSentence() throws IOException {
        // Arrange
        String text = readSource(VALIDATION_RULE);

        // Act
        String javadoc = typeJavadoc(text);

        // Assert
        assertTrue(javadoc.contains(FINISHED_SENTENCE), "rule Javadoc lacks the finished sentence");
        assertTrue(javadoc.contains(NEVER_NAMES), "rule Javadoc lacks the value rule");
    }

    @Test
    void factoryJavadocHasNoMessagesAndAttributes() throws IOException {
        // Arrange
        String text = readSource(FACTORY);

        // Act
        String javadoc = typeJavadoc(text);

        // Assert
        assertFalse(javadoc.contains(ATTRIBUTES_WORD), "factory Javadoc names attributes");
        assertFalse(javadoc.contains(ATTRIBUTE_PLACEHOLDER), "factory Javadoc names a placeholder");
        assertTrue(javadoc.contains(INDEX_GRAMMAR), "factory Javadoc lacks the index grammar");
    }

    @Test
    void validatorJavadocNamesThrowableAndListShape() throws IOException {
        // Arrange
        String text = readSource(VALIDATOR);

        // Act
        String javadoc = typeJavadoc(text);

        // Assert
        assertTrue(javadoc.contains(THROWABLE), "validator Javadoc does not say an exception or an Error ends the run");
        assertTrue(javadoc.contains(LIST_SHAPE), "validator Javadoc lacks the list shape");
    }

    @Test
    void validatorJavadocSaysVirtualMachineErrorPassesThroughUnstored() throws IOException {
        // Arrange
        String text = readSource(VALIDATOR);

        // Act
        String javadoc = typeJavadoc(text);

        // Assert
        assertTrue(javadoc.contains("VirtualMachineError"), "validator Javadoc lacks the error");
        assertTrue(javadoc.contains("passes through"), "validator Javadoc lacks pass-through");
        assertTrue(javadoc.contains("unstored"), "validator Javadoc lacks unstored");
        assertTrue(javadoc.contains("must not be used"), "validator Javadoc lacks the reuse ban");
    }

    @Test
    void factoryJavadocLimitsIndexGrammarToListsAndMatchesMapKeysByEquals() throws IOException {
        // Arrange
        String text = readSource(FACTORY);

        // Act
        String javadoc = typeJavadoc(text).replaceAll("\\s*\\n\\s*\\*?\\s*", " ");

        // Assert
        assertTrue(javadoc.contains("applies only when the segment addresses a list"));
        assertTrue(javadoc.contains("the grammar does not apply"));
        assertTrue(javadoc.contains("matched against the map keys by"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"fails", "validate", "validated", "failed", "errors"})
    void validatorResultMethodsDocumentErrorAndRuntimeException(String methodName)
            throws IOException {
        // Arrange
        String text = readSource(VALIDATOR);

        // Act
        String javadoc = methodJavadoc(text, methodName);

        // Assert
        assertTrue(javadoc.contains(ERROR_TAG), methodName + " lacks an Error tag");
        assertTrue(javadoc.contains(RUNTIME_TAG), methodName + " lacks a RuntimeException tag");
    }

    private static String readSource(String relativeName) throws IOException {
        return Files.readString(sourceFile(relativeName), StandardCharsets.UTF_8);
    }

    private static String methodJavadoc(String text, String methodName) {
        Matcher declaration = Pattern.compile(
                "^" + MEMBER_INDENT + "[^\\s*/][^\\n]*\\b" + methodName + "\\(",
                Pattern.MULTILINE).matcher(text);
        assertTrue(declaration.find(), "no declaration of " + methodName + " in the validator");
        String beforeDeclaration = text.substring(0, declaration.start());
        int blockEnd = beforeDeclaration.lastIndexOf(BLOCK_END);
        int blockStart = blockEnd < 0 ? -1 : beforeDeclaration.lastIndexOf(BLOCK_START, blockEnd);
        assertTrue(blockStart >= 0, "no Javadoc above " + methodName + " in the validator");
        return beforeDeclaration.substring(blockStart, blockEnd + BLOCK_END.length());
    }
}

// --- about start ---
// desc: Checks the wording of the JSON contract Javadoc: the four rules of Jsonable, and the
// per-thread depth state note, the null rule, the depth limit, the precedence, the cause rule and
// the declared methods of JsonEncoder.
// outline: JsonContractWordingTest, jsonableJavadocSaysTextIsNotHtmlSafe,
// jsonableJavadocSaysCycleIsImplementersJob, jsonableJavadocSaysJsonableWinsOverArrayable,
// jsonableJavadocSaysPrettyOutputIsOnEachClass, jsonEncoderJavadocSaysOnlyStateIsPerThreadDepth,
// jsonEncoderJavadocSaysNeitherMethodReturnsNull,
// jsonEncoderJavadocWritesDepthLimitThroughConstant, jsonEncoderJavadocSaysJsonableIsWrittenFirst,
// jsonEncoderJavadocSaysCauseMessageIsNotCopied,
// jsonEncoderJavadocSaysNoRegistrationReflectionOrDiscovery,
// jsonEncoderDeclaresEncodeAndEncodePrettyReturningString, sourceOf, javadocOf, prose
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.aristonis.diwan.contracts.config.KitSources;
import org.aristonis.diwan.contracts.validation.SourceFiles;
import org.junit.jupiter.api.Test;

class JsonContractWordingTest {

    private static final String SUPPORT_PACKAGE = "support/";
    private static final String JSONABLE = "Jsonable";
    private static final String JSON_ENCODER = "JsonEncoder";
    private static final String LINE_JOIN = "\\s*\\n\\s*\\*?\\s*";
    private static final String DEPTH_LIMIT_TEXT =
            "{@link #maxDepth()} levels, {@value #DEFAULT_MAX_DEPTH}";
    private static final String JSONABLE_WINS_TEXT =
            "is written from {@link #toJson()}, not from {@link Arrayable#toMap()}";
    private static final String DEPTH_LITERAL = "512";
    private static final String DEPTH_DECLARATION = "int DEFAULT_MAX_DEPTH = 512;";
    private static final String ENCODE_DECLARATION = "String encode(Object value);";
    private static final String ENCODE_PRETTY_DECLARATION = "String encodePretty(Object value);";

    @Test
    void jsonableJavadocSaysTextIsNotHtmlSafe() throws IOException {
        // Arrange
        String typeName = JSONABLE;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("The text is not HTML-safe."),
                "Jsonable lacks: not HTML-safe");
    }

    @Test
    void jsonableJavadocSaysCycleIsImplementersJob() throws IOException {
        // Arrange
        String typeName = JSONABLE;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("is the implementer's job"),
                "Jsonable lacks: a cycle is the implementer's job");
    }

    @Test
    void jsonableJavadocSaysJsonableWinsOverArrayable() throws IOException {
        // Arrange
        String typeName = JSONABLE;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains(JSONABLE_WINS_TEXT),
                "Jsonable lacks: Jsonable wins over Arrayable");
    }

    @Test
    void jsonableJavadocSaysPrettyOutputIsOnEachClass() throws IOException {
        // Arrange
        String typeName = JSONABLE;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("Pretty output is not part of the contract."),
                "Jsonable lacks: pretty output is not part of the contract");
        assertTrue(
                javadoc.contains("A class that offers it names its own method"),
                "Jsonable lacks: pretty output is on each class");
    }

    @Test
    void jsonEncoderJavadocSaysOnlyStateIsPerThreadDepth() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("only state of an instance is a per-thread depth count"),
                "JsonEncoder lacks: the per-thread depth count is the only state");
        assertFalse(
                javadoc.contains("stateless"),
                "JsonEncoder Javadoc still says stateless");
    }

    @Test
    void jsonEncoderJavadocSaysNeitherMethodReturnsNull() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("Neither method returns {@code null}."),
                "JsonEncoder lacks: neither method returns null");
    }

    @Test
    void jsonEncoderJavadocWritesDepthLimitThroughConstant() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String text = sourceOf(typeName);
        String javadoc = prose(SourceFiles.typeJavadoc(text));

        // Assert
        assertTrue(javadoc.contains(DEPTH_LIMIT_TEXT), "JsonEncoder lacks the depth limit text");
        assertFalse(
                javadoc.contains(DEPTH_LITERAL),
                "JsonEncoder Javadoc writes 512 as a literal");
        assertTrue(
                text.contains(DEPTH_DECLARATION),
                "JsonEncoder lacks the DEFAULT_MAX_DEPTH constant");
    }

    @Test
    void jsonEncoderJavadocSaysJsonableIsWrittenFirst() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("Precedence: a value that is {@link Jsonable} is written first."),
                "JsonEncoder lacks the Jsonable precedence");
    }

    @Test
    void jsonEncoderJavadocSaysCauseMessageIsNotCopied() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("must not copy the message of a cause"),
                "JsonEncoder lacks: the cause message is not copied");
    }

    @Test
    void jsonEncoderJavadocSaysNoRegistrationReflectionOrDiscovery() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("no registration, no reflection and no discovery"),
                "JsonEncoder lacks: no registration, reflection or discovery");
    }

    @Test
    void jsonEncoderDeclaresEncodeAndEncodePrettyReturningString() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String text = sourceOf(typeName);

        // Assert
        assertTrue(text.contains(ENCODE_DECLARATION), "JsonEncoder lacks encode(Object)");
        assertTrue(text.contains(ENCODE_PRETTY_DECLARATION), "JsonEncoder lacks encodePretty");
    }

    @Test
    void jsonEncoderJavadocSaysTypeOrderAndToJsonThis() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("The type order is fixed"),
                "JsonEncoder lacks: the fixed type order");
        assertTrue(
                javadoc.contains("calls {@code value.toJson(this)}"),
                "JsonEncoder lacks: the encoder calls value.toJson(this)");
    }

    @Test
    void jsonContractJavadocSaysJsonableTextIsTrustedCodeOutput() throws IOException {
        // Arrange
        String trusted = "trusted code output";
        String glue = "never glues raw user text";

        // Act
        String jsonable = javadocOf(JSONABLE);
        String encoder = javadocOf(JSON_ENCODER);

        // Assert
        assertTrue(jsonable.contains(trusted), "Jsonable lacks: trusted code output");
        assertTrue(jsonable.contains(glue), "Jsonable lacks: no raw user text");
        assertTrue(encoder.contains(trusted), "JsonEncoder lacks: trusted code output");
        assertTrue(encoder.contains(glue), "JsonEncoder lacks: no raw user text");
    }

    @Test
    void jsonEncoderJavadocSaysDepthContextIsFirstRefusedLevel() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("nesting level of the first refused level"),
                "JsonEncoder lacks: depth is the first refused level");
        assertTrue(
                javadoc.contains("at least {@code maxDepth() + 1}"),
                "JsonEncoder lacks: at least maxDepth() + 1");
        assertTrue(
                javadoc.contains("deeper than {@link #maxDepth()} levels"),
                "JsonEncoder lacks: the failure list names maxDepth()");
    }

    @Test
    void jsonEncoderJavadocSaysFailureRules() throws IOException {
        // Arrange
        String typeName = JSON_ENCODER;

        // Act
        String javadoc = javadocOf(typeName);

        // Assert
        assertTrue(
                javadoc.contains("Every failure the encoder detects itself is one of these five"),
                "JsonEncoder lacks: the five detected codes");
        assertTrue(
                javadoc.contains("passes through unchanged"),
                "JsonEncoder lacks: user exceptions pass through");
        assertTrue(
                javadoc.contains("The library exception is kept as the cause"),
                "JsonEncoder lacks: library failure keeps the library exception as the cause");
    }

    private static String sourceOf(String typeName) throws IOException {
        return KitSources.readSource(SourceFiles.sourceFile(SUPPORT_PACKAGE + typeName));
    }

    private static String javadocOf(String typeName) throws IOException {
        return prose(SourceFiles.typeJavadoc(sourceOf(typeName)));
    }

    private static String prose(String javadoc) {
        return javadoc.replaceAll(LINE_JOIN, " ");
    }
}

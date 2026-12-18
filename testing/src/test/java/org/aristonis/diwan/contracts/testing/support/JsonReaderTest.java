// --- about start ---
// desc: Proves the strict kit reader rejects each non-RFC input by rule and never echoes input.
// outline: JsonReaderTest, rejectsInputWithRuleNameOffsetAndNoInputText,
// acceptsJsonWhitespaceAroundAWholeValue, acceptsNestingExactlyAtTheBound
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class JsonReaderTest {

    private static final String MARKER = "secret-value-42";
    private static final String BS = "\\";
    private static final int HIGH_SURROGATE = 0xD800;
    private static final int LOW_SURROGATE = 0xDC00;
    private static final int VERTICAL_TAB = 0x0B;
    private static final int CONTROL_ONE = 0x01;
    private static final int NO_BREAK_SPACE = 0x00A0;
    private static final int FORM_FEED = 0x0C;
    private static final int LINE_SEPARATOR = 0x2028;
    private static final int BYTE_ORDER_MARK = 0xFEFF;
    private static final int NUL = 0x00;
    private static final int DEEP_ARRAYS = 100_000;
    private static final int MIN_ECHO_CHECK = 4;
    private static final int MAX_ECHO_CHECK = 100;
    private static final int OVER_LONG_NUMBER = 20_001;

    private static String chr(int unit) {
        return String.valueOf((char) unit);
    }

    private static String repeat(String part, int times) {
        StringBuilder out = new StringBuilder(part.length() * times);
        for (int i = 0; i < times; i++) {
            out.append(part);
        }
        return out.toString();
    }

    private static String quoted(String body) {
        return "\"" + body + "\"";
    }

    static Stream<Arguments> rejections() {
        return Stream.of(
                Arguments.of("plus sign", "+1", "value-expected"),
                Arguments.of("leading zero", "01" + MARKER, "leading-zero"),
                Arguments.of("missing integer part", ".5", "value-expected"),
                Arguments.of("empty fraction", "1." + MARKER, "fraction-digit-expected"),
                Arguments.of("empty exponent", "1e" + MARKER, "exponent-digit-expected"),
                Arguments.of("signed empty exponent", "1e+", "exponent-digit-expected"),
                Arguments.of("minus alone", "-", "digit-expected"),
                Arguments.of("minus infinity", "-Infinity", "digit-expected"),
                Arguments.of("NaN", "NaN", "value-expected"),
                Arguments.of("Infinity", "Infinity", "value-expected"),
                Arguments.of("huge exponent", "1e999999999", "exponent-too-large"),
                Arguments.of("exponent over the bound", "1e10001", "exponent-too-large"),
                Arguments.of("negative exponent over the bound", "1e-10001",
                        "exponent-too-large"),
                Arguments.of("number over the length bound",
                        "1" + repeat("0", OVER_LONG_NUMBER), "number-too-long"),
                Arguments.of("single-quoted string", "'" + MARKER + "'", "single-quote"),
                Arguments.of("single-quoted value", "{\"a\":'" + MARKER + "'}", "single-quote"),
                Arguments.of("single-quoted key", "{'" + MARKER + "':1}", "single-quote"),
                Arguments.of("trailing comma in array", "[\"" + MARKER + "\",]", "trailing-comma"),
                Arguments.of("trailing comma in object", "{\"a\":1,}", "trailing-comma"),
                Arguments.of("leading comment", "/* " + MARKER + " */ 1", "value-expected"),
                Arguments.of("trailing comment", "1 // " + MARKER, "trailing-text"),
                Arguments.of("vertical tab before value", chr(VERTICAL_TAB) + "1",
                        "value-expected"),
                Arguments.of("vertical tab after value", "1" + chr(VERTICAL_TAB), "trailing-text"),
                Arguments.of("no-break space before value", chr(NO_BREAK_SPACE) + "1",
                        "value-expected"),
                Arguments.of("no-break space after value", "1" + chr(NO_BREAK_SPACE),
                        "trailing-text"),
                Arguments.of("form feed before value", chr(FORM_FEED) + "1", "value-expected"),
                Arguments.of("form feed after value", "1" + chr(FORM_FEED), "trailing-text"),
                Arguments.of("line separator before value", chr(LINE_SEPARATOR) + "1",
                        "value-expected"),
                Arguments.of("line separator after value", "[]" + chr(LINE_SEPARATOR),
                        "trailing-text"),
                Arguments.of("byte order mark before value", chr(BYTE_ORDER_MARK) + "1",
                        "value-expected"),
                Arguments.of("byte order mark after value", "1" + chr(BYTE_ORDER_MARK),
                        "trailing-text"),
                Arguments.of("NUL before value", chr(NUL) + "1", "value-expected"),
                Arguments.of("NUL after value", "1" + chr(NUL), "trailing-text"),
                Arguments.of("trailing text", "1 " + MARKER, "trailing-text"),
                Arguments.of("trailing text after object", "{} x", "trailing-text"),
                Arguments.of("empty text", "", "value-expected"),
                Arguments.of("only whitespace", " \t\r\n", "value-expected"),
                Arguments.of("unknown word", MARKER, "value-expected"),
                Arguments.of("unclosed array", "[1", "comma-or-end-expected"),
                Arguments.of("missing comma in array", "[\"" + MARKER + "\" 1]",
                        "comma-or-end-expected"),
                Arguments.of("missing comma in object", "{\"a\":1 \"b\":2}",
                        "comma-or-end-expected"),
                Arguments.of("array without a value", "[", "value-expected"),
                Arguments.of("object without a key", "{", "key-expected"),
                Arguments.of("number as key", "{1:2}", "key-expected"),
                Arguments.of("bare word as key", "{" + MARKER + ":1}", "key-expected"),
                Arguments.of("missing colon", "{\"" + MARKER + "\" 1}", "colon-expected"),
                Arguments.of("unterminated string", "\"" + MARKER, "unterminated-string"),
                Arguments.of("raw control character in string",
                        quoted(MARKER + chr(CONTROL_ONE)), "control-character"),
                Arguments.of("raw line feed in string", quoted(MARKER + "\n"),
                        "control-character"),
                Arguments.of("unknown escape", quoted(MARKER + BS + "x"), "unknown-escape"),
                Arguments.of("single-quote escape", quoted(BS + "'"), "unknown-escape"),
                Arguments.of("non-hex unicode escape", quoted(MARKER + BS + "u12G4"),
                        "bad-unicode-escape"),
                Arguments.of("short unicode escape", quoted(BS + "u12"), "bad-unicode-escape"),
                Arguments.of("lone high surrogate escape", quoted(MARKER + BS + "ud800"),
                        "lone-high-surrogate"),
                Arguments.of("high surrogate escape then letter", quoted(BS + "ud800x"),
                        "lone-high-surrogate"),
                Arguments.of("lone low surrogate escape", quoted(BS + "udc00"),
                        "lone-low-surrogate"),
                Arguments.of("reversed pair as escapes", quoted(BS + "udc00" + BS + "ud800"),
                        "lone-low-surrogate"),
                Arguments.of("lone high surrogate raw", quoted(chr(HIGH_SURROGATE)),
                        "lone-high-surrogate"),
                Arguments.of("lone low surrogate raw", quoted(chr(LOW_SURROGATE)),
                        "lone-low-surrogate"),
                Arguments.of("reversed pair raw",
                        quoted(chr(LOW_SURROGATE) + chr(HIGH_SURROGATE)), "lone-low-surrogate"),
                Arguments.of("100000 nested arrays", repeat("[", DEEP_ARRAYS), "nesting-too-deep"),
                Arguments.of("nested objects past the bound",
                        repeat("{\"a\":", JsonReader.MAX_NESTING + 1), "nesting-too-deep"),
                Arguments.of("arrays one past the bound",
                        repeat("[", JsonReader.MAX_NESTING + 1)
                                + repeat("]", JsonReader.MAX_NESTING + 1),
                        "nesting-too-deep"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejections")
    void rejectsInputWithRuleNameOffsetAndNoInputText(String label, String input, String rule) {
        // Arrange
        String text = input;

        // Act
        AssertionError failure = assertThrows(AssertionError.class, () -> JsonReader.read(text));

        // Assert
        String message = failure.getMessage();
        assertNotNull(message, label);
        assertTrue(message.startsWith("invalid JSON"), message);
        assertTrue(message.contains(" at offset "), message);
        assertTrue(message.endsWith(": " + rule), message);
        assertFalse(message.contains(MARKER), label);
        if (text.length() >= MIN_ECHO_CHECK && text.length() < MAX_ECHO_CHECK) {
            assertFalse(message.contains(text), label);
        }
    }

    @Test
    void rejectsATextLongerThanTheBoundBeforeReadingIt() {
        // Arrange
        String text = "1".repeat(JsonReader.MAX_TEXT_CHARS + 1);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, () -> JsonReader.read(text));

        // Assert
        assertTrue(failure.getMessage().endsWith(": text-too-long"), failure.getMessage());
    }

    @ParameterizedTest(name = "whitespace code {0} around a value is accepted")
    @ValueSource(strings = {" ", "\t", "\n", "\r"})
    void acceptsJsonWhitespaceAroundAWholeValue(String space) {
        // Arrange
        String text = space + "{}" + space;

        // Act
        JsonRead read = JsonReader.read(text);

        // Assert
        assertEquals(new LinkedHashMap<String, Object>(), read.value());
        assertTrue(read.hasWhitespaceOutsideStrings());
    }

    @Test
    void acceptsAValueFollowedByALineEndAndReportsWhitespace() {
        // Arrange
        String text = "{}\n";

        // Act
        JsonRead read = JsonReader.read(text);

        // Assert
        assertEquals(new LinkedHashMap<String, Object>(), read.value());
        assertTrue(read.hasWhitespaceOutsideStrings());
    }

    @Test
    void reportsNoWhitespaceForACompactText() {
        // Arrange
        String text = "{\"a b\":[1,\"c d\"]}";

        // Act
        JsonRead read = JsonReader.read(text);

        // Assert
        assertFalse(read.hasWhitespaceOutsideStrings());
    }

    @Test
    void reportsWhitespaceInsideAContainer() {
        // Arrange
        String text = "[1, 2]";

        // Act
        JsonRead read = JsonReader.read(text);

        // Assert
        assertTrue(read.hasWhitespaceOutsideStrings());
    }

    @Test
    void acceptsNestingExactlyAtTheBound() {
        // Arrange
        int depth = JsonReader.MAX_NESTING;
        String text = repeat("[", depth) + repeat("]", depth);

        // Act
        JsonRead read = JsonReader.read(text);

        // Assert
        assertNotNull(read.value());
    }
}

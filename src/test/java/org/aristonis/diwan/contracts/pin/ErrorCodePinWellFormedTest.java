// --- about start ---
// desc: Tests the pin kit's notEmpty, wellFormed and noDuplicateCodes checks and the problem cap.
// outline: ErrorCodePinWellFormedTest
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ErrorCodePinWellFormedTest {

    private static final String PIN_NAME = "pin-a.txt";
    private static final String NOT_EMPTY = "pin.file.notEmpty";
    private static final String WELL_FORMED = "pin.file.wellFormed";
    private static final String NO_DUPLICATES = "pin.file.noDuplicateCodes";
    private static final String GOOD_LINES =
            "pin.alpha CONFIG key\npin.beta USAGE key,type\npin.gamma INTERNAL -\n";
    private static final String NOT_PRINTABLE = "a character that is not printable ASCII";
    private static final String BAD_SPACING = "a leading, trailing or double space";
    private static final String BAD_KIND = "the kind is not an ErrorKind name";
    private static final String BAD_KEYS = "the keys are not - or comma-separated names";
    private static final int LISTED_LIMIT = 20;
    private static final int OVER_LIMIT = 25;

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.write(part, 0, part.length);
        }
        return out.toByteArray();
    }

    private static ErrorCodePin kitOver(byte[] content) {
        return new ErrorCodePin(
                ServedPin.bytes(content), PIN_NAME, PinFixtures.GoodCode.class);
    }

    private static String outcome(byte[] content, String check) {
        return PinRuns.messageOf(PinRuns.check(kitOver(content), check));
    }

    private static String expected(String check, String detail) {
        return "rule " + check + ": " + detail;
    }

    private static Arguments row(String name, byte[] content, String reason) {
        return Arguments.of(name, content, reason);
    }

    static Stream<Arguments> badLines() {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] eAcute = {(byte) 0xC3, (byte) 0xA9};
        byte[] cr = {(byte) 0x0D};
        byte[] crCrLf = {(byte) 0x0D, (byte) 0x0D, (byte) 0x0A};
        return Stream.of(
                row("lower-case kind", utf8("pin.alpha config key\n"), BAD_KIND),
                row("mixed-case kind", utf8("pin.alpha Config key\n"), BAD_KIND),
                row("unknown kind", utf8("pin.alpha FATAL key\n"), BAD_KIND),
                row("tab", utf8("pin.alpha\tCONFIG key\n"), NOT_PRINTABLE),
                row("double space", utf8("pin.alpha  CONFIG key\n"), BAD_SPACING),
                row("leading space", utf8(" pin.alpha CONFIG key\n"), BAD_SPACING),
                row("trailing space", utf8("pin.alpha CONFIG key \n"), BAD_SPACING),
                row("control char", utf8("pin.alpha CONFIG k\u0001y\n"), NOT_PRINTABLE),
                row("byte order mark", join(bom, utf8("pin.alpha CONFIG key\n")), NOT_PRINTABLE),
                row(
                        "non-ASCII",
                        join(utf8("pin.alpha CONFIG k"), eAcute, utf8("y\n")),
                        NOT_PRINTABLE),
                row(
                        "lone CR as the last byte",
                        join(utf8("pin.alpha CONFIG key"), cr),
                        NOT_PRINTABLE),
                row(
                        "CR before CRLF",
                        join(utf8("pin.alpha CONFIG key"), crCrLf),
                        NOT_PRINTABLE),
                row("missing column", utf8("pin.alpha CONFIG\n"), "expected 3 columns, found 2"),
                row(
                        "extra column",
                        utf8("pin.alpha CONFIG key more\n"),
                        "expected 3 columns, found 4"),
                row("empty key item", utf8("pin.alpha CONFIG key,,type\n"), BAD_KEYS));
    }

    @Test
    void notEmptyFailsForOnlyComments() {
        String message = outcome(utf8("# one\n\n# two\n"), NOT_EMPTY);

        assertEquals(expected(NOT_EMPTY, "the pin file holds no pin line"), message);
    }

    @Test
    void notEmptyFailsForAZeroByteFile() {
        String message = outcome(new byte[0], NOT_EMPTY);

        assertEquals(expected(NOT_EMPTY, "the pin file holds no pin line"), message);
    }

    @Test
    void notEmptyPassesForOnePinLine() {
        assertNull(outcome(utf8("# header\npin.alpha CONFIG key\n"), NOT_EMPTY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badLines")
    void badLineFailsNamingItsLine(String name, byte[] badLine, String reason) {
        byte[] content = join(utf8("# header\n"), badLine);

        assertEquals(expected(WELL_FORMED, "line 2: " + reason), outcome(content, WELL_FORMED));
    }

    @Test
    void wellFormedPassesAFileWithCrlf() {
        byte[] content = utf8("# header\r\n" + GOOD_LINES.replace("\n", "\r\n"));

        assertNull(outcome(content, WELL_FORMED));
    }

    @Test
    void wellFormedNamesEveryBadLineInOrder() {
        byte[] content = utf8("pin.alpha config key\npin.beta USAGE key,type\npin.gamma FATAL -\n");

        assertEquals(
                expected(WELL_FORMED, "line 1: " + BAD_KIND + "; line 3: " + BAD_KIND),
                outcome(content, WELL_FORMED));
    }

    @Test
    void noDuplicateCodesPassesForDistinctLines() {
        assertNull(outcome(utf8(GOOD_LINES), NO_DUPLICATES));
    }

    @Test
    void duplicateCodeInTheFileNamesBothLines() {
        String text =
                "# header\n"
                        + "pin.beta USAGE key,type\n"
                        + "# middle\n"
                        + "pin.alpha CONFIG key\n"
                        + "#\n"
                        + "pin.gamma INTERNAL -\n"
                        + "\n"
                        + "# tail\n"
                        + "pin.alpha CONFIG key\n";

        assertEquals(
                expected(NO_DUPLICATES, "code pin.alpha is on lines 4 and 9"),
                outcome(utf8(text), NO_DUPLICATES));
    }

    @Test
    void duplicateCodeAcrossTheFileDoesNotNameAKey() {
        String text = "pin.alpha CONFIG secretkey\npin.alpha CONFIG othervalue\n";

        String message = outcome(utf8(text), NO_DUPLICATES);

        assertEquals(expected(NO_DUPLICATES, "code pin.alpha is on lines 1 and 2"), message);
        assertFalse(message.contains("secretkey"), message);
        assertFalse(message.contains("othervalue"), message);
    }

    @Test
    void moreThanTwentyBadLinesAreCutWithACount() {
        String message = outcome(badKindLines(OVER_LIMIT), WELL_FORMED);

        List<String> listed = new ArrayList<>();
        for (int number = 1; number <= LISTED_LIMIT; number++) {
            listed.add("line " + number + ": " + BAD_KIND);
        }
        String rest = "; and " + (OVER_LIMIT - LISTED_LIMIT) + " more";
        String detail = String.join("; ", listed) + rest;
        assertEquals(expected(WELL_FORMED, detail), message);
    }

    @Test
    void exactlyTwentyBadLinesAreListedWithoutACount() {
        String message = outcome(badKindLines(LISTED_LIMIT), WELL_FORMED);

        assertFalse(message.contains("more"), message);
        assertEquals(LISTED_LIMIT, message.split("; ").length);
    }

    private static byte[] badKindLines(int count) {
        StringBuilder text = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            text.append("pin.c").append(i).append(" config key\n");
        }
        return utf8(text.toString());
    }
}

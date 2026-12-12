// --- about start ---
// desc: Tests the code identity checks of the pin kit: unpinned codes, removed codes and shared
// codes.
// outline: ErrorCodePinEnumChecksTest
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ErrorCodePinEnumChecksTest {

    private static final String PIN_A = "pin-a.txt";
    private static final String UNPINNED = "pin.enum.noUnpinnedCode";
    private static final String REMOVED = "pin.enum.noRemovedCode";
    private static final String KIND = "pin.enum.kind";
    private static final String CONTEXT_KEYS = "pin.enum.contextKeys";
    private static final String NO_DUPLICATES = "pin.file.noDuplicateCodes";
    private static final List<String> ENUM_CHECKS =
            Arrays.asList(UNPINNED, REMOVED, KIND, CONTEXT_KEYS);
    private static final String GOOD_LINES =
            "pin.alpha CONFIG key\npin.beta USAGE key,type\npin.gamma INTERNAL -\n";
    private static final String SECOND_LINES =
            "pin.second.one DATA table\npin.second.two TRANSIENT -\n";
    private static final String CANNOT_WRITE =
            " returns a code that cannot be written on a pin line (";
    private static final String[] BAD_CODES_SHOWN = {"#x", "", "a b", "pin.caf?"};

    @SafeVarargs
    @SuppressWarnings("varargs") // the kit copies the array
    private static ErrorCodePin kitOver(String pinText, Class<? extends ErrorCode>... enums) {
        Supplier<InputStream> pin = ServedPin.bytes(pinText.getBytes(StandardCharsets.UTF_8));
        return new ErrorCodePin(pin, PIN_A, enums);
    }

    private static String expected(String check, String detail) {
        return "rule " + check + ": " + detail;
    }

    private static String messageOf(ErrorCodePin kit, String check) {
        return PinRuns.messageOf(PinRuns.check(kit, check));
    }

    private static void assertEnumChecksPass(ErrorCodePin kit) {
        for (String name : ENUM_CHECKS) {
            assertNull(messageOf(kit, name), name);
        }
    }

    @Test
    void kotlinStyleEnumIsPinnedByCaseName() {
        ErrorCodePin kit =
                kitOver(
                        "pin.alpha CONFIG key\npin.beta USAGE key,type\n",
                        PinFixtures.KotlinStyleCode.class);

        assertEnumChecksPass(kit);
    }

    @Test
    void pinWrittenWithNameFailsNoUnpinnedCode() {
        ErrorCodePin kit =
                kitOver("A CONFIG key\nB USAGE key,type\n", PinFixtures.KotlinStyleCode.class);

        assertEquals(
                expected(
                        UNPINNED,
                        "code pin.alpha has no pin line; code pin.beta has no pin line"),
                messageOf(kit, UNPINNED));
        assertEquals(
                expected(
                        REMOVED,
                        "line 1 code A has no enum constant; line 2 code B has no enum constant"),
                messageOf(kit, REMOVED));
    }

    @Test
    void everyPinLineHasItsConstantSoNoRemovedCodePasses() {
        ErrorCodePin kit = kitOver(GOOD_LINES, PinFixtures.GoodCode.class);

        assertNull(messageOf(kit, REMOVED));
        assertNull(messageOf(kit, UNPINNED));
    }

    @Test
    void twoConstantsWithOneCodeFailNoDuplicateCodes() {
        ErrorCodePin kit = kitOver("pin.twin CONFIG key\n", PinFixtures.TwinCode.class);

        assertEquals(
                expected(NO_DUPLICATES, "code pin.twin is returned by constants 1 and 2"),
                messageOf(kit, NO_DUPLICATES));
        assertEnumChecksPass(kit);
    }

    @Test
    void constantsWithDistinctCodesPassTheEnumHalfOfNoDuplicateCodes() {
        ErrorCodePin kit = kitOver(GOOD_LINES, PinFixtures.GoodCode.class);

        assertNull(messageOf(kit, NO_DUPLICATES));
    }

    @Test
    void newConstantWithoutALineFails() {
        ErrorCodePin kit =
                kitOver(
                        "pin.alpha CONFIG key\npin.beta USAGE key,type\n",
                        PinFixtures.GoodCode.class);

        assertEquals(
                expected(UNPINNED, "code pin.gamma has no pin line"), messageOf(kit, UNPINNED));
        assertNull(messageOf(kit, REMOVED));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void badCodeNeverReachesAPinLine(int index) {
        ErrorCodePin kit = kitOver("# no pin line\n", PinFixtures.BadCodeCode.class);

        String message = messageOf(kit, UNPINNED);

        String fragment =
                "constant "
                        + (index + 1)
                        + " of "
                        + PinFixtures.BadCodeCode.class.getName()
                        + CANNOT_WRITE
                        + BAD_CODES_SHOWN[index]
                        + ")";
        assertTrue(message.startsWith("rule " + UNPINNED + ": "), message);
        assertTrue(message.contains(fragment), message);
        assertNull(messageOf(kit, REMOVED));
    }

    @Test
    void nullCodeFailsNoUnpinnedCodeShowingNull() {
        ErrorCodePin kit = kitOver("pin.present CONFIG -\n", PinFixtures.NullCode.class);

        assertEquals(
                expected(
                        UNPINNED,
                        "constant 2 of "
                                + PinFixtures.NullCode.class.getName()
                                + CANNOT_WRITE
                                + "null)"),
                messageOf(kit, UNPINNED));
        assertNull(messageOf(kit, REMOVED));
    }

    @Test
    void sameCodeInTwoEnumClassesFailsNoDuplicateCodesNamingBothPositions() {
        ErrorCodePin kit =
                kitOver(
                        GOOD_LINES,
                        PinFixtures.GoodCode.class,
                        PinFixtures.CrossDuplicateCode.class);

        assertEquals(
                expected(NO_DUPLICATES, "code pin.alpha is returned by constants 1 and 4"),
                messageOf(kit, NO_DUPLICATES));
    }

    @Test
    void lineWithoutAConstantFailsNamingLineAndCode() {
        ErrorCodePin kit = kitOver(GOOD_LINES + "pin.old CONFIG -\n", PinFixtures.GoodCode.class);

        assertEquals(
                expected(REMOVED, "line 4 code pin.old has no enum constant"),
                messageOf(kit, REMOVED));
        assertNull(messageOf(kit, UNPINNED));
    }

    @Test
    void twoEnumsTogetherAreBothChecked() {
        ErrorCodePin whole =
                kitOver(
                        GOOD_LINES + SECOND_LINES,
                        PinFixtures.GoodCode.class,
                        PinFixtures.SecondCode.class);
        ErrorCodePin missingSecond =
                kitOver(
                        GOOD_LINES + "pin.second.one DATA table\n",
                        PinFixtures.GoodCode.class,
                        PinFixtures.SecondCode.class);
        ErrorCodePin missingFirst =
                kitOver(
                        GOOD_LINES,
                        PinFixtures.GoodCode.class,
                        PinFixtures.SecondCode.class);

        assertEnumChecksPass(whole);
        assertEquals(
                expected(UNPINNED, "code pin.second.two has no pin line"),
                messageOf(missingSecond, UNPINNED));
        assertEquals(
                expected(
                        UNPINNED,
                        "code pin.second.one has no pin line; "
                                + "code pin.second.two has no pin line"),
                messageOf(missingFirst, UNPINNED));
    }

    @Test
    void lineOfTheSecondEnumIsRemovedWhenOnlyTheFirstEnumIsGiven() {
        ErrorCodePin kit = kitOver(GOOD_LINES + SECOND_LINES, PinFixtures.GoodCode.class);

        assertEquals(
                expected(
                        REMOVED,
                        "line 4 code pin.second.one has no enum constant; "
                                + "line 5 code pin.second.two has no enum constant"),
                messageOf(kit, REMOVED));
    }

    @Test
    void reorderedPinLinesStillPass() {
        ErrorCodePin kit =
                kitOver(
                        "pin.gamma INTERNAL -\npin.alpha CONFIG key\npin.beta USAGE key,type\n",
                        PinFixtures.GoodCode.class);

        assertEnumChecksPass(kit);
        assertNull(messageOf(kit, NO_DUPLICATES));
    }

    @Test
    void everyPinCheckPassesForTheGoodFixture() {
        Supplier<InputStream> pin =
                () -> ErrorCodePinEnumChecksTest.class.getResourceAsStream(PIN_A);
        ErrorCodePin kit = new ErrorCodePin(pin, PIN_A, PinFixtures.GoodCode.class);
        List<ContractCheck> checks = kit.checks();

        assertEquals(Collections.emptySet(), PinRuns.failedNames(checks));
        assertDoesNotThrow(kit::verifyAll);
    }
}

// --- about start ---
// desc: Tests the pin kit checks on the kind, the context keys and the extra columns of a code.
// outline: ErrorCodePinValueChecksTest
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the three value checks of the pin kit. The keys are compared by position and never sorted,
 * so an enum whose {@code contextKeys()} comes from {@code Set.of} is a defect of that enum: its
 * iteration order is not stable. No fixture here uses {@code Set.of}, because such a test would
 * pass or fail by chance.
 */
class ErrorCodePinValueChecksTest {

    private static final String KIND = "pin.enum.kind";
    private static final String KEYS = "pin.enum.contextKeys";
    private static final String COLUMNS = "pin.enum.extraColumns";
    private static final String WELL_FORMED = "pin.file.wellFormed";
    private static final String COLUMN_NAME = "owner";
    private static final String GOOD_LINES =
            "pin.alpha CONFIG key\npin.beta USAGE key,type\npin.gamma INTERNAL -\n";
    private static final String COLUMN_LINES =
            "pin.none DATA - NONE\npin.one DATA key ONE\npin.two DATA key,type TWO\n";
    private static final String KEY_PROBLEM = ": the context key at position 1 "
            + "cannot be written on a pin line";

    private static ErrorCodePin kit(String text, Class<? extends ErrorCode> enumClass) {
        byte[] content = text.getBytes(StandardCharsets.UTF_8);
        return new ErrorCodePin(ServedPin.bytes(content), "pin.txt", enumClass);
    }

    private static ErrorCodePin columnKit(String text) {
        return kit(text, PinFixtures.ColumnCode.class)
                .withColumn(COLUMN_NAME, code -> code.caseName());
    }

    private static String outcome(ErrorCodePin kit, String name) {
        return PinRuns.messageOf(PinRuns.check(kit, name));
    }

    private static String expected(String check, String detail) {
        return "rule " + check + ": " + detail;
    }

    private static Set<String> names(List<ContractCheck> checks) {
        Set<String> names = new HashSet<>();
        for (ContractCheck check : checks) {
            names.add(check.name());
        }
        return names;
    }

    private static Set<String> setOf(String... names) {
        return new HashSet<>(Arrays.asList(names));
    }

    @Test
    void kindThatMatchesThePinPasses() {
        ErrorCodePin kit = kit(GOOD_LINES, PinFixtures.GoodCode.class);

        assertNull(outcome(kit, KIND));
    }

    @Test
    void kindChangedInTheEnumOnlyFails() {
        ErrorCodePin kit = kit("pin.alpha CONFIG key\n", PinFixtures.MovedKindCode.class);

        assertEquals(
                expected(KIND, "line 1 code pin.alpha: pinned kind CONFIG, enum kind USAGE"),
                outcome(kit, KIND));
        assertNull(outcome(kit, KEYS));
    }

    @Test
    void kindFailureCountsCommentLinesAndNamesEachChangedCode() {
        String text = "# header\n\npin.alpha CONFIG key\n# gap\npin.beta INTERNAL key,type\n";
        ErrorCodePin kit = kit(text, PinFixtures.GoodCode.class);

        assertEquals(
                expected(KIND, "line 5 code pin.beta: pinned kind INTERNAL, enum kind USAGE"),
                outcome(kit, KIND));
    }

    @Test
    void sameKeysInDeclarationOrderPass() {
        ErrorCodePin kit = kit(GOOD_LINES, PinFixtures.GoodCode.class);

        assertNull(outcome(kit, KEYS));
    }

    @Test
    void keyAddedRemovedRenamedOrMovedFails() {
        String added = outcome(
                kit("pin.alpha CONFIG key\n", PinFixtures.WiderKeysCode.class), KEYS);
        String removed = outcome(
                kit("pin.alpha CONFIG key,extra\n", PinFixtures.GoodCode.class), KEYS);
        String renamed = outcome(
                kit("pin.alpha CONFIG other\n", PinFixtures.GoodCode.class), KEYS);
        String moved = outcome(
                kit("pin.beta USAGE key,type\n", PinFixtures.ReorderedKeysCode.class), KEYS);

        assertEquals(difference("pin.alpha", 1, 2, 2), added);
        assertEquals(difference("pin.alpha", 2, 1, 2), removed);
        assertEquals(difference("pin.alpha", 1, 1, 1), renamed);
        assertEquals(difference("pin.beta", 2, 2, 1), moved);
    }

    private static String difference(String code, int pinned, int actual, int position) {
        return expected(
                KEYS,
                "line 1 code " + code + ": context keys differ (pinned " + pinned + ", enum "
                        + actual + ", first difference at position " + position + ")");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "pin.empty", "pin.blank", "pin.nullkey", "pin.space", "pin.comma", "pin.dash",
        "pin.nonascii"
    })
    void unwritableKeyFailsNamingCodeAndPositionNotTheText(String code) {
        ErrorCodePin kit = kit("# nothing pinned\n", PinFixtures.BadKeysCode.class);

        String message = outcome(kit, KEYS);

        assertTrue(message.contains("code " + code + KEY_PROBLEM), message);
        assertFalse(message.contains("a,b"), message);
        assertFalse(message.contains("a b"), message);
        assertFalse(message.contains("caf"), message);
    }

    @Test
    void everyUnwritableKeyIsListedInDeclarationOrderAndTheLegalOneIsNot() {
        ErrorCodePin kit = kit("# nothing pinned\n", PinFixtures.BadKeysCode.class);

        List<String> problems = new ArrayList<>();
        for (String code : Arrays.asList("empty", "blank", "nullkey", "space", "comma", "dash",
                "nonascii")) {
            problems.add("code pin." + code + KEY_PROBLEM);
        }
        assertEquals(expected(KEYS, String.join("; ", problems)), outcome(kit, KEYS));
    }

    @Test
    void legalKeyThatDiffersFromThePinIsNeverShown() {
        ErrorCodePin kit = kit("pin.secret CONFIG other\n", PinFixtures.BadKeysCode.class);

        String message = outcome(kit, KEYS);

        assertTrue(
                message.contains(
                        "line 1 code pin.secret: context keys differ (pinned 1, enum 1, "
                                + "first difference at position 1)"),
                message);
        assertFalse(message.contains("SECRET-123"), message);
        assertFalse(message.contains("other"), message);
    }

    @Test
    void reorderedKeysFail() {
        ErrorCodePin kit = kit("pin.beta USAGE key,type\n", PinFixtures.ReorderedKeysCode.class);

        assertEquals(
                expected(
                        KEYS,
                        "line 1 code pin.beta: context keys differ (pinned 2, enum 2, "
                                + "first difference at position 1)"),
                outcome(kit, KEYS));
        assertNull(outcome(kit("pin.beta USAGE type,key\n", PinFixtures.ReorderedKeysCode.class),
                KEYS));
    }

    @Test
    void pureCountDifferenceReportsShorterLengthPlusOne() {
        ErrorCodePin wider = kit("pin.alpha CONFIG key\n", PinFixtures.WiderKeysCode.class);
        ErrorCodePin none = kit("pin.alpha CONFIG -\n", PinFixtures.GoodCode.class);

        assertEquals(difference("pin.alpha", 1, 2, 2), outcome(wider, KEYS));
        assertEquals(difference("pin.alpha", 0, 1, 1), outcome(none, KEYS));
    }

    @ResourceLock("pin.CountingKeysCode.keyReads")
    @Test
    void contextKeysAreReadOncePerConstantPerCheck() {
        ErrorCodePin kit = kit("pin.only CONFIG key\n", PinFixtures.CountingKeysCode.class);
        int constants = PinFixtures.CountingKeysCode.values().length;
        PinFixtures.CountingKeysCode.resetKeyReads();

        String keysOutcome = outcome(kit, KEYS);

        assertNull(keysOutcome);
        assertEquals(constants, PinFixtures.CountingKeysCode.keyReads());
        PinFixtures.CountingKeysCode.resetKeyReads();
        assertEquals(Collections.<String>emptySet(), PinRuns.failedNames(kit.checks()));
        assertEquals(constants, PinFixtures.CountingKeysCode.keyReads());
    }

    @Test
    void constantBodyEnumIsJudgedByWhatItsConstantsReport() {
        ErrorCodePin good = kit("pin.left CONFIG -\npin.right USAGE -\n",
                PinFixtures.BodyCode.class);
        ErrorCodePin moved = kit("pin.left USAGE -\npin.right USAGE -\n",
                PinFixtures.BodyCode.class);

        assertEquals(Collections.<String>emptySet(), PinRuns.failedNames(good.checks()));
        assertEquals(
                expected(KIND, "line 1 code pin.left: pinned kind USAGE, enum kind CONFIG"),
                outcome(moved, KIND));
    }

    @Test
    void noKeysIsPinnedAsADashAndPasses() {
        ErrorCodePin kit = kit("pin.gamma INTERNAL -\n", PinFixtures.GoodCode.class);

        assertNull(outcome(kit, KEYS));
    }

    @Test
    void columnThatMatchesThePinPasses() {
        assertNull(outcome(columnKit(COLUMN_LINES), COLUMNS));
    }

    @Test
    void wrongExtraColumnFailsNamingTheColumnNotTheValue() {
        String text = "# header\npin.none DATA - NONE\npin.one DATA key WRONGVALUE\n"
                + "pin.two DATA key,type TWO\n";

        String message = outcome(columnKit(text), COLUMNS);

        assertEquals(expected(COLUMNS, "line 3 code pin.one: column owner differs"), message);
        assertFalse(message.contains("WRONGVALUE"), message);
        assertFalse(message.contains("ONE"), message);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "a b"})
    void unwritableColumnValueFails(String value) {
        ErrorCodePin kit = kit(COLUMN_LINES, PinFixtures.ColumnCode.class)
                .withColumn(COLUMN_NAME, code -> value);

        String message = outcome(kit, COLUMNS);

        String problem = ": the value of column owner cannot be written on a pin line";
        assertEquals(
                expected(
                        COLUMNS,
                        "code pin.none" + problem + "; code pin.one" + problem
                                + "; code pin.two" + problem),
                message);
        assertFalse(message.contains("a b"), message);
    }

    @Test
    void kitWithoutAColumnHasNoExtraColumnCheck() {
        ErrorCodePin plain = kit(GOOD_LINES, PinFixtures.GoodCode.class);
        ErrorCodePin withColumn = plain.withColumn(COLUMN_NAME, code -> "x");

        assertFalse(names(plain.checks()).contains(COLUMNS));
        assertEquals(8, plain.checks().size());
        assertEquals(9, withColumn.checks().size());
        assertEquals(COLUMNS, withColumn.checks().get(8).name());
    }

    @Test
    void pinWithoutTheExtraColumnPassesTheKitWithoutItAndFailsTheOneWithIt() {
        String threeColumns = "pin.none DATA -\npin.one DATA key\npin.two DATA key,type\n";
        ErrorCodePin plain = kit(threeColumns, PinFixtures.ColumnCode.class);
        ErrorCodePin withColumn = plain.withColumn(COLUMN_NAME, code -> code.caseName());

        assertEquals(Collections.<String>emptySet(), PinRuns.failedNames(plain.checks()));
        assertEquals(setOf(WELL_FORMED), PinRuns.failedNames(withColumn.checks()));
        assertEquals(
                expected(
                        WELL_FORMED,
                        "line 1: expected 4 columns, found 3; line 2: expected 4 columns, "
                                + "found 3; line 3: expected 4 columns, found 3"),
                outcome(withColumn, WELL_FORMED));
    }

    @Test
    void pinWithTheExtraColumnFailsTheKitWithoutItOnTheFileCheckOnly() {
        ErrorCodePin plain = kit(COLUMN_LINES, PinFixtures.ColumnCode.class);

        assertEquals(setOf(WELL_FORMED), PinRuns.failedNames(plain.checks()));
    }
}

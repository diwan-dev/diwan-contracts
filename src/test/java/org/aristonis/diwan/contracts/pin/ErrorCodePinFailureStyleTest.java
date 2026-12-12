// --- about start ---
// desc: Tests the shape of pin kit failures: the rule prefix, the combined count and value-free
// text.
// outline: ErrorCodePinFailureStyleTest, LeakyCode, NullKindCode, ThrowingCode, ThrowingKindCode,
// ThrowingKeysCode
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ErrorCodePinFailureStyleTest {

    private static final String PIN_A = "pin-a.txt";
    private static final String UNPINNED = "pin.enum.noUnpinnedCode";
    private static final String KIND = "pin.enum.kind";
    private static final String CONTEXT_KEYS = "pin.enum.contextKeys";
    private static final String EXTRA_COLUMNS = "pin.enum.extraColumns";
    private static final String NO_DUPLICATES = "pin.file.noDuplicateCodes";
    private static final String KEY_SECRET = "SECRET-123";
    private static final String COLUMN_SECRET = "TOKEN-456";
    private static final String MEMBER_SECRET = "SECRET-789";
    private static final String NAMED_RESOURCE = "x/y/pin.txt";
    private static final String THREW_ILLEGAL_STATE = "threw java.lang.IllegalStateException";
    private static final String GOOD_LINES =
            "pin.alpha CONFIG key\npin.beta USAGE key,type\npin.gamma INTERNAL -\n";

    private static byte[] bytesOf(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static ErrorCodePin kitOver(String pinText, Class<? extends ErrorCode> type) {
        return new ErrorCodePin(ServedPin.bytes(bytesOf(pinText)), PIN_A, type);
    }

    private static String line(String check, String detail) {
        return "rule " + check + ": " + detail;
    }

    private static AssertionError failureOf(ContractCheck check) {
        try {
            check.run();
        } catch (AssertionError failure) {
            return failure;
        }
        throw new IllegalStateException("the check " + check.name() + " did not fail");
    }

    private static AssertionError verifyAllFailure(ErrorCodePin kit) {
        return assertThrows(AssertionError.class, kit::verifyAll);
    }

    private static String allText(Throwable start) {
        StringBuilder text = new StringBuilder();
        Map<Throwable, Boolean> seen = new IdentityHashMap<>();
        collect(start, text, seen);
        return text.toString();
    }

    private static void collect(Throwable link, StringBuilder text, Map<Throwable, Boolean> seen) {
        if (link == null || seen.put(link, Boolean.TRUE) != null) {
            return;
        }
        text.append(link.getMessage()).append('\n');
        collect(link.getCause(), text, seen);
        for (Throwable suppressed : link.getSuppressed()) {
            collect(suppressed, text, seen);
        }
    }

    private static void assertNoneOf(String text, String... forbidden) {
        for (String each : forbidden) {
            assertFalse(text.contains(each), "the failure text holds " + each);
        }
    }

    private static List<String> failureMessages(AssertionError combined) {
        List<String> messages = new ArrayList<>();
        for (Throwable each : combined.getSuppressed()) {
            messages.add(each.getMessage());
        }
        return messages;
    }

    @Test
    void failureMessageStartsWithRuleName() {
        ErrorCodePin kit = kitOver("pin.alpha CONFIG key\nbad line\n", PinFixtures.GoodCode.class);
        int failed = 0;

        for (ContractCheck check : kit.checks()) {
            try {
                check.run();
            } catch (AssertionError failure) {
                failed++;
                assertTrue(
                        failure.getMessage().startsWith("rule " + check.name() + ": "),
                        failure.getMessage());
            }
        }

        assertTrue(failed >= 3, "expected several broken rules but only " + failed + " failed");
        assertEquals(
                line(UNPINNED, "code pin.beta has no pin line; code pin.gamma has no pin line"),
                failureOf(PinRuns.check(kit, UNPINNED)).getMessage());
    }

    @Test
    void verifyAllRunsEveryCheckAndCountsFailures() {
        String pin = "pin.alpha USAGE key\npin.beta USAGE key,type\n";
        ErrorCodePin kit = kitOver(pin, PinFixtures.GoodCode.class);

        AssertionError combined = verifyAllFailure(kit);

        String first = line(UNPINNED, "code pin.gamma has no pin line");
        String second =
                line(KIND, "line 1 code pin.alpha: pinned kind USAGE, enum kind CONFIG");
        assertEquals("2 of 8 pin rules failed:\n" + first + "\n" + second, combined.getMessage());
        assertEquals(2, combined.getSuppressed().length);
        assertEquals(Arrays.asList(first, second), failureMessages(combined));
    }

    @Test
    void verifyAllCountsTheColumnCheckInItsTotal() {
        ErrorCodePin kit =
                kitOver(GOOD_LINES.replace("\n", " x\n"), PinFixtures.GoodCode.class)
                        .withColumn("extra", code -> "y");

        AssertionError combined = verifyAllFailure(kit);

        assertEquals(
                "1 of 9 pin rules failed:\n"
                        + line(
                                EXTRA_COLUMNS,
                                "line 1 code pin.alpha: column extra differs; "
                                        + "line 2 code pin.beta: column extra differs; "
                                        + "line 3 code pin.gamma: column extra differs"),
                combined.getMessage());
    }

    @Test
    void noFailureTextHoldsAKeyValueAColumnValueOrAPath(@TempDir Path directory) {
        assertLeakyKeyAndColumnStayOut();
        assertReadFailureKeepsOnlyTheResourceName();
        assertAbsolutePathStaysOut(directory);
    }

    private static void assertLeakyKeyAndColumnStayOut() {
        ErrorCodePin kit =
                kitOver("pin.k CONFIG key other\n", LeakyCode.class)
                        .withColumn("extra", code -> COLUMN_SECRET);

        AssertionError combined = verifyAllFailure(kit);

        String keys =
                line(
                        CONTEXT_KEYS,
                        "line 1 code pin.k: context keys differ (pinned 1, enum 1, "
                                + "first difference at position 1)");
        String column = line(EXTRA_COLUMNS, "line 1 code pin.k: column extra differs");
        assertEquals("2 of 9 pin rules failed:\n" + keys + "\n" + column, combined.getMessage());
        assertNoneOf(allText(combined), KEY_SECRET, COLUMN_SECRET, "/");
    }

    private static void assertReadFailureKeepsOnlyTheResourceName() {
        ErrorCodePin kit =
                new ErrorCodePin(
                        ServedPin.throwingOnRead(), NAMED_RESOURCE, PinFixtures.GoodCode.class);

        AssertionError combined = verifyAllFailure(kit);

        String text = allText(combined);
        assertTrue(text.contains(line("pin.file.present", "cannot read " + NAMED_RESOURCE)));
        assertNoneOf(text, "SECRET", "/home");
        assertFalse(text.replace(NAMED_RESOURCE, "").contains("/"), text);
    }

    private static void assertAbsolutePathStaysOut(Path directory) {
        Path missing = directory.resolve("gone-pin.txt");
        Supplier<InputStream> opening =
                () -> {
                    try {
                        return new FileInputStream(missing.toFile());
                    } catch (FileNotFoundException failure) {
                        throw new UncheckedIOException(failure);
                    }
                };
        ErrorCodePin kit = new ErrorCodePin(opening, PIN_A, PinFixtures.GoodCode.class);

        AssertionError combined = verifyAllFailure(kit);

        String text = allText(combined);
        assertTrue(text.contains(line("pin.file.present", "cannot read " + PIN_A)));
        assertNoneOf(text, directory.toString(), "gone-pin.txt");
        assertFalse(text.replace(PIN_A, "").contains("/"), text);
    }

    @Test
    void closeThatThrowsGivesCannotReadWithoutTheThrownText() {
        ErrorCodePin kit =
                new ErrorCodePin(
                        ServedPin.throwingOnClose(bytesOf(GOOD_LINES)),
                        NAMED_RESOURCE,
                        PinFixtures.GoodCode.class);

        AssertionError combined = verifyAllFailure(kit);

        String text = allText(combined);
        assertTrue(text.contains(line("pin.file.present", "cannot read " + NAMED_RESOURCE)));
        assertNoneOf(text, "SECRET", "/home");
        assertFalse(text.replace(NAMED_RESOURCE, "").contains("/"), text);
        assertEquals(
                line("pin.file.present", "cannot read " + NAMED_RESOURCE),
                failureOf(PinRuns.check(kit, "pin.file.present")).getMessage());
    }

    @Test
    void plannedChangeEditedTogetherPasses() {
        AtomicReference<byte[]> pin = new AtomicReference<>(bytesOf("pin.alpha CONFIG key\n"));
        ErrorCodePin kit =
                new ErrorCodePin(ServedPin.changing(pin), PIN_A, PinFixtures.MovedKindCode.class);
        assertThrows(AssertionError.class, kit::verifyAll);

        pin.set(bytesOf("pin.alpha USAGE key\n"));

        assertDoesNotThrow(kit::verifyAll);
        ErrorCodePin widened =
                kitOver("pin.alpha CONFIG key,extra\n", PinFixtures.WiderKeysCode.class);
        assertDoesNotThrow(widened::verifyAll);
    }

    @Test
    void enumEditedWithoutThePinLineFails() {
        ErrorCodePin movedKind = kitOver("pin.alpha CONFIG key\n", PinFixtures.MovedKindCode.class);
        ErrorCodePin widerKeys = kitOver("pin.alpha CONFIG key\n", PinFixtures.WiderKeysCode.class);
        ErrorCodePin newConstant =
                kitOver("pin.second.one DATA table\n", PinFixtures.SecondCode.class);

        assertEquals(
                "1 of 8 pin rules failed:\n"
                        + line(KIND, "line 1 code pin.alpha: pinned kind CONFIG, enum kind USAGE"),
                verifyAllFailure(movedKind).getMessage());
        assertEquals(
                "1 of 8 pin rules failed:\n"
                        + line(
                                CONTEXT_KEYS,
                                "line 1 code pin.alpha: context keys differ (pinned 1, enum 2, "
                                        + "first difference at position 2)"),
                verifyAllFailure(widerKeys).getMessage());
        assertEquals(
                "1 of 8 pin rules failed:\n"
                        + line(UNPINNED, "code pin.second.two has no pin line"),
                verifyAllFailure(newConstant).getMessage());
    }

    @Test
    void nullKindOfAConstantEndsAsAThrewFailure() {
        ErrorCodePin kit = kitOver("pin.n CONFIG -\n", NullKindCode.class);

        AssertionError failure = failureOf(PinRuns.check(kit, KIND));

        assertEquals(line(KIND, "threw java.lang.NullPointerException"), failure.getMessage());
        assertEquals(Collections.singleton(KIND), PinRuns.failedNames(kit.checks()));
    }

    @Test
    void foreignExceptionFromAMemberStaysValueFree() {
        assertThrewValueFree(
                failureOf(PinRuns.check(kitOver("pin.k CONFIG -\n", ThrowingKindCode.class), KIND)),
                KIND);
        assertThrewValueFree(
                failureOf(
                        PinRuns.check(
                                kitOver("pin.s CONFIG -\n", ThrowingKeysCode.class),
                                CONTEXT_KEYS)),
                CONTEXT_KEYS);
        ErrorCodePin column =
                kitOver(GOOD_LINES.replace("\n", " x\n"), PinFixtures.GoodCode.class)
                        .withColumn(
                                "extra",
                                code -> {
                                    throw new IllegalStateException(MEMBER_SECRET);
                                });
        assertThrewValueFree(failureOf(PinRuns.check(column, EXTRA_COLUMNS)), EXTRA_COLUMNS);
    }

    @Test
    void foreignExceptionFromCodeFailsEveryCheckThatReadsIt() {
        ErrorCodePin kit = kitOver("pin.t CONFIG -\n", ThrowingCode.class);
        Set<String> failed = new LinkedHashSet<>();

        for (ContractCheck check : kit.checks()) {
            if (PinRuns.messageOf(check) != null) {
                failed.add(check.name());
                assertThrewValueFree(failureOf(check), check.name());
            }
        }

        assertEquals(
                new LinkedHashSet<>(
                        Arrays.asList(
                                NO_DUPLICATES,
                                UNPINNED,
                                "pin.enum.noRemovedCode",
                                KIND,
                                CONTEXT_KEYS)),
                failed);
        assertNoneOf(allText(verifyAllFailure(kit)), MEMBER_SECRET);
    }

    private static void assertThrewValueFree(AssertionError failure, String check) {
        assertEquals(line(check, THREW_ILLEGAL_STATE), failure.getMessage());
        Throwable cause = failure.getCause();
        assertEquals(THREW_ILLEGAL_STATE, cause.getMessage());
        assertNull(cause.getCause());
        assertEquals(0, cause.getSuppressed().length);
        assertNoneOf(allText(failure), MEMBER_SECRET);
    }

    /** A constant whose context key looks like a secret. */
    enum LeakyCode implements ErrorCode {
        K;

        private final PinFixtures.Shape shape =
                new PinFixtures.Shape("k", ErrorKind.CONFIG, KEY_SECRET);

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }
    }

    /** A constant whose kind is null. */
    enum NullKindCode implements ErrorCode {
        N;

        private final PinFixtures.Shape shape = new PinFixtures.Shape("n", (ErrorKind) null);

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }
    }

    /** A constant whose code throws a foreign exception that carries a text. */
    enum ThrowingCode implements ErrorCode {
        T;

        private final PinFixtures.Shape shape = new PinFixtures.Shape("t", ErrorKind.CONFIG);

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            throw new IllegalStateException(MEMBER_SECRET);
        }
    }

    /** A constant whose kind throws a foreign exception that carries a text. */
    enum ThrowingKindCode implements ErrorCode {
        K;

        private final PinFixtures.Shape shape = new PinFixtures.Shape("k", ErrorKind.CONFIG);

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            throw new IllegalStateException(MEMBER_SECRET);
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }
    }

    /** A constant whose context keys throw a foreign exception that carries a text. */
    enum ThrowingKeysCode implements ErrorCode {
        S;

        private final PinFixtures.Shape shape = new PinFixtures.Shape("s", ErrorKind.CONFIG);

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            throw new IllegalStateException(MEMBER_SECRET);
        }
    }
}

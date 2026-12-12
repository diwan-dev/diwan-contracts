// --- about start ---
// desc: Tests how the pin kit reads its file: the supplier, UTF-8, line numbers and failures.
// outline: ErrorCodePinFileChecksTest
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;

class ErrorCodePinFileChecksTest {

    private static final String PIN_A = "pin-a.txt";
    private static final String PIN_B = "pin-b.txt";
    private static final String PRESENT = "pin.file.present";
    private static final String NOT_EMPTY = "pin.file.notEmpty";
    private static final String WELL_FORMED = "pin.file.wellFormed";
    private static final String NO_DUPLICATES = "pin.file.noDuplicateCodes";
    private static final String UNAVAILABLE = "pin file unavailable";
    private static final String LEAKED_PATH = "/home";
    private static final List<String> FILE_CHECKS =
            Arrays.asList(PRESENT, NOT_EMPTY, WELL_FORMED, NO_DUPLICATES);
    private static final String GOOD_LINES =
            "pin.alpha CONFIG key\npin.beta USAGE key,type\npin.gamma INTERNAL -\n";

    private static ErrorCodePin kitOver(Supplier<? extends InputStream> pin, String name) {
        return new ErrorCodePin(pin, name, PinFixtures.GoodCode.class);
    }

    private static ErrorCodePin kitOverText(String text) {
        return kitOver(ServedPin.bytes(text.getBytes(StandardCharsets.UTF_8)), PIN_A);
    }

    private static ErrorCodePin kitWithColumnOver(
            Supplier<? extends InputStream> pin, String name) {
        return kitOver(pin, name).withColumn("extra", code -> "x");
    }

    private static Supplier<InputStream> resource(String name) {
        return () -> ErrorCodePinFileChecksTest.class.getResourceAsStream(name);
    }

    private static String expected(String check, String detail) {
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

    private static void assertNothingLeaks(AssertionError failure) {
        Throwable link = failure;
        while (link != null) {
            String text = String.valueOf(link.getMessage());
            assertFalse(text.contains("SECRET"), text);
            assertFalse(text.contains(LEAKED_PATH), text);
            link = link.getCause();
        }
    }

    private static void assertFileChecksPass(ErrorCodePin kit) {
        for (String name : FILE_CHECKS) {
            assertNull(PinRuns.messageOf(PinRuns.check(kit, name)), name);
        }
    }

    @Test
    void supplierIsCalledInsideEachCheckAndTheStreamIsReadAsUtf8AndClosed() {
        ServedPin.Counting served =
                ServedPin.counting("pin.alpha CONFIG k\u00e9y\n".getBytes(StandardCharsets.UTF_8));
        ErrorCodePin kit = kitOver(served, PIN_A);
        kit.checks();
        assertEquals(0, served.gets());

        assertNull(PinRuns.messageOf(PinRuns.check(kit, PRESENT)));
        assertEquals(1, served.gets());
        assertEquals(1, served.closes());

        assertNull(PinRuns.messageOf(PinRuns.check(kit, NOT_EMPTY)));
        assertEquals(2, served.gets());
        assertEquals(2, served.closes());

        assertEquals(
                expected(WELL_FORMED, "line 1: a character that is not printable ASCII"),
                PinRuns.messageOf(PinRuns.check(kit, WELL_FORMED)));
        assertEquals(3, served.gets());
        assertEquals(3, served.closes());
    }

    @Test
    void callersOwnSupplierLoadsThePin() {
        ErrorCodePin kit = kitOver(resource(PIN_A), PIN_A);

        assertNull(PinRuns.messageOf(PinRuns.check(kit, PRESENT)));
    }

    @Test
    void latin1BytesAreCannotRead() {
        byte[] latin1 = "pin.alpha CONFIG k\u00e9y\n".getBytes(StandardCharsets.ISO_8859_1);
        ErrorCodePin kit = kitOver(ServedPin.bytes(latin1), PIN_A);

        assertEquals(
                expected(PRESENT, "cannot read " + PIN_A),
                PinRuns.messageOf(PinRuns.check(kit, PRESENT)));
        assertEquals(
                expected(WELL_FORMED, UNAVAILABLE),
                PinRuns.messageOf(PinRuns.check(kit, WELL_FORMED)));
    }

    @Test
    void twoKitsInOnePackageReadTheirOwnFile() {
        ErrorCodePin kitA = kitWithColumnOver(resource(PIN_A), PIN_A);
        ErrorCodePin kitB =
                new ErrorCodePin(resource(PIN_B), PIN_B, PinFixtures.SecondCode.class)
                        .withColumn("extra", code -> "x");

        assertEquals(
                expected(
                        WELL_FORMED,
                        "line 3: expected 4 columns, found 3; line 4: expected 4 columns, found 3;"
                                + " line 5: expected 4 columns, found 3"),
                PinRuns.messageOf(PinRuns.check(kitA, WELL_FORMED)));
        assertEquals(
                expected(
                        WELL_FORMED,
                        "line 3: expected 4 columns, found 3; line 4: expected 4 columns, found 3"),
                PinRuns.messageOf(PinRuns.check(kitB, WELL_FORMED)));
        assertNull(PinRuns.messageOf(PinRuns.check(kitA, PRESENT)));
        assertNull(PinRuns.messageOf(PinRuns.check(kitB, PRESENT)));
    }

    @Test
    void commentsAndEmptyLinesAreSkippedAndLineNumbersCountThem() {
        String text = "# comment\n\npin.alpha CONFIG key\n# more\npin.beta bad key,type\n";
        ErrorCodePin kit = kitOverText(text);

        assertEquals(
                expected(WELL_FORMED, "line 5: the kind is not an ErrorKind name"),
                PinRuns.messageOf(PinRuns.check(kit, WELL_FORMED)));
        assertNull(PinRuns.messageOf(PinRuns.check(kit, NOT_EMPTY)));
    }

    @Test
    void crlfIsAccepted() {
        String text = "# comment\r\n" + GOOD_LINES.replace("\n", "\r\n");

        assertFileChecksPass(kitOverText(text));
    }

    @Test
    void loneCrIsRejected() {
        ErrorCodePin kit = kitOverText("pin.alpha CONFIG key\rpin.beta USAGE key,type\n");

        assertEquals(
                expected(WELL_FORMED, "line 1: a character that is not printable ASCII"),
                PinRuns.messageOf(PinRuns.check(kit, WELL_FORMED)));
    }

    @Test
    void supplierReturningNullFailsPresentAsMissing() {
        ErrorCodePin kit = kitWithColumnOver(ServedPin.nullSupplier(), PIN_A);

        assertEquals(
                expected(PRESENT, "missing resource " + PIN_A),
                PinRuns.messageOf(PinRuns.check(kit, PRESENT)));
        for (ContractCheck check : kit.checks()) {
            if (!check.name().equals(PRESENT)) {
                assertEquals(expected(check.name(), UNAVAILABLE), PinRuns.messageOf(check));
            }
        }
    }

    @Test
    void ioExceptionFailsPresentAsCannotReadWithoutPathOrText() {
        ErrorCodePin kit = kitOver(ServedPin.throwingOnRead(), PIN_A);

        AssertionError failure = failureOf(PinRuns.check(kit, PRESENT));

        assertEquals(expected(PRESENT, "cannot read " + PIN_A), failure.getMessage());
        assertNothingLeaks(failure);
    }

    @Test
    void supplierThrowingRuntimeExceptionFailsPresentAsCannotRead() {
        ErrorCodePin kit = kitOver(ServedPin.throwingSupplier(), PIN_A);

        AssertionError failure = failureOf(PinRuns.check(kit, PRESENT));

        assertEquals(expected(PRESENT, "cannot read " + PIN_A), failure.getMessage());
        assertNothingLeaks(failure);
    }

    @Test
    void everyOtherCheckFailsAsPinFileUnavailable() {
        ErrorCodePin kit = kitWithColumnOver(ServedPin.throwingOnRead(), PIN_A);
        List<String> others = new ArrayList<>();

        for (ContractCheck check : kit.checks()) {
            if (check.name().equals(PRESENT)) {
                continue;
            }
            others.add(check.name());
            AssertionError failure = failureOf(check);
            assertEquals(expected(check.name(), UNAVAILABLE), failure.getMessage());
            assertNothingLeaks(failure);
        }

        assertEquals(8, others.size());
    }

    @Test
    void pinChangedBetweenTwoRunsIsSeenByTheSecond() {
        AtomicReference<byte[]> content =
                new AtomicReference<>(GOOD_LINES.getBytes(StandardCharsets.UTF_8));
        ErrorCodePin kit = kitOver(ServedPin.changing(content), PIN_A);
        ContractCheck wellFormed = PinRuns.check(kit, WELL_FORMED);

        assertNull(PinRuns.messageOf(wellFormed));
        content.set("pin.alpha\n".getBytes(StandardCharsets.UTF_8));

        assertEquals(
                expected(WELL_FORMED, "line 1: expected 3 columns, found 1"),
                PinRuns.messageOf(wellFormed));
    }

    @Test
    void checksListReturnsEvenWhenThePinIsMissing() {
        AtomicInteger asked = new AtomicInteger();
        Supplier<InputStream> missing =
                () -> {
                    asked.incrementAndGet();
                    return null;
                };
        ErrorCodePin kit = kitOver(missing, PIN_A);

        List<ContractCheck> checks = kit.checks();

        assertNotNull(checks);
        assertEquals(8, checks.size());
        assertEquals(0, asked.get());
        Set<String> failed = PinRuns.failedNames(checks);
        assertEquals(8, failed.size());
    }
}

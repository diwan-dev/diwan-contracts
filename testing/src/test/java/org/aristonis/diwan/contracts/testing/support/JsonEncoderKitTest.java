// --- about start ---
// desc: Tests the JSON encoder kit: the reference encoder passes, the check list has the fixed
// shape, a null-returning supplier fails every check naming itself, a no-op encoder fails every
// check except a short named list that the broken tables cover, and every check except a short
// named list is failed by a broken row other than the null-returning one.
// outline: JsonEncoderKitTest, NoOpEncoder, ThrowsWithValue, namesOf, startedThreadNames,
// brokenRows, allChecks, namesCoveredByBrokenRows, namesFailedByOtherThanTheNullRow
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

/**
 * Runs the whole encoder kit, locale check included, so the class holds the locale lock.
 */
@ResourceLock(Resources.LOCALE)
class JsonEncoderKitTest {

    private static final String SECRET = "secret-value-42";
    private static final String LOCALE_CHECK = "encoder.locale.numbersAndEscapesIgnoreLocale";
    private static final long THREAD_JOIN_MILLIS = 2000L;
    private static final String NULL_ROW_LABEL = "returns null from encode and encodePretty";
    private static final String KIT_THREAD_PREFIX = "encoder-thread-check";
    private static final String NAME_SHAPE = "encoder\\.[a-z]+\\.[a-z][A-Za-z0-9]*";

    private static final List<String> GROUPS = Arrays.asList("values", "shape", "text",
            "number", "failure", "depth", "safety", "thread", "locale");

    /**
     * The checks a no-op encoder passes. Every other check compares the output with a value, a
     * failure or a re-entrant call that the text {@code {}} cannot satisfy. Each reading is of
     * the check body: the first only asks for a non-null text, and the second compares the
     * no-op output with itself across threads.
     */
    private static final Set<String> NO_OP_PASSES = new LinkedHashSet<>(Arrays.asList(
            "encoder.shape.neverReturnsNull",
            "encoder.thread.sameResultsAcrossThreads"));

    /**
     * The checks that only a null-returning encoder fails: the check asks for nothing but a
     * non-null text, and the null-returning row is the one broken encoder that returns none.
     */
    private static final Set<String> ONLY_NULL_ROW_FAILS = new LinkedHashSet<>(Arrays.asList(
            "encoder.shape.neverReturnsNull"));

    /** Writes the text {@code {}} for every value, in both forms. */
    private static final class NoOpEncoder implements JsonEncoder {
        @Override
        public String encode(Object value) {
            return "{}";
        }

        @Override
        public String encodePretty(Object value) {
            return "{}";
        }
    }

    /** Fails every call with a message that holds the text of the value it was given. */
    private static final class ThrowsWithValue implements JsonEncoder {
        @Override
        public String encode(Object value) {
            throw new IllegalStateException(String.valueOf(value) + SECRET);
        }

        @Override
        public String encodePretty(Object value) {
            throw new IllegalStateException(String.valueOf(value) + SECRET);
        }
    }

    private static List<String> namesOf(List<ContractCheck> checks) {
        return checks.stream().map(ContractCheck::name).collect(Collectors.toList());
    }

    private static Set<Thread> liveThreads() {
        return new HashSet<>(Thread.getAllStackTraces().keySet());
    }

    private static List<String> startedThreadNames(Set<Thread> before)
            throws InterruptedException {
        List<String> names = new ArrayList<>();
        for (Thread thread : liveThreads()) {
            if (!before.contains(thread) && thread.getName().startsWith(KIT_THREAD_PREFIX)) {
                thread.join(THREAD_JOIN_MILLIS);
                if (thread.isAlive()) {
                    names.add(thread.getName());
                }
            }
        }
        return names;
    }

    private static List<BrokenCase<Supplier<JsonEncoder>>> brokenRows() {
        List<BrokenCase<Supplier<JsonEncoder>>> rows = new ArrayList<>(BrokenEncoderValue.cases());
        rows.addAll(BrokenEncoderFailure.cases());
        return rows;
    }

    private static List<ContractCheck> allChecks(Supplier<? extends JsonEncoder> factory) {
        return new JsonEncoderContract(factory).checks();
    }

    private static Set<String> namesCoveredByBrokenRows() {
        Set<String> named = new LinkedHashSet<>();
        brokenRows().forEach(row -> named.addAll(row.expectedFailed()));
        return named;
    }

    /** The union of the failing names of every row except the null-returning row. */
    private static Set<String> namesFailedByOtherThanTheNullRow() {
        Set<String> failed = new LinkedHashSet<>();
        brokenRows().stream()
                .filter(row -> !NULL_ROW_LABEL.equals(row.name()))
                .forEach(row -> failed.addAll(row.expectedFailed()));
        return failed;
    }

    @Test
    void nullSupplierIsRejectedWithNullPointerException() {
        // Arrange
        Supplier<JsonEncoder> factory = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> new JsonEncoderContract(factory));
    }

    @Test
    void referenceEncoderPassesVerifyAll() {
        // Arrange
        JsonEncoderContract kit = new JsonEncoderContract(ReferenceJsonEncoder::new);

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void referenceEncoderFailsNoCheckIncludingTheLocaleCheck() {
        // Act
        Set<String> failed = KitCheckNames.failedNames(allChecks(ReferenceJsonEncoder::new));

        // Assert
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    @Test
    void checksAreUnmodifiable() {
        // Arrange
        List<ContractCheck> checks = allChecks(ReferenceJsonEncoder::new);

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void checkNamesAreUniqueAndShapedEncoderGroupRule() {
        // Act
        List<String> names = namesOf(allChecks(ReferenceJsonEncoder::new));

        // Assert
        assertEquals(names.size(), new HashSet<>(names).size());
        assertTrue(names.stream().allMatch(name -> name.matches(NAME_SHAPE)), names.toString());
    }

    @Test
    void checkGroupsComeInTheFixedOrder() {
        // Act
        List<String> groups = new ArrayList<>();
        for (String name : namesOf(allChecks(ReferenceJsonEncoder::new))) {
            String group = name.split("\\.")[1];
            if (groups.isEmpty() || !groups.get(groups.size() - 1).equals(group)) {
                groups.add(group);
            }
        }

        // Assert
        assertEquals(GROUPS, groups);
    }

    @Test
    void supplierReturningNullFailsEveryCheckNamingItself() {
        // Arrange
        List<ContractCheck> checks = allChecks(() -> null);

        // Act and Assert
        assertFalse(checks.isEmpty());
        for (ContractCheck check : checks) {
            AssertionError failure = assertThrows(AssertionError.class, check::run, check.name());
            assertTrue(failure.getMessage().contains(check.name()), failure.getMessage());
        }
    }

    @Test
    void noOpEncoderFailsEveryCheckExceptTheNamedOnes() {
        // Arrange
        List<ContractCheck> checks = allChecks(NoOpEncoder::new);
        Set<String> expected = new LinkedHashSet<>(namesOf(checks));
        expected.removeAll(NO_OP_PASSES);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(namesOf(checks).containsAll(NO_OP_PASSES), "an exception name is not a check");
        assertEquals(expected, failed);
    }

    @Test
    void noOpEncoderFailsAtLeastOneCheckInEveryGroup() {
        // Arrange
        Set<String> failed = KitCheckNames.failedNames(allChecks(NoOpEncoder::new));

        // Act
        Set<String> failedGroups = failed.stream()
                .map(name -> name.split("\\.")[1])
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Assert
        assertEquals(new LinkedHashSet<>(GROUPS), failedGroups);
    }

    @Test
    void everyNoOpExceptionIsCoveredByABrokenRow() {
        // Act
        Set<String> covered = namesCoveredByBrokenRows();

        // Assert
        for (String name : NO_OP_PASSES) {
            assertTrue(covered.contains(name), "no broken row fails " + name);
        }
    }

    @Test
    void everyCheckExceptTheNamedOnesIsFailedByABrokenRowOtherThanTheNullRow() {
        // Arrange
        Set<String> all = new LinkedHashSet<>(namesOf(allChecks(ReferenceJsonEncoder::new)));
        Set<String> failedByOthers = namesFailedByOtherThanTheNullRow();
        Set<String> unguarded = new LinkedHashSet<>(all);
        unguarded.removeAll(failedByOthers);

        // Act
        unguarded.removeAll(ONLY_NULL_ROW_FAILS);

        // Assert
        assertTrue(all.containsAll(ONLY_NULL_ROW_FAILS), "an exception name is not a check");
        assertTrue(unguarded.isEmpty(), "no broken row except the null row fails " + unguarded);
    }

    @Test
    void verifyAllReportsEveryFailureOfANoOpEncoderTogether() {
        // Arrange
        JsonEncoderContract kit = new JsonEncoderContract(NoOpEncoder::new);
        Set<String> failing = new LinkedHashSet<>(namesOf(kit.checks()));
        failing.removeAll(NO_OP_PASSES);
        failing.remove(LOCALE_CHECK);

        // Act
        AssertionError error = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertEquals(failing.size(), error.getSuppressed().length);
        for (String name : failing) {
            assertTrue(error.getMessage().contains(name), "not reported: " + name);
        }
    }

    @Test
    void globalStateIsEqualBeforeAndAfterVerifyAll() throws InterruptedException {
        // Arrange
        JsonEncoderContract kit = new JsonEncoderContract(ReferenceJsonEncoder::new);
        Locale locale = Locale.getDefault();
        TimeZone zone = TimeZone.getDefault();
        Properties properties = new Properties();
        properties.putAll(System.getProperties());
        Set<Thread> threadsBefore = liveThreads();

        // Act
        kit.verifyAll();

        // Assert
        assertEquals(locale, Locale.getDefault());
        assertEquals(zone, TimeZone.getDefault());
        assertEquals(properties, System.getProperties());
        List<String> startedByTheKit = startedThreadNames(threadsBefore);
        assertTrue(startedByTheKit.isEmpty(), "the kit left threads running: " + startedByTheKit);
    }

    @Test
    void defaultLocaleIsEqualAfterTheLocaleCheckRunsAlone() {
        // Arrange
        Locale locale = Locale.getDefault();
        List<ContractCheck> checks = allChecks(ReferenceJsonEncoder::new);

        // Act
        for (ContractCheck check : checks) {
            if (LOCALE_CHECK.equals(check.name())) {
                check.run();
            }
        }

        // Assert
        assertEquals(locale, Locale.getDefault());
    }

    @Test
    void aFailingRunPrintsNoMarker() {
        // Arrange
        JsonEncoderContract kit = new JsonEncoderContract(ThrowsWithValue::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        String trace = KitFailureTrace.fullTrace(failure);
        assertFalse(trace.contains(SECRET), "the trace carries the marker");
        assertFalse(failure.getMessage().contains(SECRET), "the message carries the marker");
    }
}

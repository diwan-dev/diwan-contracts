// --- about start ---
// desc: Tests the kernel kit against every broken kernel: each row fails exactly the checks
// listed for it, a kernel that does nothing fails every group, and an out-of-range depth
// limit stops the depth checks before any chain runs.
// outline: KernelKitBrokenTest, NoOpKernel, ZeroDepthKernel, waitsByRow, kitOf
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class KernelKitBrokenTest {

    private static final String LOCALE_CHECK = "kernel.locale.turkishLookup";
    private static final String MARKER_PREFIX = "secret-value-";
    private static final String CAP_TEXT = "1 to 1024";

    /**
     * Checks a kernel that does nothing still passes; each entry says why that is right.
     *
     * <p>{@code kernel.depth.limitBeforeBootstrap}: the contract's default {@code maxCallDepth()}
     * returns a limit of at least 1 and never bootstraps, which is all that check asks.
     */
    private static final List<String> NO_OP_PASSES =
            Collections.singletonList("kernel.depth.limitBeforeBootstrap");
    private static final String BEFORE_BOOTSTRAP = "kernel.depth.limitBeforeBootstrap:";
    private static final int ABOVE_CAP = 1025;
    private static final int LOOKUP_ROWS = 5;
    private static final int THREADS_ROWS = 20;
    private static final int VALUES_ROWS = 43;
    private static final List<String> GROUPS = Collections.unmodifiableList(
            Arrays.asList(
                    "lookup", "args", "nulls", "writer", "status", "throwable", "unknown",
                    "privacy", "terminate", "bootstrap", "depth", "units", "global", "names"));

    /** A kernel that does nothing: every command returns 0 and writes nothing. */
    private static final class NoOpKernel implements ConsoleKernel {

        @Override
        public void bootstrap() {}

        @Override
        public int handle(List<String> arguments, PrintWriter output, PrintWriter errors) {
            return 0;
        }

        @Override
        public int call(
                String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
            return 0;
        }

        @Override
        public List<String> commandNames() {
            return Collections.emptyList();
        }

        @Override
        public void terminate(List<String> arguments, int status) {}
    }

    /** The reference kernel with a nested-call limit the public constructor rejects. */
    private static final class ZeroDepthKernel extends ReferenceKernel {

        ZeroDepthKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        public int maxCallDepth() {
            return 0;
        }
    }

    private static final Map<String, Set<String>> FAILED_BY_ROW = new HashMap<>();
    private static Set<String> failedByNoOp;

    /**
     * Limits for kernels that use up a whole start limit. The probe stays at the standard, because
     * these kernels pass or never reach the check that probes.
     */
    private static final KernelWaits HANGING_WAITS =
            new KernelWaits(5, KernelWaits.STANDARD.probeSeconds());

    /** Limits for the do-nothing kernel, which must fail every check that waits anyway. */
    private static final KernelWaits NO_OP_WAITS = new KernelWaits(1, 1);

    /** The rows that would wait out the standard limits; every other row keeps the standard. */
    private static final Map<String, KernelWaits> WAITS_BY_ROW = waitsByRow();

    private static Map<String, KernelWaits> waitsByRow() {
        Map<String, KernelWaits> waits = new HashMap<>();
        waits.put("waitsOnItself", HANGING_WAITS);
        waits.put("depthOffByOne", HANGING_WAITS);
        waits.put(BrokenKernelThreads.ONE_AT_A_TIME, BrokenKernelThreads.SERIAL_WAITS);
        return waits;
    }

    private static KernelContract kitOf(
            BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        return new KernelContract(
                row.factory(), WAITS_BY_ROW.getOrDefault(row.name(), KernelWaits.STANDARD));
    }

    /** The checks a row's kernel fails, computed once per row and shared by the tests. */
    private static synchronized Set<String> failedOf(BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        Set<String> cached = FAILED_BY_ROW.get(row.name());
        if (cached == null) {
            cached = KitCheckNames.failedNames(
                    runnable(kitOf(row)));
            FAILED_BY_ROW.put(row.name(), cached);
        }
        return cached;
    }

    private static KernelContract noOpKit() {
        return new KernelContract(fixture -> new NoOpKernel(), NO_OP_WAITS);
    }

    /** The checks the do-nothing kernel fails, computed once and shared by the tests. */
    private static synchronized Set<String> failedOfNoOp() {
        if (failedByNoOp == null) {
            failedByNoOp = KitCheckNames.failedNames(runnable(noOpKit()));
        }
        return failedByNoOp;
    }

    static List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> allCases() {
        List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> all = new ArrayList<>();
        all.addAll(BrokenKernelLookup.allCases());
        all.addAll(BrokenKernelValues.allCases());
        all.addAll(BrokenKernelThreads.allCases());
        return all;
    }

    static Stream<Arguments> brokenKernels() {
        return allCases().stream().map(row -> Arguments.of(row.name(), row));
    }

    private static List<ContractCheck> runnable(KernelContract kit) {
        List<ContractCheck> kept = new ArrayList<>();
        for (ContractCheck check : kit.checks()) {
            if (!LOCALE_CHECK.equals(check.name())) {
                kept.add(check);
            }
        }
        return kept;
    }

    private static Set<String> allNames(KernelContract kit) {
        Set<String> names = new LinkedHashSet<>();
        for (ContractCheck check : kit.checks()) {
            names.add(check.name());
        }
        return names;
    }

    @Test
    void holdersKeepTheirPinnedRowCounts() {
        // Arrange
        // Act
        int lookup = BrokenKernelLookup.allCases().size();
        int threads = BrokenKernelThreads.allCases().size();
        int values = BrokenKernelValues.allCases().size();

        // Assert
        assertEquals(LOOKUP_ROWS, lookup, "BrokenKernelLookup row count");
        assertEquals(THREADS_ROWS, threads, "BrokenKernelThreads row count");
        assertEquals(VALUES_ROWS, values, "BrokenKernelValues row count");
    }

    @Test
    void clientsGetTheLongWaitLimits() {
        // Arrange
        // Act
        KernelWaits standard = KernelWaits.STANDARD;

        // Assert
        assertEquals(30, standard.startSeconds(), "start limit in seconds");
        assertEquals(5, standard.probeSeconds(), "probe limit in seconds");
    }

    @Test
    void rowsHaveUniqueNamesAcrossTheThreeHolders() {
        // Arrange
        List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> all = allCases();

        // Act
        Set<String> names = new LinkedHashSet<>();
        all.forEach(row -> names.add(row.name()));

        // Assert
        assertFalse(all.isEmpty(), "no broken kernel is listed");
        assertEquals(all.size(), names.size(), "two broken kernels share a name");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenKernels")
    void brokenKernelFailsExactlyItsListedChecks(String name, BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        // Arrange
        Set<String> expected = new LinkedHashSet<>(row.expectedFailed());

        // Act
        Set<String> failed = failedOf(row);

        // Assert
        assertEquals(
                expected,
                failed,
                name + ": missing " + KitCheckNames.minus(expected, failed)
                        + ", extra " + KitCheckNames.minus(failed, expected));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenKernels")
    void everyListedCheckExists(String name, BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        // Arrange
        Set<String> known = allNames(new KernelContract(row.factory()));

        // Act
        Set<String> unknown = KitCheckNames.minus(new LinkedHashSet<>(row.expectedFailed()), known);

        // Assert
        assertTrue(unknown.isEmpty(), name + ": no such check " + unknown);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenKernels")
    void verifyAllNamesEveryFailedCheckAndHoldsNoMarker(String name, BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        // Arrange
        KernelContract kit = kitOf(row);
        Set<String> failedChecks = failedOf(row);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll, name);

        // Assert
        String message = String.valueOf(failure.getMessage());
        for (String check : failedChecks) {
            assertTrue(message.contains(check), name + ": message misses " + check);
        }
        assertFalse(message.contains(MARKER_PREFIX), name + ": message holds a marker");
    }

    @Test
    void kernelThatDoesNothingFailsEveryGroup() {
        // Arrange
        // Act
        Set<String> failed = failedOfNoOp();

        // Assert
        for (String group : GROUPS) {
            String prefix = "kernel." + group + ".";
            boolean hit = false;
            for (String check : failed) {
                hit = hit || check.startsWith(prefix);
            }
            assertTrue(hit, "the do-nothing kernel passes every check of group " + group);
        }
    }

    @Test
    void kernelThatDoesNothingPassesOnlyThePinnedChecks() {
        // Arrange
        List<ContractCheck> checks = runnable(noOpKit());
        Set<String> failed = failedOfNoOp();

        // Act
        Set<String> passed = new LinkedHashSet<>();
        for (ContractCheck check : checks) {
            if (!failed.contains(check.name())) {
                passed.add(check.name());
            }
        }

        // Assert
        assertEquals(new LinkedHashSet<>(NO_OP_PASSES), passed,
                "a check that a kernel doing nothing passes must be pinned with its reason");
    }

    @ParameterizedTest(name = "limit {0}")
    @MethodSource("outOfRangeLimits")
    void depthChecksNameTheCapForALimitOutsideOneToTheCap(int limit) {
        // Arrange
        KernelContract kit = new KernelContract(fixture -> limit == 0
                ? new ZeroDepthKernel(fixture)
                : new ReferenceKernel(fixture, limit));
        List<String> messages = new ArrayList<>();

        // Act
        for (ContractCheck check : runnable(kit)) {
            if (!check.name().startsWith("kernel.depth.")) {
                continue;
            }
            try {
                check.run();
            } catch (AssertionError failure) {
                messages.add(check.name() + ": " + failure.getMessage());
            }
        }

        // Assert
        assertFalse(messages.isEmpty(), "no depth check failed for limit " + limit);
        for (String message : messages) {
            // limitBeforeBootstrap reads maxCallDepth() itself and reports a value below 1
            // in its own words; every other depth check fails at the cap guard.
            if (!message.startsWith(BEFORE_BOOTSTRAP)) {
                assertTrue(message.contains(CAP_TEXT), "no cap named in: " + message);
            }
            assertFalse(message.contains(MARKER_PREFIX), "marker in: " + message);
        }
    }

    static Stream<Arguments> outOfRangeLimits() {
        return Stream.of(Arguments.of(0), Arguments.of(ABOVE_CAP));
    }
}

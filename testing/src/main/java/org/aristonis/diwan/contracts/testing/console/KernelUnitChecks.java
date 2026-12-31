// --- about start ---
// desc: The checks of many units of work on one console kernel: over a run of handle units, call
// units, failing units and a unit that fails deep in a nested chain, the bootstrap step runs
// once, the end step runs once per handle unit and never after a call, and the unit after a failed
// unit still gets the full nested-call limit. Two units at once on one kernel each keep their own
// writer, arguments and status.
// outline: KernelUnitChecks, Units, Meeting, of, bootstrapOnceOverManyUnits,
// concurrentUnitsKeepOwnWriters, mixedUnits, failedFirstUnit, expectRuns, expectRefusedAt,
// handle, call, callThatMayFail, expectNoLeak, line, failure
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of what one unit of work leaves behind for the next one on the same console kernel:
 * the bootstrap step ran once over every unit, the end step ran once per handle unit and never
 * after a call, and a unit that failed, also the first one and also deep in a nested chain, does
 * not shorten the nested-call limit of the unit after it. Two units that run at the same time on
 * one kernel, held inside their commands until each sees the other, write only to their own
 * writers and get their own arguments and status.
 *
 * <p>Check names have the shape {@code kernel.units.<rule>} and never change once shipped. Every
 * check builds its own scenes and its own kernels from the factory, so no check depends on
 * another. The units run one after another on one large-stack thread, because the depth and the
 * unit belong to the thread. The group looks only at what leaks from unit to unit; how a failure
 * is worded or numbered belongs to the groups of the failure rules, so no failing unit is asked
 * for a status here.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelUnitChecks {

    private static final String OUTPUT_LINE = "the unit body ran";
    private static final int BODY_STATUS = 3;
    private static final int FAIL_LEVEL = 5;
    private static final int NO_FAILURE = 0;
    private static final int ONE_RUN = 1;
    private static final int STATUS_A = 4;
    private static final int STATUS_B = 5;
    private static final int POOL_SIZE = 3;
    private static final String POOL_NAME = "kernel-units";
    private static final String THREAD = "unit check thread";
    private static final String THREADS = "unit check threads";
    private static final String NOT_AT_ONCE =
            "two units on one kernel did not run at the same time";

    private KernelUnitChecks() {}

    /** One kernel with its scene, and the number of handle units run on it so far. */
    private static final class Units {

        private final KernelScene scene;
        private final ConsoleKernel kernel;
        private int handled;

        Units(KernelScene scene, ConsoleKernel kernel) {
            this.scene = scene;
            this.kernel = kernel;
        }

        /** Runs one handle unit and ends it, the way a program does. */
        KernelExpect.Run handle(String name) {
            List<String> ran = KernelExpect.tokens(name);
            KernelExpect.Run run = KernelExpect.handle(kernel, ran);
            kernel.terminate(ran, run.status());
            handled++;
            return run;
        }

        /** Runs one call unit, which never ends through terminate. */
        KernelExpect.Run call(String name) {
            KernelExpect.Run run =
                    KernelExpect.call(kernel, name, Collections.<String>emptyList());
            kernel.terminate(KernelExpect.tokens(name), run.status());
            return run;
        }

        /** Runs one call unit that is allowed to throw; only what it leaves behind is checked. */
        void callThatMayFail(String name) {
            try {
                call(name);
            } catch (RuntimeException failed) {
                kernel.terminate(KernelExpect.tokens(name), 1);
            }
        }

        void expectNoLeak(String when) {
            Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                    "the bootstrap step did not stay at one run after " + when);
            Verify.isTrue(scene.endCalls().size() == handled,
                    "the end step did not run once per handle unit and never after a call, after "
                            + when);
        }
    }

    /**
     * A command that writes a line to both writers, waits until the other unit is inside its
     * command too, and writes a second line to both; the lines carry the first argument the unit
     * received.
     */
    private static final class Meeting implements KitCommand {

        private final String tag;
        private final int status;
        private final CountDownLatch inside;
        private final CountDownLatch otherInside;
        private final long probeSeconds;
        private final AtomicReference<AssertionError> failure = new AtomicReference<>();

        Meeting(String tag, int status, CountDownLatch inside, CountDownLatch otherInside,
                long probeSeconds) {
            this.tag = tag;
            this.status = status;
            this.inside = inside;
            this.otherInside = otherInside;
            this.probeSeconds = probeSeconds;
        }

        AssertionError failure() {
            return failure.get();
        }

        String line(String argument, int number) {
            return tag + argument + "." + number;
        }

        /** Tells whether both writers of the run hold exactly the two lines of this unit. */
        boolean ownsAllText(KernelExpect.Run run, String argument) {
            String separator = System.lineSeparator();
            String lines = line(argument, 1) + separator + line(argument, 2) + separator;
            return run.text().equals(lines) && run.errorText().equals(lines);
        }

        @Override
        public int run(List<String> arguments, PrintWriter output, PrintWriter errors) {
            String first = arguments.isEmpty() ? "" : arguments.get(0);
            output.println(line(first, 1));
            errors.println(line(first, 1));
            inside.countDown();
            try {
                ConcurrentRun.awaitLatch(
                        otherInside, probeSeconds, NOT_AT_ONCE, THREADS);
            } catch (AssertionError notAtOnce) {
                failure.set(notAtOnce);
                return status;
            }
            output.println(line(first, 2));
            errors.println(line(first, 2));
            return status;
        }
    }

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @param waits the wait limits of the checks that hold a thread
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.units.bootstrapOnceOverManyUnits",
                () -> bootstrapOnceOverManyUnits(factory)));
        checks.add(new ContractCheck("kernel.units.concurrentUnitsKeepOwnWriters",
                () -> concurrentUnitsKeepOwnWriters(factory, waits)));
        return checks;
    }

    private static void bootstrapOnceOverManyUnits(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        KernelThreads.run(() -> {
            mixedUnits(factory);
            failedFirstUnit(factory, false);
            failedFirstUnit(factory, true);
        });
    }

    private static void concurrentUnitsKeepOwnWriters(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String nameA = KernelNames.exactName();
        String nameB = KernelNames.aliasName();
        String argumentA = KernelNames.fresh("first");
        String argumentB = KernelNames.fresh("second");
        CountDownLatch aInside = new CountDownLatch(1);
        CountDownLatch bInside = new CountDownLatch(1);
        Meeting unitA = new Meeting("a.", STATUS_A, aInside, bInside, waits.probeSeconds());
        Meeting unitB = new Meeting("b.", STATUS_B, bInside, aInside, waits.probeSeconds());
        KernelScene scene = new KernelScene()
                .command(nameA, unitA)
                .command(nameB, unitB)
                .defaultTo(nameA);
        ConsoleKernel kernel = scene.start(factory);
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_SIZE, POOL_NAME);
        try {
            AtomicReference<KernelExpect.Run> ranA = new AtomicReference<>();
            AtomicReference<KernelExpect.Run> ranB = new AtomicReference<>();
            List<String> tokensA = KernelExpect.tokens(nameA);
            tokensA.add(argumentA);
            List<String> argumentsB = KernelExpect.tokens(argumentB);
            List<Future<Boolean>> futures = new ArrayList<>();
            futures.add(pool.submit(() -> {
                ranA.set(KernelExpect.handle(kernel, tokensA));
                kernel.terminate(tokensA, ranA.get().status());
                return Boolean.TRUE;
            }));
            futures.add(pool.submit(() -> {
                ranB.set(KernelExpect.call(kernel, nameB, argumentsB));
                return Boolean.TRUE;
            }));
            AtomicReference<List<String>> listed = new AtomicReference<>();
            futures.add(pool.submit(() -> {
                ConcurrentRun.awaitLatch(aInside, waits.startSeconds(), NOT_AT_ONCE, THREADS);
                listed.set(KernelExpect.commandNames(kernel));
                return Boolean.TRUE;
            }));
            ConcurrentRun.joinAll(futures, waits.startSeconds(), THREAD, THREADS);
            List<String> expectedNames = new ArrayList<>(Arrays.asList(nameA, nameB));
            Collections.sort(expectedNames);
            Verify.isTrue(expectedNames.equals(listed.get()),
                    "commandNames read while a unit was held did not hold exactly the names");
            if (unitA.failure() != null) {
                throw unitA.failure();
            }
            if (unitB.failure() != null) {
                throw unitB.failure();
            }
            Verify.isTrue(unitA.ownsAllText(ranA.get(), argumentA),
                    "a writer of the handle unit did not hold exactly its own two lines");
            Verify.isTrue(unitB.ownsAllText(ranB.get(), argumentB),
                    "a writer of the call unit did not hold exactly its own two lines");
            Verify.isTrue(ranA.get().status() == STATUS_A && ranB.get().status() == STATUS_B,
                    "a concurrent unit did not return the status of its own command");
            Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                    "the bootstrap step did not run exactly once for two concurrent units");
            Verify.isTrue(scene.endCalls().size() == ONE_RUN
                            && scene.endCalls().get(0).arguments().equals(tokensA),
                    "the end step did not run once, for the handle unit only");
        } finally {
            pool.shutdownNow();
        }
    }

    private static void mixedUnits(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String known = KernelNames.exactName();
        String failing = KernelNames.aliasName();
        String chain = KernelNames.exactName() + ".chain";
        KernelScene scene = new KernelScene();
        KernelDepthChecks.Dive dive = new KernelDepthChecks.Dive(scene, chain);
        scene.command(known, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .command(failing, KernelCommands.throwing(
                        new KernelFaults.PlainFault(KernelNames.secretMarker())))
                .command(chain, dive)
                .defaultTo(known);
        ConsoleKernel kernel = scene.start(factory);
        Units units = new Units(scene, kernel);

        KernelExpect.Run handled = units.handle(known);
        KernelExpect.exactLine(handled.text(), OUTPUT_LINE);
        Verify.isTrue(handled.status() == BODY_STATUS,
                "the first handle unit did not return the status of its command");
        units.expectNoLeak("the first handle unit");
        KernelExpect.Run called = units.call(known);
        KernelExpect.exactLine(called.text(), OUTPUT_LINE);
        Verify.isTrue(called.status() == BODY_STATUS,
                "a call unit did not return the status of its command");
        units.expectNoLeak("a call unit");
        units.handle(failing);
        units.expectNoLeak("a failing handle unit");
        units.handle(KernelNames.missingName());
        units.expectNoLeak("a handle unit of an unknown name");
        units.callThatMayFail(failing);
        units.expectNoLeak("a failing call unit");
        units.callThatMayFail(KernelNames.missingName());
        units.expectNoLeak("a call unit of an unknown name");
        KernelExpect.exactLine(units.handle(known).text(), OUTPUT_LINE);
        units.expectNoLeak("a handle unit after the failed units");

        int limit = kernel.maxCallDepth();
        KernelDepthChain.requireLimit(limit);
        int failLevel = Math.min(FAIL_LEVEL, limit);
        dive.arm(limit, failLevel);
        units.callThatMayFail(chain);
        units.expectNoLeak("a call unit that failed deep in a nested chain");
        expectRuns(units, dive, limit, true);
        units.expectNoLeak("a handle unit after a call unit that failed deep");
        dive.arm(limit, failLevel);
        units.handle(chain);
        units.expectNoLeak("a handle unit that failed deep in a nested chain");
        expectRuns(units, dive, limit, false);
        units.expectNoLeak("a call unit after a handle unit that failed deep");
        expectRefusedAt(kernel, dive, limit);
        units.expectNoLeak("a call past the limit");
        expectRuns(units, dive, limit, true);
        units.expectNoLeak("a handle unit after a call past the limit");
    }

    private static void failedFirstUnit(
            Function<KernelFixture, ? extends ConsoleKernel> factory, boolean viaHandle) {
        String chain = KernelNames.exactName();
        KernelScene scene = new KernelScene();
        KernelDepthChecks.Dive dive = new KernelDepthChecks.Dive(scene, chain);
        scene.command(chain, dive).defaultTo(chain);
        ConsoleKernel kernel = scene.start(factory);
        Units units = new Units(scene, kernel);
        int limit = kernel.maxCallDepth();
        KernelDepthChain.requireLimit(limit);
        dive.arm(limit, Math.min(FAIL_LEVEL, limit));
        if (viaHandle) {
            units.handle(chain);
        } else {
            units.callThatMayFail(chain);
        }
        units.expectNoLeak("a first unit that failed deep in a nested chain");
        expectRuns(units, dive, limit, viaHandle);
        units.expectNoLeak("the unit after a failed first unit");
        expectRuns(units, dive, limit, !viaHandle);
        units.expectNoLeak("the second unit after a failed first unit");
    }

    private static void expectRuns(
            Units units, KernelDepthChecks.Dive dive, int limit, boolean viaHandle) {
        dive.arm(limit, NO_FAILURE);
        KernelExpect.Run run = viaHandle ? units.handle(dive.name()) : units.call(dive.name());
        Verify.isTrue(run.status() == 0 && dive.entered() == limit,
                "the unit after a failed unit did not run exactly the levels of maxCallDepth");
    }

    private static void expectRefusedAt(
            ConsoleKernel kernel, KernelDepthChecks.Dive dive, int limit) {
        dive.arm(limit + 1, NO_FAILURE);
        PrintWriter quiet = new PrintWriter(new StringWriter());
        KernelExpect.expectUsage(
                () -> kernel.call(dive.name(), Collections.<String>emptyList(), quiet, quiet));
        Verify.isTrue(dive.entered() == limit,
                "the call past the limit ran a level beyond maxCallDepth");
    }
}

// --- about start ---
// desc: The checks of the nested-call limit of a console kernel: the limit is maxCallDepth, n
// levels run and level n+1 is refused through call and through handle, the depth is restored after
// a failed call, the depth belongs to the thread, a nested call stays in its outer unit, and the
// limit is readable before the bootstrap without running it.
// outline: KernelDepthChecks, Ran, Dive, name, of, limitRunsNLevels, handleCountsAsNested,
// restoredAfterFailure, limitBeforeBootstrap, isPerThread, handoffStartsAtLevelOne,
// nestedStaysInOuterUnit, runChain, expectRuns, expectRefusedAt, expectFailsAt, only, quietWriter
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the nested-call limit of a console kernel: the limit n is
 * {@link ConsoleKernel#maxCallDepth()}, n levels run and the call at level n + 1 is refused with a
 * usage error that names n, through {@code call} and through {@code handle}.
 *
 * <p>Check names have the shape {@code kernel.depth.<rule>} and never change once shipped. Every
 * check builds its own scene and its own kernel from the factory, so no check depends on another.
 * A chain runs on a large-stack thread through {@link KernelThreads}. A limit outside 1 to
 * {@link KernelDepthChain#MAX_LIMIT} fails the check with a fixed message before any chain runs.
 * The restore check runs every chain on one thread, because the depth belongs to the thread.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelDepthChecks {

    private static final String OUTPUT_LINE = "the depth body ran";
    private static final String FAULT_TEXT = "the level failed on purpose";
    private static final int BODY_STATUS = 3;
    private static final int FAIL_LEVEL = 5;
    private static final int NO_FAILURE = 0;
    private static final int MIN_NESTED_LIMIT = 2;
    private static final int POOL_SIZE = 2;
    private static final String POOL_NAME = "kernel-depth";
    private static final String THREAD = "depth check thread";
    private static final String THREADS = "depth check threads";

    private KernelDepthChecks() {}

    /** What one chain run left behind. */
    private static final class Ran {

        private final int limit;
        private final KernelDepthChain.Result result;
        private final String text;
        private final String errorText;

        Ran(int limit, KernelDepthChain.Result result, String text, String errorText) {
            this.limit = limit;
            this.result = result;
            this.text = text;
            this.errorText = errorText;
        }
    }

    /** A command that nests calls up to a target level and can fail at one level. */
    static final class Dive implements KitCommand {

        private final KernelScene scene;
        private final String name;
        private final AtomicInteger entered = new AtomicInteger();
        private final AtomicInteger target = new AtomicInteger();
        private final AtomicInteger failAt = new AtomicInteger();
        private final KitCommand tail;

        Dive(KernelScene scene, String name) {
            this(scene, name, null);
        }

        Dive(KernelScene scene, String name, KitCommand tail) {
            this.scene = scene;
            this.name = name;
            this.tail = tail;
        }

        String name() {
            return name;
        }

        void arm(int targetLevel, int failLevel) {
            entered.set(0);
            target.set(targetLevel);
            failAt.set(failLevel);
        }

        int entered() {
            return entered.get();
        }

        @Override
        public int run(List<String> arguments, PrintWriter output, PrintWriter errors)
                throws Exception {
            int level = entered.incrementAndGet();
            if (level == failAt.get()) {
                throw new KernelFaults.PlainFault(FAULT_TEXT);
            }
            if (level >= target.get()) {
                return tail == null ? 0 : tail.run(arguments, output, errors);
            }
            return scene.kernel().call(name, arguments, output, errors);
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
        checks.add(new ContractCheck("kernel.depth.limitRunsNLevels",
                () -> limitRunsNLevels(factory)));
        checks.add(new ContractCheck("kernel.depth.handleCountsAsNested",
                () -> handleCountsAsNested(factory)));
        checks.add(new ContractCheck("kernel.depth.restoredAfterFailure",
                () -> restoredAfterFailure(factory)));
        checks.add(new ContractCheck("kernel.depth.limitBeforeBootstrap",
                () -> limitBeforeBootstrap(factory)));
        checks.add(new ContractCheck("kernel.depth.isPerThread",
                () -> isPerThread(factory, waits)));
        checks.add(new ContractCheck("kernel.depth.handoffStartsAtLevelOne",
                () -> handoffStartsAtLevelOne(factory, waits)));
        checks.add(new ContractCheck("kernel.depth.nestedStaysInOuterUnit",
                () -> nestedStaysInOuterUnit(factory)));
        return checks;
    }

    private static void limitRunsNLevels(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Ran ran = runChain(factory, false);
        Verify.isTrue(ran.result.levels() == ran.limit,
                "the call chain did not run exactly the levels of maxCallDepth");
        KernelDepthChain.expectRefused(ran.result, ran.limit);
    }

    private static void handleCountsAsNested(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Ran ran = runChain(factory, true);
        Verify.isTrue(ran.result.levels() == ran.limit,
                "the handle chain did not run exactly the levels of maxCallDepth");
        Verify.isTrue(ran.result.attempted(),
                "the handle chain never made the call past the limit");
        Verify.isTrue(ran.result.failure() == null,
                "a nested handle past the limit threw instead of reporting a failure");
        KernelExpect.expectOneFailureLine(
                new KernelExpect.Run(ran.text, ran.errorText, ran.result.status()),
                "past the limit");
    }

    private static void restoredAfterFailure(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene();
        Dive dive = new Dive(scene, name);
        scene.command(name, dive).defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        int limit = KernelDepthChain.readLimit(kernel);
        int failLevel = Math.min(FAIL_LEVEL, limit);
        KernelThreads.run(() -> {
            expectRuns(kernel, dive, limit);
            expectRefusedAt(kernel, dive, limit);
            expectRuns(kernel, dive, limit);
            expectFailsAt(kernel, dive, limit, failLevel);
            expectRuns(kernel, dive, limit);
            expectRefusedAt(kernel, dive, limit);
        });
    }

    private static void limitBeforeBootstrap(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        int limit = kernel.maxCallDepth();
        Verify.isTrue(limit >= 1, "maxCallDepth() before the bootstrap is below 1");
        Verify.isTrue(scene.bootstrapRuns() == 0,
                "maxCallDepth() ran the bootstrap step");
    }

    private static void isPerThread(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String parkedName = KernelNames.exactName();
        String otherName = KernelNames.aliasName();
        KernelHold hold = new KernelHold(waits);
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_SIZE, POOL_NAME);
        try {
            KernelScene scene = new KernelScene();
            Dive parked = new Dive(scene, parkedName, hold.command(0));
            Dive other = new Dive(scene, otherName);
            scene.command(parkedName, parked).command(otherName, other).defaultTo(parkedName);
            ConsoleKernel kernel = scene.start(factory);
            int limit = KernelDepthChain.readLimit(kernel);
            Future<Boolean> held = pool.submit(() -> {
                expectRuns(kernel, parked, limit);
                return Boolean.TRUE;
            });
            hold.awaitEntered();
            Verify.isTrue(parked.entered() == limit,
                    "the held chain was not at the level of maxCallDepth");
            Future<Boolean> free = pool.submit(() -> {
                expectRuns(kernel, other, limit);
                return Boolean.TRUE;
            });
            ConcurrentRun.joinAll(only(free),
                    waits.startSeconds(), THREAD, THREADS);
            hold.release();
            ConcurrentRun.joinAll(only(held),
                    waits.startSeconds(), THREAD, THREADS);
        } finally {
            hold.release();
            pool.shutdownNow();
        }
    }

    private static void handoffStartsAtLevelOne(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String outerName = KernelNames.exactName();
        String otherName = KernelNames.aliasName();
        AtomicInteger limitRef = new AtomicInteger();
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_SIZE, POOL_NAME);
        try {
            KernelScene scene = new KernelScene();
            Dive other = new Dive(scene, otherName);
            KitCommand handoff = (arguments, output, errors) -> {
                Future<Boolean> elsewhere = pool.submit(() -> {
                    expectRuns(scene.kernel(), other, limitRef.get());
                    return Boolean.TRUE;
                });
                ConcurrentRun.joinAll(only(elsewhere),
                        waits.startSeconds(), THREAD, THREADS);
                return 0;
            };
            Dive outer = new Dive(scene, outerName, handoff);
            scene.command(outerName, outer).command(otherName, other).defaultTo(outerName);
            ConsoleKernel kernel = scene.start(factory);
            int limit = KernelDepthChain.readLimit(kernel);
            limitRef.set(limit);
            Future<Boolean> chain = pool.submit(() -> {
                expectRuns(kernel, outer, limit);
                return Boolean.TRUE;
            });
            ConcurrentRun.joinAll(only(chain),
                    waits.startSeconds(), THREAD, THREADS);
        } finally {
            pool.shutdownNow();
        }
    }

    private static void nestedStaysInOuterUnit(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String leaf = KernelNames.exactName();
        String outer = KernelNames.aliasName();
        KernelScene scene = new KernelScene();
        scene.command(leaf, KernelCommands.writeLine(OUTPUT_LINE, 0))
                .command(outer, (arguments, output, errors) -> {
                    int called = scene.kernel().call(
                            leaf, Collections.<String>emptyList(), output, errors);
                    return called
                            + scene.kernel().handle(KernelExpect.tokens(leaf), output, errors);
                })
                .defaultTo(leaf);
        ConsoleKernel kernel = scene.start(factory);
        boolean isNested = KernelDepthChain.readLimit(kernel) >= MIN_NESTED_LIMIT;
        List<String> ran = KernelExpect.tokens(isNested ? outer : leaf);
        KernelExpect.Run run = KernelExpect.handle(kernel, ran);
        String line = OUTPUT_LINE + System.lineSeparator();
        String expected = isNested ? line + line : line;
        Verify.isTrue(run.status() == 0 && run.text().equals(expected),
                "the handle did not run the unit and its nested commands");
        Verify.isTrue(scene.bootstrapRuns() == 1,
                "a nested call or handle ran the bootstrap step again");
        Verify.isTrue(scene.endCalls().isEmpty(),
                "a nested call or handle ran the end step");
        kernel.terminate(ran, 0);
        Verify.isTrue(scene.endCalls().size() == 1,
                "the outer unit did not end exactly once after terminate");
    }

    private static Ran runChain(
            Function<KernelFixture, ? extends ConsoleKernel> factory, boolean viaHandle) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene();
        KernelDepthChain chain = new KernelDepthChain(scene, name, viaHandle);
        scene.command(name, chain.hop()).defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        int limit = KernelDepthChain.readLimit(kernel);
        StringWriter sink = new StringWriter();
        PrintWriter output = new PrintWriter(sink);
        StringWriter errorSink = new StringWriter();
        PrintWriter errors = new PrintWriter(errorSink);
        KernelDepthChain.Result result = chain.run(kernel, limit, output, errors);
        output.flush();
        errors.flush();
        return new Ran(limit, result, sink.toString(), errorSink.toString());
    }

    private static void expectRuns(ConsoleKernel kernel, Dive dive, int limit) {
        dive.arm(limit, NO_FAILURE);
        int status = kernel.call(
                dive.name, Collections.<String>emptyList(), quietWriter(), quietWriter());
        Verify.isTrue(status == 0 && dive.entered() == limit,
                "a chain after an earlier chain did not run exactly the levels of maxCallDepth");
    }

    private static void expectRefusedAt(ConsoleKernel kernel, Dive dive, int limit) {
        dive.arm(limit + 1, NO_FAILURE);
        KernelExpect.expectUsage(
                () -> kernel.call(
                        dive.name, Collections.<String>emptyList(), quietWriter(),
                        quietWriter()));
        Verify.isTrue(dive.entered() == limit,
                "the call past the limit ran a level beyond maxCallDepth");
    }

    private static void expectFailsAt(
            ConsoleKernel kernel, Dive dive, int limit, int failLevel) {
        dive.arm(limit, failLevel);
        try {
            kernel.call(
                    dive.name, Collections.<String>emptyList(), quietWriter(), quietWriter());
        } catch (RuntimeException expected) {
            return;
        }
        Verify.fail("a command that failed inside a nested chain did not fail the call");
    }

    private static List<Future<Boolean>> only(Future<Boolean> future) {
        List<Future<Boolean>> futures = new ArrayList<>();
        futures.add(future);
        return futures;
    }

    private static PrintWriter quietWriter() {
        return new PrintWriter(new StringWriter());
    }
}

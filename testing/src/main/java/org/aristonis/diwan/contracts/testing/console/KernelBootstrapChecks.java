// --- about start ---
// desc: The checks of the bootstrap guard of a console kernel: on one thread the step runs once
// over every entry in any order and a failed bootstrap is final; on several threads a second
// caller waits for the running step, a failure releases every waiter with that failure, and a
// call from the thread running the step is a usage error at once.
// outline: KernelBootstrapChecks, Waiter, of, runsOnce, failureIsFinal, secondCallerWaits,
// failureReleasesWaiters, reentryIsUsage, reenter, attempt, expectBootstrapFailure,
// expectFailureWithoutBody, expectCauseHolds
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the once-only bootstrap guard of a console kernel: the bootstrap step runs
 * exactly once over an explicit bootstrap, a call, a handle and the command names in any order, a
 * second caller waits for a running step, and a failed bootstrap is final for the kernel object
 * and reaches every waiting caller.
 *
 * <p>Check names have the shape {@code kernel.bootstrap.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The failing step throws a kit fault, never a message with a value. A check with
 * several threads holds the step on a latch, waits until the second caller is parked inside the
 * bootstrap, and releases the hold and shuts its pool down in a {@code finally} block; it never
 * sleeps and never measures time.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelBootstrapChecks {

    private static final String OUTPUT_LINE = "the bootstrap body ran";
    private static final String FAULT_TEXT = "the bootstrap step failed on purpose";
    private static final int BODY_STATUS = 3;
    private static final int ONE_RUN = 1;
    private static final int POOL_SECOND_CALLER = 2;
    private static final int POOL_TWO_WAITERS = 3;
    private static final int MAX_CAUSE_STEPS = 32;
    private static final String POOL_NAME = "kernel-bootstrap";
    private static final String THREAD = "bootstrap check thread";
    private static final String THREADS = "bootstrap check threads";

    private KernelBootstrapChecks() {}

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
        checks.add(new ContractCheck("kernel.bootstrap.runsOnce",
                () -> runsOnce(factory)));
        checks.add(new ContractCheck("kernel.bootstrap.failureIsFinal",
                () -> failureIsFinal(factory)));
        checks.add(new ContractCheck("kernel.bootstrap.secondCallerWaits",
                () -> secondCallerWaits(factory, waits)));
        checks.add(new ContractCheck("kernel.bootstrap.failureReleasesWaiters",
                () -> failureReleasesWaiters(factory, waits)));
        checks.add(new ContractCheck("kernel.bootstrap.reentryIsUsage",
                () -> reentryIsUsage(factory, waits)));
        return checks;
    }

    private static void runsOnce(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        List<String> names = KernelExpect.commandNames(kernel);
        Verify.isTrue(names.contains(name),
                "commandNames did not list the registered command after the first entry");
        Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                "the first entry did not run the bootstrap step exactly once");
        KernelExpect.Run handled = KernelExpect.handle(kernel, KernelExpect.tokens(name));
        KernelExpect.exactLine(handled.text(), OUTPUT_LINE);
        Verify.isTrue(handled.status() == BODY_STATUS,
                "handle did not return the status of the command after the bootstrap");
        KernelExpect.Run called =
                KernelExpect.call(kernel, name, Collections.<String>emptyList());
        KernelExpect.exactLine(called.text(), OUTPUT_LINE);
        Verify.isTrue(called.status() == BODY_STATUS,
                "call did not return the status of the command after the bootstrap");
        kernel.bootstrap();
        KernelExpect.commandNames(kernel);
        Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                "the bootstrap step ran again after the first entry");
    }

    private static void failureIsFinal(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .onBootstrap(() -> {
                    throw new KernelFaults.DiwanFault(FAULT_TEXT);
                })
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        expectBootstrapFailure(kernel::bootstrap, "the first bootstrap");
        Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                "the failing bootstrap step did not run exactly once");
        expectBootstrapFailure(kernel::bootstrap, "a second explicit bootstrap");
        PrintWriter output = new PrintWriter(new StringWriter());
        expectBootstrapFailure(
                () -> kernel.call(name, Collections.<String>emptyList(), output, output),
                "call after a failed bootstrap");
        expectBootstrapFailure(kernel::commandNames, "commandNames after a failed bootstrap");
        expectFailureWithoutBody(KernelExpect.handle(kernel, KernelExpect.tokens(name)),
                "after a failed bootstrap");
        Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                "a failed bootstrap step ran again");
    }

    private static void secondCallerWaits(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String name = KernelNames.exactName();
        KernelHold hold = new KernelHold(waits);
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .onBootstrap(hold.step())
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_SECOND_CALLER, POOL_NAME);
        try {
            Future<Boolean> first = pool.submit(() -> {
                kernel.bootstrap();
                return Boolean.TRUE;
            });
            hold.awaitEntered();
            AtomicReference<KernelExpect.Run> ran = new AtomicReference<>();
            Waiter second = Waiter.start(pool, () -> ran.set(
                    KernelExpect.call(kernel, name, Collections.<String>emptyList())));
            second.awaitWaiting("the second caller of the bootstrap");
            Verify.isTrue(!second.future.isDone(),
                    "the second caller returned before the bootstrap step ended");
            Verify.isTrue(hold.entries() == ONE_RUN && scene.bootstrapRuns() == ONE_RUN,
                    "the bootstrap step did not run exactly once while a caller waited");
            hold.release();
            ConcurrentRun.joinAll(Arrays.asList(first, second.future),
                    waits.startSeconds(), THREAD, THREADS);
            Throwable secondFailure = second.outcome.get();
            if (secondFailure != null && ran.get() == null) {
                Verify.fail("the second caller failed with "
                        + secondFailure.getClass().getName() + " instead of running the command");
            }
            KernelExpect.exactLine(ran.get().text(), OUTPUT_LINE);
            Verify.isTrue(ran.get().status() == BODY_STATUS,
                    "the second caller did not get the status of the command");
            Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                    "the bootstrap step ran again for the second caller");
        } finally {
            hold.release();
            pool.shutdownNow();
        }
    }

    private static void failureReleasesWaiters(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String name = KernelNames.exactName();
        KernelFaults.PlainFault fault = new KernelFaults.PlainFault(FAULT_TEXT);
        KernelHold hold = new KernelHold(waits, fault);
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .onBootstrap(hold.step())
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_TWO_WAITERS, POOL_NAME);
        try {
            Waiter first = Waiter.start(pool, kernel::bootstrap);
            hold.awaitEntered();
            PrintWriter output = new PrintWriter(new StringWriter());
            Waiter viaCall = Waiter.start(pool,
                    () -> kernel.call(name, Collections.<String>emptyList(), output, output));
            viaCall.awaitWaiting("the waiting call of the bootstrap");
            Waiter viaBootstrap = Waiter.start(pool, kernel::bootstrap);
            viaBootstrap.awaitWaiting("the waiting second bootstrap");
            hold.release();
            ConcurrentRun.joinAll(
                    Arrays.asList(first.future, viaCall.future, viaBootstrap.future),
                    waits.startSeconds(), THREAD, THREADS);
            expectCauseHolds(first, fault, "the caller that ran the step");
            expectCauseHolds(viaCall, fault, "the waiting call");
            expectCauseHolds(viaBootstrap, fault, "the waiting second bootstrap");
            Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                    "the failing bootstrap step did not run exactly once");
        } finally {
            hold.release();
            pool.shutdownNow();
        }
    }

    private static void reentryIsUsage(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
        List<Throwable> problems = Collections.synchronizedList(new ArrayList<Throwable>());
        AtomicBoolean attempted = new AtomicBoolean();
        scene.onBootstrap(() -> reenter(scene, name, problems, attempted));
        ConsoleKernel kernel = scene.start(factory);
        KernelThreads.runWithin(kernel::bootstrap, waits.startSeconds());
        KernelExpect.Run called =
                KernelExpect.call(kernel, name, Collections.<String>emptyList());
        KernelExpect.exactLine(called.text(), OUTPUT_LINE);
        Verify.isTrue(called.status() == BODY_STATUS,
                "a call after a bootstrap with re-entering calls did not run the command");
        Verify.isTrue(attempted.get(), "the bootstrap step made no re-entering call");
        if (!problems.isEmpty()) {
            throw new AssertionError(
                    "a call from the thread running the bootstrap was not a usage error",
                    problems.get(0));
        }
        kernel.bootstrap();
        Verify.isTrue(scene.bootstrapRuns() == ONE_RUN,
                "a re-entering call ran the bootstrap step again");
    }

    /** Makes the four re-entering calls from the bootstrap step and records every miss. */
    private static void reenter(KernelScene scene, String name, List<Throwable> problems,
            AtomicBoolean attempted) {
        if (!attempted.compareAndSet(false, true)) {
            return;
        }
        ConsoleKernel kernel = scene.kernel();
        PrintWriter output = new PrintWriter(new StringWriter());
        attempt(problems, "call from the bootstrap step", () -> KernelExpect.expectUsage(
                () -> kernel.call(name, Collections.<String>emptyList(), output, output)));
        attempt(problems, "handle from the bootstrap step", () -> expectFailureWithoutBody(
                KernelExpect.handle(kernel, KernelExpect.tokens(name)),
                "from the bootstrap step"));
        attempt(problems, "commandNames from the bootstrap step",
                () -> KernelExpect.expectUsage(kernel::commandNames));
        attempt(problems, "bootstrap from the bootstrap step",
                () -> KernelExpect.expectUsage(kernel::bootstrap));
    }

    /** Runs one re-entering attempt and records what went wrong without a value. */
    private static void attempt(List<Throwable> problems, String what, Runnable action) {
        try {
            action.run();
        } catch (Throwable failure) {
            problems.add(new AssertionError(
                    what + " did not behave as a usage error", Verify.valueFree(failure)));
        }
    }

    /** The outcome must be a DiwanException whose cause chain holds the very fault object. */
    private static void expectCauseHolds(Waiter waiter, Throwable fault, String what) {
        Throwable outcome = waiter.outcome.get();
        Verify.isTrue(outcome != null, what + " succeeded although the bootstrap step failed");
        Verify.isTrue(outcome instanceof DiwanException,
                what + " did not get a DiwanException from the failed bootstrap");
        Throwable current = outcome;
        for (int step = 0; current != null && step < MAX_CAUSE_STEPS; step++) {
            if (current == fault) {
                return;
            }
            current = current.getCause();
        }
        Verify.fail(what + " did not get the failure of the bootstrap step");
    }

    /** One thread that runs an action and keeps what it threw, so a check can park and join it. */
    private static final class Waiter {

        private final AtomicReference<Thread> thread = new AtomicReference<>();
        private final CountDownLatch started = new CountDownLatch(1);
        private final AtomicReference<Throwable> outcome = new AtomicReference<>();
        private Future<Boolean> future;

        static Waiter start(ExecutorService pool, Runnable action) {
            Waiter waiter = new Waiter();
            waiter.future = pool.submit(() -> {
                waiter.thread.set(Thread.currentThread());
                waiter.started.countDown();
                try {
                    action.run();
                } catch (RuntimeException failure) {
                    waiter.outcome.set(failure);
                }
                return Boolean.TRUE;
            });
            return waiter;
        }

        void awaitWaiting(String what) {
            ConcurrentRun.awaitLatch(started, ConcurrentRun.START_WAIT_SECONDS,
                    what + " never started", THREADS);
            ConcurrentRun.awaitBlocked(thread.get(), future, what);
        }
    }

    /** The entry must throw a {@link DiwanException}; any other outcome fails the check. */
    private static void expectBootstrapFailure(Runnable entry, String what) {
        try {
            entry.run();
        } catch (DiwanException expected) {
            return;
        } catch (RuntimeException other) {
            throw new AssertionError(
                    what + " threw " + other.getClass().getName()
                            + " instead of a DiwanException",
                    Verify.valueFree(other));
        }
        throw Verify.failure(what + " did not fail after the bootstrap step failed");
    }

    private static void expectFailureWithoutBody(KernelExpect.Run ran, String when) {
        KernelExpect.expectOneFailureLine(ran, when);
        Verify.isTrue(!ran.text().contains(OUTPUT_LINE), "handle ran a command body " + when);
    }
}

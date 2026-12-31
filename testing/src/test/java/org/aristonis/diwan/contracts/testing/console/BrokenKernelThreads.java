// --- about start ---
// desc: Test-only broken kernels for the bootstrap, depth and unit checks, one row per defect.
// outline: BrokenKernelThreads, allCases, PerEntryBootstrap, RetryingBootstrap,
// ReadyEarlyBootstrap, SkippingBootstrap, ReplacedFailureBootstrap, SelfWaitingBootstrap,
// ReentryRerunBootstrap, PerEntryBootstrapGuard, RetryingBootstrapGuard, ReadyEarlyGuard,
// SkippingGuard, ReplacedFailureGuard, SelfWaitingGuard, ReentryRerunGuard, ReplacedFailure,
// DepthShiftedKernel,
// HandleUncountedKernel, DepthKeptKernel, ConstantMessageKernel, ZeroLimitKernel,
// BootstrappingLimitKernel, NoLimitKernel, SharedDepthKernel, NestedEndKernel,
// SerialUnitsKernel, SharedArgumentsKernel, SharedStartKernel
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the reference kernel whose defect is in the bootstrap guard, the depth
 * limit or the unit of work.
 *
 * <p>Each variant is a small subclass of {@link ReferenceKernel}, or of the guard it returns from
 * {@code newBootstrap}, that overrides one seam, and each row names the checks it must fail. A
 * later row is added to {@link #allCases()} only.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenKernelThreads {

    private static final String DEPTH_LIMIT = "kernel.depth.limitRunsNLevels";
    private static final String DEPTH_HANDLE = "kernel.depth.handleCountsAsNested";
    private static final String DEPTH_RESTORED = "kernel.depth.restoredAfterFailure";
    private static final String DEPTH_BEFORE_BOOTSTRAP = "kernel.depth.limitBeforeBootstrap";
    private static final String DEPTH_THREAD = "kernel.depth.isPerThread";
    private static final String DEPTH_HANDOFF = "kernel.depth.handoffStartsAtLevelOne";
    private static final String DEPTH_NESTED_UNIT = "kernel.depth.nestedStaysInOuterUnit";

    /** The row whose units wait for each other; run it with {@link #SERIAL_WAITS}. */
    static final String ONE_AT_A_TIME = "unitsRunOneAtATime";

    /** Limits whose probe ends before a waiting unit of that row gives up and runs. */
    static final KernelWaits SERIAL_WAITS =
            new KernelWaits(KernelWaits.STANDARD.startSeconds(), 1);

    private static final String UNITS_ONCE = "kernel.units.bootstrapOnceOverManyUnits";
    private static final String UNITS_CONCURRENT = "kernel.units.concurrentUnitsKeepOwnWriters";
    private static final long SERIAL_WAIT_SECONDS = 3;
    private static final int OVER_CAP = 2000;
    private static final int SMALL_LIMIT = 3;

    private BrokenKernelThreads() {}

    /**
     * Builds the rows of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> allCases() {
        List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> cases =
                new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "bootstrapPerEntry",
                        fixture -> new PerEntryBootstrap(fixture),
                        "kernel.bootstrap.runsOnce",
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.secondCallerWaits",
                        "kernel.bootstrap.failureReleasesWaiters",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.nestedStaysInOuterUnit",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.units.concurrentUnitsKeepOwnWriters"));
        cases.add(
                new BrokenCase<>(
                        "failedBootstrapRetried",
                        fixture -> new RetryingBootstrap(fixture),
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.failureReleasesWaiters"));
        cases.add(
                new BrokenCase<>(
                        "readyBeforeFinished",
                        fixture -> new ReadyEarlyBootstrap(fixture),
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.bootstrap.secondCallerWaits",
                        "kernel.bootstrap.failureReleasesWaiters"));
        cases.add(
                new BrokenCase<>(
                        "waitersDoNotWait",
                        fixture -> new SkippingBootstrap(fixture),
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.bootstrap.secondCallerWaits",
                        "kernel.bootstrap.failureReleasesWaiters"));
        cases.add(
                new BrokenCase<>(
                        "waiterGetsOtherFailure",
                        fixture -> new ReplacedFailureBootstrap(fixture),
                        "kernel.bootstrap.failureReleasesWaiters"));
        cases.add(
                new BrokenCase<>(
                        "waitsOnItself",
                        fixture -> new SelfWaitingBootstrap(fixture),
                        "kernel.bootstrap.reentryIsUsage"));
        cases.add(
                new BrokenCase<>(
                        "reentryRunsStepAgain",
                        fixture -> new ReentryRerunBootstrap(fixture),
                        "kernel.bootstrap.reentryIsUsage"));
        cases.add(
                new BrokenCase<>(
                        "depthOffByOne",
                        fixture -> new DepthShiftedKernel(fixture),
                        DEPTH_LIMIT,
                        DEPTH_HANDLE,
                        DEPTH_RESTORED,
                        DEPTH_THREAD,
                        DEPTH_HANDOFF,
                        UNITS_ONCE));
        cases.add(
                new BrokenCase<>(
                        "handleNotNested",
                        fixture -> new HandleUncountedKernel(fixture),
                        DEPTH_HANDLE));
        cases.add(
                new BrokenCase<>(
                        "depthNotRestored",
                        fixture -> new DepthKeptKernel(fixture),
                        "kernel.status.terminateGetsHandleStatus",
                        "kernel.terminate.handleUnitEndsOncePerRun",
                        "kernel.terminate.endStepExceptionStaysInside",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.units.bootstrapOnceOverManyUnits"));
        cases.add(
                new BrokenCase<>(
                        "messageNamesConstant",
                        fixture -> new ConstantMessageKernel(fixture),
                        DEPTH_LIMIT));
        cases.add(
                new BrokenCase<>(
                        "limitAboveCap",
                        fixture -> new ReferenceKernel(fixture, OVER_CAP),
                        "kernel.depth.limitRunsNLevels",
                        "kernel.depth.handleCountsAsNested",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.depth.isPerThread",
                        "kernel.depth.handoffStartsAtLevelOne",
                        "kernel.depth.nestedStaysInOuterUnit",
                        "kernel.units.bootstrapOnceOverManyUnits"));
        cases.add(
                new BrokenCase<>(
                        "limitZero",
                        fixture -> new ZeroLimitKernel(fixture),
                        "kernel.lookup.exactNameRuns",
                        "kernel.lookup.aliasRunsSameBody",
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.args.tokensAfterNameInOrder",
                        "kernel.args.emptyListReachesTheCommand",
                        "kernel.args.emptyHandleRunsDefault",
                        "kernel.args.callerListChangeIsNotSeen",
                        "kernel.nulls.callRejectsNull",
                        "kernel.nulls.handleRejectsNull",
                        "kernel.nulls.nullRefusedBeforeAnyWork",
                        "kernel.writer.outputGoesToCallersWriter",
                        "kernel.writer.flushedBeforeReturn",
                        "kernel.writer.neverClosed",
                        "kernel.writer.errorStateKeepsStatus",
                        "kernel.writer.commandGetsBothWriters",
                        "kernel.writer.oneWriterFormKeepsErrors",
                        "kernel.status.passesThroughInRange",
                        "kernel.status.outOfRangeIsOne",
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.throwable.messageLineBreaksAreSpaces",
                        "kernel.throwable.callKeepsDiwanExceptionSame",
                        "kernel.throwable.callWrapsOtherAsUnknown",
                        "kernel.throwable.errorPropagates",
                        "kernel.throwable.interruptFlagIsKept",
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.failingCommandKeepsArgumentOut",
                        "kernel.privacy.unknownCommandKeepsArgumentOut",
                        "kernel.privacy.foreignExceptionKeepsMessageOut",
                        "kernel.terminate.neverAfterCall",
                        "kernel.terminate.endStepExceptionStaysInside",
                        "kernel.terminate.endStepErrorPropagates",
                        "kernel.bootstrap.runsOnce",
                        "kernel.bootstrap.secondCallerWaits",
                        "kernel.bootstrap.failureReleasesWaiters",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.limitRunsNLevels",
                        "kernel.depth.handleCountsAsNested",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.depth.limitBeforeBootstrap",
                        "kernel.depth.isPerThread",
                        "kernel.depth.handoffStartsAtLevelOne",
                        "kernel.depth.nestedStaysInOuterUnit",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.units.concurrentUnitsKeepOwnWriters",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "limitReadBootstraps",
                        fixture -> new BootstrappingLimitKernel(fixture),
                        DEPTH_BEFORE_BOOTSTRAP));
        cases.add(
                new BrokenCase<>(
                        "noLimit",
                        fixture -> new NoLimitKernel(fixture),
                        DEPTH_LIMIT,
                        DEPTH_HANDLE,
                        DEPTH_RESTORED,
                        UNITS_ONCE));
        cases.add(
                new BrokenCase<>(
                        "depthInField",
                        fixture -> new SharedDepthKernel(fixture),
                        DEPTH_THREAD,
                        DEPTH_HANDOFF));
        cases.add(
                new BrokenCase<>(
                        "nestedEndStep",
                        fixture -> new NestedEndKernel(fixture),
                        "kernel.terminate.handleUnitEndsOncePerRun",
                        "kernel.depth.nestedStaysInOuterUnit"));
        cases.add(
                new BrokenCase<>(
                        ONE_AT_A_TIME,
                        fixture -> new SerialUnitsKernel(fixture),
                        UNITS_CONCURRENT));
        cases.add(
                new BrokenCase<>(
                        "argumentsInSharedField",
                        fixture -> new SharedArgumentsKernel(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.units.concurrentUnitsKeepOwnWriters",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "unitStartInSharedField",
                        fixture -> new SharedStartKernel(fixture),
                        UNITS_CONCURRENT));
        return cases;
    }

    /** Runs the bootstrap step on every entry instead of once. */
    private static final class PerEntryBootstrap extends ReferenceKernel {

        PerEntryBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new PerEntryBootstrapGuard(step);
        }
    }

    /** The guard of {@link PerEntryBootstrap}. */
    private static final class PerEntryBootstrapGuard extends ReferenceBootstrap {

        PerEntryBootstrapGuard(Runnable step) {
            super(step);
        }

        @Override
        boolean runPerEntry() {
            return true;
        }
    }

    /** Runs the bootstrap step again after it has failed. */
    private static final class RetryingBootstrap extends ReferenceKernel {

        RetryingBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new RetryingBootstrapGuard(step);
        }
    }

    /** The guard of {@link RetryingBootstrap}. */
    private static final class RetryingBootstrapGuard extends ReferenceBootstrap {

        RetryingBootstrapGuard(Runnable step) {
            super(step);
        }

        @Override
        boolean retryAfterFailure() {
            return true;
        }
    }

    /** Marks the kernel ready before the step ends, and lets a caller pass once it is ready. */
    private static final class ReadyEarlyBootstrap extends ReferenceKernel {

        ReadyEarlyBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new ReadyEarlyGuard(step);
        }
    }

    /** The guard of {@link ReadyEarlyBootstrap}. */
    private static final class ReadyEarlyGuard extends ReferenceBootstrap {

        ReadyEarlyGuard(Runnable step) {
            super(step);
        }

        @Override
        void bootstrap() {
            if (isReady()) {
                return;
            }
            super.bootstrap();
        }

        @Override
        boolean readyBeforeFinished() {
            return true;
        }
    }

    /** Lets a caller that arrives while another is in the bootstrap return without waiting. */
    private static final class SkippingBootstrap extends ReferenceKernel {

        SkippingBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new SkippingGuard(step);
        }
    }

    /** The guard of {@link SkippingBootstrap}. */
    private static final class SkippingGuard extends ReferenceBootstrap {

        private final AtomicInteger inFlight = new AtomicInteger();

        SkippingGuard(Runnable step) {
            super(step);
        }

        @Override
        void bootstrap() {
            if (inFlight.getAndIncrement() > 0) {
                inFlight.decrementAndGet();
                return;
            }
            try {
                super.bootstrap();
            } finally {
                inFlight.decrementAndGet();
            }
        }
    }

    /** Gives a waiting caller a new failure that does not carry the failure of the step. */
    private static final class ReplacedFailureBootstrap extends ReferenceKernel {

        ReplacedFailureBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new ReplacedFailureGuard(step);
        }
    }

    /** The guard of {@link ReplacedFailureBootstrap}. */
    private static final class ReplacedFailureGuard extends ReferenceBootstrap {

        private final AtomicReference<Thread> first = new AtomicReference<>();

        ReplacedFailureGuard(Runnable step) {
            super(step);
        }

        @Override
        void bootstrap() {
            first.compareAndSet(null, Thread.currentThread());
            try {
                super.bootstrap();
            } catch (DiwanException failure) {
                if (first.get() == Thread.currentThread()) {
                    throw failure;
                }
                throw new ReplacedFailure(failure);
            }
        }
    }

    /** A failure with the code and context of another one but without its cause. */
    private static final class ReplacedFailure extends DiwanException {

        private static final long serialVersionUID = 1L;

        ReplacedFailure(DiwanException original) {
            super(original.errorCode(), "the failure was replaced", original.context(), null);
        }
    }

    /** Blocks a re-entering call on a latch instead of refusing it, a wait on itself. */
    private static final class SelfWaitingBootstrap extends ReferenceKernel {

        SelfWaitingBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new SelfWaitingGuard(step);
        }
    }

    /** The guard of {@link SelfWaitingBootstrap}; the check's pool interrupt frees the wait. */
    private static final class SelfWaitingGuard extends ReferenceBootstrap {

        private final CountDownLatch never = new CountDownLatch(1);

        SelfWaitingGuard(Runnable step) {
            super(step);
        }

        @Override
        void waitOnSelf() {
            try {
                never.await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Treats the thread running the step as a new caller and runs the step again once. */
    private static final class ReentryRerunBootstrap extends ReferenceKernel {

        ReentryRerunBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceBootstrap newBootstrap(Runnable step) {
            return new ReentryRerunGuard(step);
        }
    }

    /** The guard of {@link ReentryRerunBootstrap}. */
    private static final class ReentryRerunGuard extends ReferenceBootstrap {

        private final Runnable step;
        private final ThreadLocal<Boolean> inside = new ThreadLocal<>();

        ReentryRerunGuard(Runnable step) {
            super(step);
            this.step = step;
        }

        @Override
        void bootstrap() {
            if (inside.get() == null) {
                inside.set(Boolean.TRUE);
                try {
                    super.bootstrap();
                } finally {
                    inside.remove();
                }
                return;
            }
            step.run();
        }
    }

    /** Counts the top-level call as two levels, so one level too few runs. */
    private static final class DepthShiftedKernel extends ReferenceKernel {

        DepthShiftedKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int levelFor(int before, boolean handle) {
            return before == 0 ? 2 : before + 1;
        }
    }

    /** Leaves a handle made from inside a command at the depth of its caller. */
    private static final class HandleUncountedKernel extends ReferenceKernel {

        HandleUncountedKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int levelFor(int before, boolean handle) {
            return handle && before > 0 ? before : before + 1;
        }
    }

    /** Keeps the depth of a call after it ends, even a failed one. */
    private static final class DepthKeptKernel extends ReferenceKernel {

        DepthKeptKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void restoreDepth(int before) {
            // The depth is left as the finished call set it.
        }
    }

    /** Names the default constant in the error instead of the limit it really uses. */
    private static final class ConstantMessageKernel extends ReferenceKernel {

        ConstantMessageKernel(KernelFixture fixture) {
            super(fixture, SMALL_LIMIT);
        }

        @Override
        protected String tooDeepMessage(int limit) {
            return "nested calls are limited to " + DEFAULT_MAX_CALL_DEPTH + " levels";
        }
    }

    /** Reports a limit below 1. */
    private static final class ZeroLimitKernel extends ReferenceKernel {

        ZeroLimitKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        public int maxCallDepth() {
            return 0;
        }
    }

    /** Runs the bootstrap step when the limit is read. */
    private static final class BootstrappingLimitKernel extends ReferenceKernel {

        BootstrappingLimitKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        public int maxCallDepth() {
            bootstrap();
            return super.maxCallDepth();
        }
    }

    /** Never grows the depth, so no call is ever refused. */
    private static final class NoLimitKernel extends ReferenceKernel {

        NoLimitKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int levelFor(int before, boolean handle) {
            return 0;
        }
    }

    /** Keeps one depth for every thread in a field. */
    private static final class SharedDepthKernel extends ReferenceKernel {

        private final AtomicInteger depth = new AtomicInteger();

        SharedDepthKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int currentDepth() {
            return depth.get();
        }

        @Override
        protected void storeDepth(int level) {
            depth.set(level);
        }
    }

    /** Runs the end step when a nested handle ends, inside the outer unit. */
    private static final class NestedEndKernel extends ReferenceKernel {

        NestedEndKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean terminatesNestedHandle() {
            return true;
        }
    }

    /**
     * Lets one top-level unit run at a time: a unit that finds another running waits for it, up
     * to a bound that is longer than the probe of {@link #SERIAL_WAITS}, and then runs anyway.
     */
    private static final class SerialUnitsKernel extends ReferenceKernel {

        private final ReentrantLock turn = new ReentrantLock();

        SerialUnitsKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            try {
                turn.tryLock(SERIAL_WAIT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            super.finishRun(output, errors);
            if (currentDepth() == 0 && turn.isHeldByCurrentThread()) {
                turn.unlock();
            }
        }
    }

    /**
     * Keeps the argument list of a running unit in a field and gives it to a second unit that
     * starts while the first is still running.
     */
    private static final class SharedArgumentsKernel extends ReferenceKernel {

        private final AtomicInteger running = new AtomicInteger();
        private volatile List<String> latest = new ArrayList<>();

        SharedArgumentsKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected List<String> copyArguments(List<String> arguments) {
            List<String> own = super.copyArguments(arguments);
            if (currentDepth() != 0) {
                return own;
            }
            List<String> held = latest;
            latest = own;
            return running.getAndIncrement() > 0 ? held : own;
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            super.finishRun(output, errors);
            if (currentDepth() == 0) {
                running.decrementAndGet();
            }
        }
    }

    /**
     * Keeps the start stamp of the latest unit in a field shared by all units and writes an extra
     * line when a unit ends after another one started.
     */
    private static final class SharedStartKernel extends ReferenceKernel {

        private final AtomicInteger stamps = new AtomicInteger();
        private final ThreadLocal<Integer> own = new ThreadLocal<>();
        private volatile int latest;

        SharedStartKernel(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            int stamp = stamps.incrementAndGet();
            own.set(stamp);
            latest = stamp;
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            if (currentDepth() == 0 && own.get() != null && own.get() != latest) {
                output.println("late " + latest);
            }
            super.finishRun(output, errors);
        }
    }
}

// --- about start ---
// desc: Test-only broken kernels for the checks of values a kernel passes and returns, one row
// per defect: arguments first, later groups append their rows (names order is the last group).
// outline: BrokenKernelValues, allCases, KeepsCallerList, NullsAfterBootstrap, ClosesWriter,
// NoFlushOnError, LastOutputField, FlushesBeforeCommand, ClampsTo255, MasksTo255,
// PassesRawStatus, EndStepGetsOtherStatus, ExceptionEscapesHandle, CopiesForeignMessage,
// RewrapsDiwanException, DropsCause, ReplacesError, ForgetsInterrupt, UnknownWrapsForeignCause,
// UnknownReportedAsInternal, ForeignCaused, FailureIsZero, CopiesMessageIntoWrapper,
// TerminateWithoutUnitRuns, TerminateAfterCallRuns, NestedHandleEnds,
// EndStepExceptionEscapes, EndStepErrorSwallowed,
// FailureLineHoldsArguments, UnknownMessageHoldsArguments,
// CollatorSort, NumericNameOrder, InsertionOrder, ArraysAsListNames, CachedNames,
// SharedWritableNames, RepeatsAName, FailureLineToOutput,
// MessageKeepsLineBreaks, ErrorsNotFlushed,
// FailedCallNotFlushed, FailedCallWritesLine, ErrorsClosed, CommandGetsOutputTwice,
// OneWriterFormDropsErrors, NullErrorsAccepted, unread
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the reference kernel whose defect is in a value it passes to a command or
 * returns to a caller: the arguments, the null checks, the two writers and the status.
 *
 * <p>Each variant is a small subclass of {@link ReferenceKernel} that overrides one seam, and
 * each row names the checks it must fail. A later row is added to {@link #allCases()} only.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenKernelValues {

    private BrokenKernelValues() {}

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
                        "keepsCallerList",
                        fixture -> new KeepsCallerList(fixture),
                        "kernel.args.callerListChangeIsNotSeen"));
        cases.add(
                new BrokenCase<>(
                        "nullsAfterBootstrap",
                        fixture -> new NullsAfterBootstrap(fixture),
                        "kernel.nulls.nullRefusedBeforeAnyWork",
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.reentryIsUsage"));
        cases.add(
                new BrokenCase<>(
                        "closesWriter",
                        fixture -> new ClosesWriter(fixture),
                        "kernel.writer.neverClosed",
                        "kernel.depth.nestedStaysInOuterUnit"));
        cases.add(
                new BrokenCase<>(
                        "noFlushOnError",
                        fixture -> new NoFlushOnError(fixture),
                        "kernel.writer.flushedBeforeReturn"));
        cases.add(
                new BrokenCase<>(
                        "lastOutputField",
                        fixture -> new LastOutputField(fixture),
                        "kernel.writer.outputGoesToCallersWriter"));
        cases.add(
                new BrokenCase<>(
                        "flushesBeforeCommand",
                        fixture -> new FlushesBeforeCommand(fixture),
                        "kernel.writer.flushedBeforeReturn"));
        cases.add(
                new BrokenCase<>(
                        "clamp256To255",
                        fixture -> new ClampsTo255(fixture),
                        "kernel.status.outOfRangeIsOne"));
        cases.add(
                new BrokenCase<>(
                        "mask256To0",
                        fixture -> new MasksTo255(fixture),
                        "kernel.status.outOfRangeIsOne"));
        cases.add(
                new BrokenCase<>(
                        "passesRawStatus",
                        fixture -> new PassesRawStatus(fixture),
                        "kernel.status.outOfRangeIsOne"));
        cases.add(
                new BrokenCase<>(
                        "endStepGetsOtherStatus",
                        fixture -> new EndStepGetsOtherStatus(fixture),
                        "kernel.status.terminateGetsHandleStatus",
                        "kernel.terminate.handleUnitEndsOncePerRun"));
        cases.add(
                new BrokenCase<>(
                        "exceptionEscapesHandle",
                        fixture -> new ExceptionEscapesHandle(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.writer.flushedBeforeReturn",
                        "kernel.writer.neverClosed",
                        "kernel.writer.errorStateKeepsStatus",
                        "kernel.writer.failureLineGoesToErrors",
                        "kernel.writer.oneWriterFormKeepsErrors",
                        "kernel.throwable.handleTurnsExceptionIntoOne",
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.throwable.messageLineBreaksAreSpaces",
                        "kernel.throwable.interruptFlagIsKept",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.failingCommandKeepsArgumentOut",
                        "kernel.privacy.unknownCommandKeepsArgumentOut",
                        "kernel.privacy.foreignExceptionKeepsMessageOut",
                        "kernel.terminate.noUnitDoesNothing",
                        "kernel.terminate.handleUnitEndsOncePerRun",
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.handleCountsAsNested",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "copiesForeignMessage",
                        fixture -> new CopiesForeignMessage(fixture),
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.privacy.foreignExceptionKeepsMessageOut"));
        cases.add(
                new BrokenCase<>(
                        "copiesMessageIntoWrapper",
                        fixture -> new CopiesMessageIntoWrapper(fixture),
                        "kernel.throwable.callWrapsOtherAsUnknown",
                        "kernel.privacy.foreignExceptionKeepsMessageOut"));
        cases.add(
                new BrokenCase<>(
                        "rewrapsDiwanException",
                        fixture -> new RewrapsDiwanException(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.throwable.callKeepsDiwanExceptionSame",
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.limitRunsNLevels",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "dropsCause",
                        fixture -> new DropsCause(fixture),
                        "kernel.throwable.callWrapsOtherAsUnknown",
                        "kernel.throwable.interruptFlagIsKept"));
        cases.add(
                new BrokenCase<>(
                        "replacesError",
                        fixture -> new ReplacesError(fixture),
                        "kernel.writer.flushedBeforeReturn",
                        "kernel.writer.neverClosed",
                        "kernel.throwable.errorPropagates"));
        cases.add(
                new BrokenCase<>(
                        "forgetsInterrupt",
                        fixture -> new ForgetsInterrupt(fixture),
                        "kernel.throwable.interruptFlagIsKept"));
        cases.add(
                new BrokenCase<>(
                        "unknownWrapsForeignCause",
                        fixture -> new UnknownWrapsForeignCause(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.limitRunsNLevels",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "unknownReportedAsInternal",
                        fixture -> new UnknownReportedAsInternal(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.limitRunsNLevels",
                        "kernel.depth.restoredAfterFailure",
                        "kernel.units.bootstrapOnceOverManyUnits",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "failureIsZero",
                        fixture -> new FailureIsZero(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.writer.flushedBeforeReturn",
                        "kernel.writer.neverClosed",
                        "kernel.writer.errorStateKeepsStatus",
                        "kernel.writer.failureLineGoesToErrors",
                        "kernel.throwable.handleTurnsExceptionIntoOne",
                        "kernel.throwable.interruptFlagIsKept",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.terminate.noUnitDoesNothing",
                        "kernel.terminate.handleUnitEndsOncePerRun",
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.handleCountsAsNested",
                        "kernel.global.unitChangesNoGlobalState"));
        cases.add(
                new BrokenCase<>(
                        "failureLineHoldsArguments",
                        fixture -> new FailureLineHoldsArguments(fixture),
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.throwable.messageLineBreaksAreSpaces",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.failingCommandKeepsArgumentOut",
                        "kernel.privacy.unknownCommandKeepsArgumentOut",
                        "kernel.privacy.foreignExceptionKeepsMessageOut"));
        cases.add(
                new BrokenCase<>(
                        "unknownMessageHoldsArguments",
                        fixture -> new UnknownMessageHoldsArguments(fixture),
                        "kernel.unknown.callThrowsUsageWithoutForeignCause",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.unknownCommandKeepsArgumentOut"));
        cases.add(
                new BrokenCase<>(
                        "terminateWithoutUnitRuns",
                        fixture -> new TerminateWithoutUnitRuns(fixture),
                        "kernel.terminate.noUnitDoesNothing",
                        "kernel.terminate.neverAfterCall",
                        "kernel.units.bootstrapOnceOverManyUnits"));
        cases.add(
                new BrokenCase<>(
                        "terminateAfterCallRuns",
                        fixture -> new TerminateAfterCallRuns(fixture),
                        "kernel.terminate.neverAfterCall",
                        "kernel.units.bootstrapOnceOverManyUnits"));
        cases.add(
                new BrokenCase<>(
                        "nestedHandleEnds",
                        fixture -> new NestedHandleEnds(fixture),
                        "kernel.depth.nestedStaysInOuterUnit",
                        "kernel.terminate.handleUnitEndsOncePerRun"));
        cases.add(
                new BrokenCase<>(
                        "endStepExceptionEscapes",
                        fixture -> new EndStepExceptionEscapes(fixture),
                        "kernel.terminate.endStepExceptionStaysInside"));
        cases.add(
                new BrokenCase<>(
                        "endStepErrorSwallowed",
                        fixture -> new EndStepErrorSwallowed(fixture),
                        "kernel.terminate.endStepErrorPropagates"));
        cases.add(
                new BrokenCase<>(
                        "collatorSort",
                        fixture -> new CollatorSort(fixture),
                        "kernel.names.compareToOrder",
                        "kernel.names.readOnly",
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "insertionOrder",
                        fixture -> new InsertionOrder(fixture),
                        "kernel.names.compareToOrder",
                        "kernel.names.readOnly",
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "repeatsAName",
                        fixture -> new RepeatsAName(fixture),
                        "kernel.units.concurrentUnitsKeepOwnWriters",
                        "kernel.names.exactSet",
                        "kernel.names.compareToOrder",
                        "kernel.names.readOnly",
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "arraysAsListNames",
                        fixture -> new ArraysAsListNames(fixture),
                        "kernel.names.readOnly"));
        cases.add(
                new BrokenCase<>(
                        "liveViewNames",
                        fixture -> new CachedNames(fixture),
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "sharedWritableNames",
                        fixture -> new SharedWritableNames(fixture),
                        "kernel.names.readOnly",
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "numericNameOrder",
                        fixture -> new NumericNameOrder(fixture),
                        "kernel.names.compareToOrder",
                        "kernel.names.readOnly",
                        "kernel.names.snapshot"));
        cases.add(
                new BrokenCase<>(
                        "failureLineToOutput",
                        fixture -> new FailureLineToOutput(fixture),
                        "kernel.lookup.prefixIsUnknown",
                        "kernel.lookup.caseAndFoldIsUnknown",
                        "kernel.lookup.paddedNameIsUnknown",
                        "kernel.lookup.patternNameIsUnknown",
                        "kernel.writer.failureLineGoesToErrors",
                        "kernel.throwable.handleWritesOneFailureLine",
                        "kernel.throwable.messageLineBreaksAreSpaces",
                        "kernel.unknown.handleReturnsOneWithOneLine",
                        "kernel.privacy.failingCommandKeepsArgumentOut",
                        "kernel.privacy.foreignExceptionKeepsMessageOut",
                        "kernel.bootstrap.failureIsFinal",
                        "kernel.bootstrap.reentryIsUsage",
                        "kernel.depth.handleCountsAsNested"));
        cases.add(
                new BrokenCase<>(
                        "messageKeepsLineBreaks",
                        fixture -> new MessageKeepsLineBreaks(fixture),
                        "kernel.throwable.messageLineBreaksAreSpaces"));
        cases.add(
                new BrokenCase<>(
                        "errorsNotFlushed",
                        fixture -> new ErrorsNotFlushed(fixture),
                        "kernel.writer.flushedBeforeReturn"));
        cases.add(
                new BrokenCase<>(
                        "failedCallNotFlushed",
                        fixture -> new FailedCallNotFlushed(fixture),
                        "kernel.writer.flushedBeforeReturn"));
        cases.add(
                new BrokenCase<>(
                        "failedCallWritesLine",
                        fixture -> new FailedCallWritesLine(fixture),
                        "kernel.writer.failureLineGoesToErrors"));
        cases.add(
                new BrokenCase<>(
                        "errorsClosed",
                        fixture -> new ErrorsClosed(fixture),
                        "kernel.writer.neverClosed"));
        cases.add(
                new BrokenCase<>(
                        "commandGetsOutputTwice",
                        fixture -> new CommandGetsOutputTwice(fixture),
                        "kernel.writer.commandGetsBothWriters",
                        "kernel.depth.handleCountsAsNested",
                        "kernel.units.concurrentUnitsKeepOwnWriters"));
        cases.add(
                new BrokenCase<>(
                        "oneWriterFormDropsErrors",
                        fixture -> new OneWriterFormDropsErrors(fixture),
                        "kernel.writer.oneWriterFormKeepsErrors"));
        cases.add(
                new BrokenCase<>(
                        "nullErrorsAccepted",
                        fixture -> new NullErrorsAccepted(fixture),
                        "kernel.nulls.callRejectsNull",
                        "kernel.nulls.handleRejectsNull",
                        "kernel.nulls.nullRefusedBeforeAnyWork"));
        return cases;
    }

    /** Passes the caller's own list to the command instead of a copy. */
    private static final class KeepsCallerList extends ReferenceKernel {

        KeepsCallerList(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected List<String> copyArguments(List<String> arguments) {
            return arguments;
        }
    }

    /** Runs the bootstrap step before it checks the inputs for null. */
    private static final class NullsAfterBootstrap extends ReferenceKernel {

        NullsAfterBootstrap(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nullChecksFirst() {
            return false;
        }
    }

    /** Flushes each of the caller's writers and then closes it. */
    private static final class ClosesWriter extends ReferenceKernel {

        ClosesWriter(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishWriter(PrintWriter writer) {
            writer.flush();
            writer.close();
        }
    }

    /** Lets an Error leave without flushing the caller's writers. */
    private static final class NoFlushOnError extends ReferenceKernel {

        NoFlushOnError(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                void errorPolicy(Error error, PrintWriter output, PrintWriter errors) {
                    throw error;
                }
            };
        }
    }

    /** Keeps the last writer in a field and flushes it again on the next run. */
    private static final class LastOutputField extends ReferenceKernel {

        private PrintWriter lastOutput;

        LastOutputField(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            PrintWriter previous = lastOutput;
            lastOutput = output;
            if (previous != null && previous != output) {
                previous.flush();
            }
            super.finishRun(output, errors);
        }
    }

    /** Leaves text in the caller's writers unflushed when a run returns. */
    private static final class FlushesBeforeCommand extends ReferenceKernel {

        FlushesBeforeCommand(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishWriter(PrintWriter writer) {
            // The flush that would end the run is left out on purpose.
        }
    }

    /** Clamps a status above 255 to 255 and a negative one to 0 instead of reporting 1. */
    private static final class ClampsTo255 extends ReferenceKernel {

        ClampsTo255(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int reportedStatus(int status) {
            return Math.max(0, Math.min(status, 255));
        }
    }

    /** Keeps only the low 8 bits of a status, so 256 becomes 0. */
    private static final class MasksTo255 extends ReferenceKernel {

        MasksTo255(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int reportedStatus(int status) {
            return status & 0xFF;
        }
    }

    /** Reports the status of the command as it is, whatever its value. */
    private static final class PassesRawStatus extends ReferenceKernel {

        PassesRawStatus(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int reportedStatus(int status) {
            return status;
        }
    }

    /** Hands the end step a status of its own instead of the one terminate received. */
    private static final class EndStepGetsOtherStatus extends ReferenceKernel {

        EndStepGetsOtherStatus(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int endStatus(int status) {
            return 0;
        }
    }

    /** Lets the failure line step throw, so an Exception from a command leaves handle. */
    private static final class ExceptionEscapesHandle extends ReferenceKernel {

        ExceptionEscapesHandle(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                String failureLine(Exception failure) {
                    throw new IllegalStateException("the failure line step failed");
                }
            };
        }
    }

    /** Writes the message of a foreign Exception into the failure line instead of its class. */
    private static final class CopiesForeignMessage extends ReferenceKernel {

        CopiesForeignMessage(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                String foreignMessageInLine(Exception failure) {
                    return String.valueOf(failure.getMessage());
                }
            };
        }
    }

    /** Wraps a DiwanException as UNKNOWN too, so call no longer passes the same object. */
    private static final class RewrapsDiwanException extends ReferenceKernel {

        RewrapsDiwanException(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                DiwanException exceptionPolicy(Exception failure) {
                    return unknownCause(failure);
                }
            };
        }
    }

    /** Wraps a foreign Exception as UNKNOWN without keeping it as the cause. */
    private static final class DropsCause extends ReferenceKernel {

        DropsCause(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                DiwanException unknownCause(Exception cause) {
                    return new CauseFree(cause);
                }
            };
        }
    }

    /** An UNKNOWN exception with the class name as causeType but no cause. */
    private static final class CauseFree extends DiwanException {

        private static final long serialVersionUID = 1L;

        CauseFree(Exception cause) {
            super(
                    DiwanCoreErrorCode.UNKNOWN,
                    "the command failed with an outside error",
                    Collections.<String, Object>singletonMap(
                            "causeType", cause.getClass().getName()));
        }
    }

    /** Throws another Error in place of the one a command threw, so the object is not the same. */
    private static final class ReplacesError extends ReferenceKernel {

        ReplacesError(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                void errorPolicy(Error error, PrintWriter output, PrintWriter errors) {
                    output.flush();
                    errors.flush();
                    throw new Error("replaced");
                }
            };
        }
    }

    /** Never sets the interrupt flag again after an InterruptedException. */
    private static final class ForgetsInterrupt extends ReferenceKernel {

        ForgetsInterrupt(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                void interruptPolicy(Exception failure) {
                    // Intentionally empty: this variant drops the interrupt.
                }
            };
        }
    }

    /** Throws the unknown-command error again with a foreign exception attached as its cause. */
    private static final class UnknownWrapsForeignCause extends ReferenceKernel {

        UnknownWrapsForeignCause(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                DiwanException exceptionPolicy(Exception failure) {
                    if (failure instanceof DiwanException
                            && failure.getCause() == null
                            && ((DiwanException) failure).errorCode().kind()
                                    == ErrorKind.USAGE) {
                        return new ForeignCaused((DiwanException) failure);
                    }
                    return super.exceptionPolicy(failure);
                }
            };
        }
    }

    /** Reports the unknown-command error as an UNKNOWN error, whose kind is not USAGE. */
    private static final class UnknownReportedAsInternal extends ReferenceKernel {

        UnknownReportedAsInternal(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                DiwanException exceptionPolicy(Exception failure) {
                    if (failure instanceof DiwanException
                            && ((DiwanException) failure).errorCode().kind()
                                    == ErrorKind.USAGE) {
                        return new CauseFree(failure);
                    }
                    return super.exceptionPolicy(failure);
                }
            };
        }
    }

    /** A copy of a USAGE error that holds an IllegalStateException as its cause. */
    private static final class ForeignCaused extends DiwanException {

        private static final long serialVersionUID = 1L;

        ForeignCaused(DiwanException original) {
            super(
                    original.errorCode(),
                    "the command is not registered",
                    Collections.<String, Object>emptyMap(),
                    new IllegalStateException("foreign"));
        }
    }

    /** Reports a failure of handle as status 0, the success status. */
    private static final class FailureIsZero extends ReferenceKernel {

        FailureIsZero(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected int failureStatus() {
            return 0;
        }
    }

    /** Wraps a foreign Exception as UNKNOWN with its own message in the wrapper's message. */
    private static final class CopiesMessageIntoWrapper extends ReferenceKernel {

        CopiesMessageIntoWrapper(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                DiwanException unknownCause(Exception cause) {
                    return new MessageCopy(cause);
                }
            };
        }
    }

    /** An UNKNOWN exception that repeats the message of its cause. */
    private static final class MessageCopy extends DiwanException {

        private static final long serialVersionUID = 1L;

        MessageCopy(Exception cause) {
            super(
                    DiwanCoreErrorCode.UNKNOWN,
                    String.valueOf(cause.getMessage()),
                    Collections.<String, Object>singletonMap(
                            "causeType", cause.getClass().getName()),
                    cause);
        }
    }

    /** Writes the tokens of handle into the failure line. */
    private static final class FailureLineHoldsArguments extends ReferenceKernel {

        FailureLineHoldsArguments(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected String failureText(Exception failure, List<String> arguments) {
            return "the command failed with " + arguments;
        }
    }

    /** Puts the tokens after the name into the unknown-command error. */
    private static final class UnknownMessageHoldsArguments extends ReferenceKernel {

        UnknownMessageHoldsArguments(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected String unknownMessage(String name, List<String> rest) {
            return "the command is not registered for " + rest;
        }
    }

    /** Runs the end step on terminate even when no unit ran. */
    private static final class TerminateWithoutUnitRuns extends ReferenceKernel {

        TerminateWithoutUnitRuns(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean terminateNeedsUnit() {
            return false;
        }
    }

    /** Counts a call alone as a unit, so terminate after it runs the end step. */
    private static final class TerminateAfterCallRuns extends ReferenceKernel {

        TerminateAfterCallRuns(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean endsAfterCall() {
            return true;
        }
    }

    /** Runs the end step at the end of a nested handle as well as on terminate. */
    private static final class NestedHandleEnds extends ReferenceKernel {

        NestedHandleEnds(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean terminatesNestedHandle() {
            return true;
        }
    }

    /** Lets an Exception from the end step leave terminate. */
    private static final class EndStepExceptionEscapes extends ReferenceKernel {

        EndStepExceptionEscapes(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void endStepException(Exception failure) {
            throw new IllegalStateException("the end step failed");
        }
    }

    /** Drops an Error from the end step instead of letting it propagate. */
    private static final class EndStepErrorSwallowed extends ReferenceKernel {

        EndStepErrorSwallowed(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void endStepError(Error error) {
            // Intentionally empty: this variant swallows the Error.
        }
    }

    /** Sorts the names with a locale collator, which puts kit.a before Kit.a. */
    private static final class CollatorSort extends ReferenceKernel {

        CollatorSort(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void arrangeNames(List<String> names) {
            Collections.sort(names, Collator.getInstance(Locale.ROOT));
        }
    }

    /** Sorts names that differ only in a trailing number by that number, kit.2 before kit.10. */
    private static final class NumericNameOrder extends ReferenceKernel {

        NumericNameOrder(KernelFixture fixture) {
            super(fixture);
        }

        private static int digitsStart(String name) {
            int start = name.length();
            while (start > 0 && Character.isDigit(name.charAt(start - 1))) {
                start--;
            }
            return start;
        }

        private static int compare(String left, String right) {
            int leftStart = digitsStart(left);
            int rightStart = digitsStart(right);
            boolean numeric = leftStart < left.length() && rightStart < right.length()
                    && left.substring(0, leftStart).equals(right.substring(0, rightStart));
            if (!numeric) {
                return left.compareTo(right);
            }
            return Long.compare(
                    Long.parseLong(left.substring(leftStart)),
                    Long.parseLong(right.substring(rightStart)));
        }

        @Override
        protected void arrangeNames(List<String> names) {
            Collections.sort(names, NumericNameOrder::compare);
        }
    }

    /** Leaves the names in the order they were registered, with no sort. */
    private static final class InsertionOrder extends ReferenceKernel {

        InsertionOrder(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void arrangeNames(List<String> names) {
            // Intentionally empty: this variant keeps the insertion order.
        }
    }

    /** Lists the first name twice, so a name the kernel accepts is not listed once. */
    private static final class RepeatsAName extends ReferenceKernel {

        RepeatsAName(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void arrangeNames(List<String> names) {
            Collections.sort(names);
            names.add(names.get(0));
        }
    }

    /** Hands out a fixed-size list that a caller can still set and sort. */
    private static final class ArraysAsListNames extends ReferenceKernel {

        ArraysAsListNames(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected List<String> snapshot(List<String> arranged) {
            return Arrays.asList(arranged.toArray(new String[0]));
        }
    }

    /** Hands out one read-only list built on the first call, so later calls share it. */
    private static final class CachedNames extends ReferenceKernel {

        private List<String> cached;

        CachedNames(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected List<String> snapshot(List<String> arranged) {
            if (cached == null) {
                cached = Collections.unmodifiableList(arranged);
            }
            return cached;
        }
    }

    /** Hands out one writable list and keeps it, so a change shows in every later call. */
    private static final class SharedWritableNames extends ReferenceKernel {

        private List<String> shared;

        SharedWritableNames(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected List<String> snapshot(List<String> arranged) {
            if (shared == null) {
                shared = arranged;
            }
            return shared;
        }
    }

    /** Writes the failure line of handle to the output writer. */
    private static final class FailureLineToOutput extends ReferenceKernel {

        FailureLineToOutput(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected PrintWriter failureWriter(PrintWriter output, PrintWriter errors) {
            return output;
        }
    }

    /** Flushes only the output writer, on a return and on an Error. */
    private static final class ErrorsNotFlushed extends ReferenceKernel {

        ErrorsNotFlushed(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            finishWriter(output);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                void errorPolicy(Error error, PrintWriter output, PrintWriter errors) {
                    output.flush();
                    throw error;
                }
            };
        }
    }

    /** Closes the error writer at the end of a run. */
    private static final class ErrorsClosed extends ReferenceKernel {

        ErrorsClosed(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishRun(PrintWriter output, PrintWriter errors) {
            super.finishRun(output, errors);
            errors.close();
        }
    }

    /** Skips the flush when a call throws. */
    private static final class FailedCallNotFlushed extends ReferenceKernel {

        FailedCallNotFlushed(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishFailedCall(PrintWriter output, PrintWriter errors) {
            // Intentionally empty: the missing flush is the defect.
        }
    }

    /** Writes a line for a failed call, although the call also throws. */
    private static final class FailedCallWritesLine extends ReferenceKernel {

        FailedCallWritesLine(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void finishFailedCall(PrintWriter output, PrintWriter errors) {
            errors.println("the call failed");
            super.finishFailedCall(output, errors);
        }
    }

    /** Writes a message with its line breaks, so one failure takes several lines. */
    private static final class MessageKeepsLineBreaks extends ReferenceKernel {

        MessageKeepsLineBreaks(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected ReferenceFailures newFailures() {
            return new ReferenceFailures() {
                @Override
                String onOneLine(String message) {
                    return message;
                }
            };
        }
    }

    /** Gives a command the output writer as its error writer too. */
    private static final class CommandGetsOutputTwice extends ReferenceKernel {

        CommandGetsOutputTwice(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected PrintWriter commandErrors(PrintWriter output, PrintWriter errors) {
            return output;
        }
    }

    /** Sends the error text of the one-writer forms to a writer nobody reads. */
    private static final class OneWriterFormDropsErrors extends ReferenceKernel {

        OneWriterFormDropsErrors(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        public int handle(List<String> arguments, PrintWriter output) {
            return handle(arguments, output, unread());
        }

        @Override
        public int call(String command, List<String> arguments, PrintWriter output) {
            return call(command, arguments, output, unread());
        }
    }

    /** Puts a writer of its own in place of a null error writer instead of refusing it. */
    private static final class NullErrorsAccepted extends ReferenceKernel {

        NullErrorsAccepted(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        public int handle(List<String> arguments, PrintWriter output, PrintWriter errors) {
            return super.handle(arguments, output, errors == null ? unread() : errors);
        }

        @Override
        public int call(
                String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
            return super.call(command, arguments, output, errors == null ? unread() : errors);
        }
    }

    /** A writer whose text nobody reads. */
    private static PrintWriter unread() {
        return new PrintWriter(new StringWriter());
    }
}

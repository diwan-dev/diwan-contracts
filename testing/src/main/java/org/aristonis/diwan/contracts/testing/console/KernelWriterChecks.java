// --- about start ---
// desc: The checks of how a console kernel treats the two writers of its caller: output goes only
// to the writers given to that run, each writer is flushed before return on success, on failure
// and when an Error propagates, neither is closed, a writer in error state does not change the
// status, the failure line goes to errors and the one-writer forms keep that text. A small
// recording writer held inside the class counts flush and close calls.
// outline: KernelWriterChecks, of, outputGoesToCallersWriter, flushedBeforeReturn, neverClosed,
// errorStateKeepsStatus, expectStatusWithErrorState, failureLineGoesToErrors,
// expectSilentFailedCall, commandGetsBothWriters, oneWriterFormKeepsErrors, scene, noisyScene,
// writerScene, callOn, handleOn, failedCallOn, errorOn, expectFailureRun, RecordingWriter
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the two writers a caller gives to a console kernel: the kernel writes only to
 * those writers, flushes both before it returns, never closes either and never lets an error state
 * change the status. The command gets both, the failure line goes to errors, and the one-writer
 * forms keep the error text in their one writer.
 *
 * <p>Check names have the shape {@code kernel.writer.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The flush and close calls are seen through a recording writer that only this class
 * holds.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelWriterChecks {

    private static final String SUCCESS_LINE = "the writer success line";
    private static final String OTHER_LINE = "the writer other line";
    private static final String ERROR_LINE = "the writer error line";
    private static final String DIAGNOSTIC_LINE = "the writer diagnostic line";
    private static final String FAULT_TEXT = "the writer rule failure";
    private static final String ERROR_TEXT = "the writer rule error";
    private static final int SUCCESS_STATUS = 3;
    private static final int OTHER_STATUS = 4;
    private static final int SUCCESS_INDEX = 0;
    private static final int OTHER_INDEX = 1;
    private static final int FAILURE_INDEX = 2;
    private static final int ERROR_INDEX = 3;

    private KernelWriterChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.writer.outputGoesToCallersWriter",
                () -> outputGoesToCallersWriter(factory)));
        checks.add(new ContractCheck("kernel.writer.flushedBeforeReturn",
                () -> flushedBeforeReturn(factory)));
        checks.add(new ContractCheck("kernel.writer.neverClosed",
                () -> neverClosed(factory)));
        checks.add(new ContractCheck("kernel.writer.errorStateKeepsStatus",
                () -> errorStateKeepsStatus(factory)));
        checks.add(new ContractCheck("kernel.writer.failureLineGoesToErrors",
                () -> failureLineGoesToErrors(factory)));
        checks.add(new ContractCheck("kernel.writer.commandGetsBothWriters",
                () -> commandGetsBothWriters(factory)));
        checks.add(new ContractCheck("kernel.writer.oneWriterFormKeepsErrors",
                () -> oneWriterFormKeepsErrors(factory)));
        return checks;
    }

    private static void outputGoesToCallersWriter(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter first = new RecordingWriter();
        int firstStatus = callOn(kernel, names.get(SUCCESS_INDEX), first, new RecordingWriter());
        KernelExpect.exactLine(first.text(), SUCCESS_LINE);
        Verify.isTrue(firstStatus == SUCCESS_STATUS,
                "call did not return the status of the command for the first writer");
        int firstFlushes = first.flushes();
        RecordingWriter second = new RecordingWriter();
        int secondStatus = callOn(kernel, names.get(OTHER_INDEX), second, new RecordingWriter());
        KernelExpect.exactLine(second.text(), OTHER_LINE);
        Verify.isTrue(secondStatus == OTHER_STATUS,
                "call did not return the status of the command for the second writer");
        RecordingWriter third = new RecordingWriter();
        handleOn(kernel, names.get(SUCCESS_INDEX), third, new RecordingWriter());
        KernelExpect.exactLine(third.text(), SUCCESS_LINE);
        KernelExpect.exactLine(first.text(), SUCCESS_LINE);
        KernelExpect.exactLine(second.text(), OTHER_LINE);
        Verify.isTrue(first.flushes() == firstFlushes,
                "a later run touched the writer of an earlier run");
    }

    private static void flushedBeforeReturn(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = noisyScene(names).start(factory);
        RecordingWriter success = new RecordingWriter();
        RecordingWriter successErrors = new RecordingWriter();
        int status = callOn(kernel, names.get(SUCCESS_INDEX), success, successErrors);
        Verify.isTrue(success.text().startsWith(SUCCESS_LINE),
                "call did not run the command before the flush was checked");
        Verify.isTrue(status == SUCCESS_STATUS,
                "call did not return the status of the command before the flush was checked");
        Verify.isTrue(!success.isDirty(), "the writer held unflushed text after a success");
        Verify.isTrue(!successErrors.isDirty(),
                "the error writer held unflushed text after a success");
        RecordingWriter failure = new RecordingWriter();
        RecordingWriter failureErrors = new RecordingWriter();
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), failure, failureErrors));
        Verify.isTrue(!failure.isDirty(), "the writer held unflushed text after a failure");
        Verify.isTrue(!failureErrors.isDirty(),
                "the error writer held unflushed text after a failure");
        RecordingWriter failedCall = new RecordingWriter();
        RecordingWriter failedCallErrors = new RecordingWriter();
        failedCallOn(kernel, names.get(FAILURE_INDEX), failedCall, failedCallErrors);
        Verify.isTrue(!failedCall.isDirty() && !failedCallErrors.isDirty(),
                "a writer held unflushed text after a call that threw");
        RecordingWriter error = new RecordingWriter();
        RecordingWriter errorErrors = new RecordingWriter();
        errorOn(kernel, names.get(ERROR_INDEX), error, errorErrors);
        Verify.isTrue(!error.isDirty(),
                "the writer held unflushed text when an Error propagated");
        Verify.isTrue(!errorErrors.isDirty(),
                "the error writer held unflushed text when an Error propagated");
    }

    private static void neverClosed(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter success = new RecordingWriter();
        RecordingWriter successErrors = new RecordingWriter();
        int status = callOn(kernel, names.get(SUCCESS_INDEX), success, successErrors);
        KernelExpect.exactLine(success.text(), SUCCESS_LINE);
        Verify.isTrue(status == SUCCESS_STATUS,
                "call did not return the status of the command before the close was checked");
        RecordingWriter failure = new RecordingWriter();
        RecordingWriter failureErrors = new RecordingWriter();
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), failure, failureErrors));
        RecordingWriter error = new RecordingWriter();
        RecordingWriter errorErrors = new RecordingWriter();
        errorOn(kernel, names.get(ERROR_INDEX), error, errorErrors);
        Verify.isTrue(success.closes() == 0, "the writer was closed after a success");
        Verify.isTrue(successErrors.closes() == 0,
                "the error writer was closed after a success");
        Verify.isTrue(failure.closes() == 0, "the writer was closed after a failure");
        Verify.isTrue(failureErrors.closes() == 0,
                "the error writer was closed after a failure");
        Verify.isTrue(error.closes() == 0, "the writer was closed when an Error propagated");
        Verify.isTrue(errorErrors.closes() == 0,
                "the error writer was closed when an Error propagated");
    }

    private static void errorStateKeepsStatus(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter plain = new RecordingWriter();
        int plainStatus =
                callOn(kernel, names.get(SUCCESS_INDEX), plain, new RecordingWriter());
        KernelExpect.exactLine(plain.text(), SUCCESS_LINE);
        Verify.isTrue(plainStatus == SUCCESS_STATUS,
                "call did not return the status of the command before the error state was set");
        RecordingWriter brokenOutput = new RecordingWriter();
        brokenOutput.enterErrorState();
        expectStatusWithErrorState(
                kernel, names, plainStatus, brokenOutput, new RecordingWriter());
        RecordingWriter brokenErrors = new RecordingWriter();
        brokenErrors.enterErrorState();
        expectStatusWithErrorState(
                kernel, names, plainStatus, new RecordingWriter(), brokenErrors);
    }

    /** Runs call, handle and a failing handle with one writer of the pair in error state. */
    private static void expectStatusWithErrorState(ConsoleKernel kernel, List<String> names,
            int plainStatus, RecordingWriter output, RecordingWriter errors) {
        Verify.isTrue(callOn(kernel, names.get(SUCCESS_INDEX), output, errors) == plainStatus,
                "a writer in error state changed the status of call");
        Verify.isTrue(handleOn(kernel, names.get(SUCCESS_INDEX), output, errors) == plainStatus,
                "a writer in error state changed the status of handle");
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), output, errors));
    }

    private static void failureLineGoesToErrors(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        KernelExpect.expectOneFailureLine(
                KernelExpect.handle(kernel, KernelExpect.tokens(names.get(FAILURE_INDEX))),
                "for a failing command");
        KernelExpect.expectOneFailureLine(
                KernelExpect.handle(kernel, KernelExpect.tokens(KernelNames.missingName())),
                "for an unknown name");
        expectSilentFailedCall(kernel, names.get(FAILURE_INDEX));
        expectSilentFailedCall(kernel, KernelNames.missingName());
    }

    /** A failed call reaches the caller as its exception, so neither writer gets a line. */
    private static void expectSilentFailedCall(ConsoleKernel kernel, String name) {
        RecordingWriter output = new RecordingWriter();
        RecordingWriter errors = new RecordingWriter();
        failedCallOn(kernel, name, output, errors);
        Verify.isTrue(output.text().isEmpty() && errors.text().isEmpty(),
                "the kernel wrote text for a call that threw");
    }

    private static void commandGetsBothWriters(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        ConsoleKernel kernel = new KernelScene()
                .command(name,
                        KernelCommands.writeBoth(SUCCESS_LINE, DIAGNOSTIC_LINE, SUCCESS_STATUS))
                .defaultTo(name)
                .start(factory);
        KernelExpect.Run handled = KernelExpect.handle(kernel, KernelExpect.tokens(name));
        KernelExpect.exactLine(handled.text(), SUCCESS_LINE);
        KernelExpect.exactLine(handled.errorText(), DIAGNOSTIC_LINE);
        KernelExpect.Run called =
                KernelExpect.call(kernel, name, Collections.<String>emptyList());
        KernelExpect.exactLine(called.text(), SUCCESS_LINE);
        KernelExpect.exactLine(called.errorText(), DIAGNOSTIC_LINE);
    }

    private static void oneWriterFormKeepsErrors(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String failing = KernelNames.exactName();
        String noisy = KernelNames.aliasName();
        ConsoleKernel kernel = new KernelScene()
                .command(failing,
                        KernelCommands.throwing(new KernelFaults.PlainFault(FAULT_TEXT)))
                .command(noisy, (arguments, output, errors) -> {
                    errors.println(DIAGNOSTIC_LINE);
                    output.println(SUCCESS_LINE);
                    errors.println(DIAGNOSTIC_LINE);
                    return SUCCESS_STATUS;
                })
                .defaultTo(noisy)
                .start(factory);
        RecordingWriter handled = new RecordingWriter();
        kernel.handle(KernelExpect.tokens(failing), handled);
        Verify.isTrue(KernelExpect.isOneLine(handled.text()),
                "the one-writer handle did not write the failure line to its writer");
        String separator = System.lineSeparator();
        String inOrder = DIAGNOSTIC_LINE + separator + SUCCESS_LINE + separator
                + DIAGNOSTIC_LINE + separator;
        RecordingWriter noisyHandled = new RecordingWriter();
        kernel.handle(KernelExpect.tokens(noisy), noisyHandled);
        Verify.isTrue(noisyHandled.text().equals(inOrder),
                "the one-writer handle did not keep the output and error lines in order");
        RecordingWriter called = new RecordingWriter();
        kernel.call(noisy, Collections.<String>emptyList(), called);
        Verify.isTrue(called.text().equals(inOrder),
                "the one-writer call did not keep the output and error lines in order");
    }

    /** Builds a scene whose four names run a success, another success, a failure and an Error. */
    private static KernelScene scene(List<String> names) {
        return writerScene(names,
                KernelCommands.writeLine(SUCCESS_LINE, SUCCESS_STATUS),
                KernelCommands.throwing(new KernelFaults.PlainFault(FAULT_TEXT)));
    }

    /** Like {@link #scene}, but the success and the failure write before they end. */
    private static KernelScene noisyScene(List<String> names) {
        return writerScene(names,
                KernelCommands.writeBoth(SUCCESS_LINE, DIAGNOSTIC_LINE, SUCCESS_STATUS),
                KernelCommands.writeThenThrow(
                        SUCCESS_LINE, new KernelFaults.PlainFault(FAULT_TEXT)));
    }

    private static KernelScene writerScene(
            List<String> names, KitCommand success, KitCommand failure) {
        return new KernelScene()
                .command(names.get(SUCCESS_INDEX), success)
                .command(names.get(OTHER_INDEX),
                        KernelCommands.writeLine(OTHER_LINE, OTHER_STATUS))
                .command(names.get(FAILURE_INDEX), failure)
                .command(names.get(ERROR_INDEX), KernelCommands.writeThenThrowError(
                        ERROR_LINE, new KernelFaults.KitError(ERROR_TEXT)))
                .defaultTo(names.get(SUCCESS_INDEX));
    }

    private static int callOn(ConsoleKernel kernel, String name, RecordingWriter output,
            RecordingWriter errors) {
        return kernel.call(name, Collections.<String>emptyList(), output, errors);
    }

    private static int handleOn(ConsoleKernel kernel, String name, RecordingWriter output,
            RecordingWriter errors) {
        List<String> tokens = new ArrayList<>();
        tokens.add(name);
        return kernel.handle(tokens, output, errors);
    }

    /** Runs a call that must fail with the exception the contract gives for it. */
    private static void failedCallOn(ConsoleKernel kernel, String name, RecordingWriter output,
            RecordingWriter errors) {
        try {
            callOn(kernel, name, output, errors);
        } catch (DiwanException expected) {
            return;
        }
        Verify.fail("call did not throw for a command that failed");
    }

    /** Runs a command that throws an Error and checks that the Error reached the caller. */
    private static void errorOn(ConsoleKernel kernel, String name, RecordingWriter output,
            RecordingWriter errors) {
        try {
            callOn(kernel, name, output, errors);
        } catch (KernelFaults.KitError expected) {
            return;
        } catch (Error other) {
            Verify.fail(
                    "call replaced the Error of the command with " + other.getClass().getName());
        }
        Verify.fail("call did not let an Error from the command reach the caller");
    }

    private static void expectFailureRun(int status) {
        Verify.isTrue(status == KernelExpect.FAILURE_STATUS,
                "handle did not return status 1 for a command that failed");
    }

    /** A writer that counts its flush and close calls and can report an error state. */
    private static final class RecordingWriter extends PrintWriter {

        private final StringWriter sink;
        private int flushCount;
        private int closeCount;
        private boolean isErrorState;
        private boolean isDirty;

        RecordingWriter() {
            this(new StringWriter());
        }

        private RecordingWriter(StringWriter sink) {
            super(sink);
            this.sink = sink;
        }

        String text() {
            return sink.toString();
        }

        int flushes() {
            return flushCount;
        }

        int closes() {
            return closeCount;
        }

        void enterErrorState() {
            isErrorState = true;
        }

        boolean isDirty() {
            return isDirty;
        }

        @Override
        public void write(int c) {
            isDirty = true;
            super.write(c);
        }

        @Override
        public void write(char[] buf, int off, int len) {
            isDirty = true;
            super.write(buf, off, len);
        }

        @Override
        public void write(String s, int off, int len) {
            isDirty = true;
            super.write(s, off, len);
        }

        @Override
        public void println() {
            isDirty = true;
            super.println();
        }

        @Override
        public void flush() {
            flushCount++;
            isDirty = false;
            super.flush();
        }

        @Override
        public void close() {
            closeCount++;
            super.close();
        }

        @Override
        public boolean checkError() {
            return isErrorState;
        }
    }
}

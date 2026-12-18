// --- about start ---
// desc: The checks of how a console kernel treats the writer of its caller: output goes only to
// the writer given to that run, the writer is flushed before return on success, on failure and
// when an Error propagates, it is never closed, and a writer in error state does not change the
// status. A small recording writer held inside the class counts flush and close calls.
// outline: KernelWriterChecks, of, outputGoesToCallersWriter, flushedBeforeReturn, neverClosed,
// errorStateKeepsStatus, RecordingWriter, callOn, handleOn, errorOn, expectFailureRun
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the writer a caller gives to a console kernel: the kernel writes only to that
 * writer, flushes it before it returns, never closes it and never lets its error state change
 * the status.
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
        return checks;
    }

    private static void outputGoesToCallersWriter(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter first = new RecordingWriter();
        int firstStatus = callOn(kernel, names.get(SUCCESS_INDEX), first);
        KernelExpect.exactLine(first.text(), SUCCESS_LINE);
        Verify.isTrue(firstStatus == SUCCESS_STATUS,
                "call did not return the status of the command for the first writer");
        int firstFlushes = first.flushes();
        RecordingWriter second = new RecordingWriter();
        int secondStatus = callOn(kernel, names.get(OTHER_INDEX), second);
        KernelExpect.exactLine(second.text(), OTHER_LINE);
        Verify.isTrue(secondStatus == OTHER_STATUS,
                "call did not return the status of the command for the second writer");
        RecordingWriter third = new RecordingWriter();
        handleOn(kernel, names.get(SUCCESS_INDEX), third);
        KernelExpect.exactLine(third.text(), SUCCESS_LINE);
        KernelExpect.exactLine(first.text(), SUCCESS_LINE);
        KernelExpect.exactLine(second.text(), OTHER_LINE);
        Verify.isTrue(first.flushes() == firstFlushes,
                "a later run touched the writer of an earlier run");
    }

    private static void flushedBeforeReturn(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter success = new RecordingWriter();
        int status = callOn(kernel, names.get(SUCCESS_INDEX), success);
        KernelExpect.exactLine(success.text(), SUCCESS_LINE);
        Verify.isTrue(status == SUCCESS_STATUS,
                "call did not return the status of the command before the flush was checked");
        Verify.isTrue(!success.isDirty(), "the writer held unflushed text after a success");
        RecordingWriter failure = new RecordingWriter();
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), failure));
        Verify.isTrue(!failure.isDirty(), "the writer held unflushed text after a failure");
        RecordingWriter error = new RecordingWriter();
        errorOn(kernel, names.get(ERROR_INDEX), error);
        Verify.isTrue(!error.isDirty(),
                "the writer held unflushed text when an Error propagated");
    }

    private static void neverClosed(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter success = new RecordingWriter();
        int status = callOn(kernel, names.get(SUCCESS_INDEX), success);
        KernelExpect.exactLine(success.text(), SUCCESS_LINE);
        Verify.isTrue(status == SUCCESS_STATUS,
                "call did not return the status of the command before the close was checked");
        RecordingWriter failure = new RecordingWriter();
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), failure));
        RecordingWriter error = new RecordingWriter();
        errorOn(kernel, names.get(ERROR_INDEX), error);
        Verify.isTrue(success.closes() == 0, "the writer was closed after a success");
        Verify.isTrue(failure.closes() == 0, "the writer was closed after a failure");
        Verify.isTrue(error.closes() == 0, "the writer was closed when an Error propagated");
    }

    private static void errorStateKeepsStatus(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<String> names = KernelNames.namesGroup();
        ConsoleKernel kernel = scene(names).start(factory);
        RecordingWriter plain = new RecordingWriter();
        int plainStatus = callOn(kernel, names.get(SUCCESS_INDEX), plain);
        KernelExpect.exactLine(plain.text(), SUCCESS_LINE);
        Verify.isTrue(plainStatus == SUCCESS_STATUS,
                "call did not return the status of the command before the error state was set");
        RecordingWriter broken = new RecordingWriter();
        broken.enterErrorState();
        Verify.isTrue(callOn(kernel, names.get(SUCCESS_INDEX), broken) == plainStatus,
                "a writer in error state changed the status of call");
        RecordingWriter brokenHandle = new RecordingWriter();
        brokenHandle.enterErrorState();
        Verify.isTrue(handleOn(kernel, names.get(SUCCESS_INDEX), brokenHandle) == plainStatus,
                "a writer in error state changed the status of handle");
        RecordingWriter brokenFailure = new RecordingWriter();
        brokenFailure.enterErrorState();
        expectFailureRun(handleOn(kernel, names.get(FAILURE_INDEX), brokenFailure));
    }

    /** Builds a scene whose four names run a success, another success, a failure and an Error. */
    private static KernelScene scene(List<String> names) {
        return new KernelScene()
                .command(names.get(SUCCESS_INDEX),
                        KernelCommands.writeLine(SUCCESS_LINE, SUCCESS_STATUS))
                .command(names.get(OTHER_INDEX),
                        KernelCommands.writeLine(OTHER_LINE, OTHER_STATUS))
                .command(names.get(FAILURE_INDEX), KernelCommands.throwing(
                        new KernelFaults.PlainFault("the writer rule failure")))
                .command(names.get(ERROR_INDEX), KernelCommands.writeThenThrowError(
                        ERROR_LINE, new KernelFaults.KitError("the writer rule error")))
                .defaultTo(names.get(SUCCESS_INDEX));
    }

    private static int callOn(ConsoleKernel kernel, String name, RecordingWriter output) {
        return kernel.call(name, Collections.<String>emptyList(), output);
    }

    private static int handleOn(ConsoleKernel kernel, String name, RecordingWriter output) {
        List<String> tokens = new ArrayList<>();
        tokens.add(name);
        return kernel.handle(tokens, output);
    }

    /** Runs a command that throws an Error and checks that the Error reached the caller. */
    private static void errorOn(ConsoleKernel kernel, String name, RecordingWriter output) {
        try {
            callOn(kernel, name, output);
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

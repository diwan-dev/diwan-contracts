// --- about start ---
// desc: Kernel-level assertions for the console kernel checks: an exact output line, a usage
// failure with no foreign cause, a refused null that runs nothing, the command names read from
// the kernel, and a marker scan that also reads the context values of a DiwanException.
// outline: KernelExpect, Run, call, handle, tokens, freshTokens, withName, commandName,
// expectOneFailureLine, isOneLine, exactLine, expectUsage, expectNpe, commandNames,
// markerFree
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.testing.internal.KitTrace;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The assertions of the console kernel checks that go beyond the generic helpers of
 * {@link Verify}: they know the kernel's output rules, its usage errors, its refused nulls and
 * its command names.
 *
 * <p>Every failure message names the rule checked and never carries a value, an argument, an
 * exception message or command output.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class KernelExpect {

    /** The status a kernel returns for a failure it reported as one line. */
    static final int FAILURE_STATUS = 1;

    private KernelExpect() {}

    /** What one run left behind: the text written to each writer and the status returned. */
    static final class Run {

        private final String text;
        private final String errorText;
        private final int status;

        Run(String text, String errorText, int status) {
            this.text = text;
            this.errorText = errorText;
            this.status = status;
        }

        /**
         * Returns the text the run wrote to its output writer, flushed.
         *
         * @return the written text; never null
         */
        String text() {
            return text;
        }

        /**
         * Returns the text the run wrote to its error writer, flushed.
         *
         * @return the written text; never null
         */
        String errorText() {
            return errorText;
        }

        /**
         * Returns the status the run returned.
         *
         * @return the returned status
         */
        int status() {
            return status;
        }
    }

    /**
     * Runs a command through {@code call} with two fresh writers and keeps what it left behind.
     *
     * @param kernel the kernel under test; not null
     * @param name the command name to ask for; not null
     * @param arguments the tokens after the name; not null
     * @return the written text and the status; never null
     */
    static Run call(ConsoleKernel kernel, String name, List<String> arguments) {
        StringWriter sink = new StringWriter();
        PrintWriter output = new PrintWriter(sink);
        StringWriter errorSink = new StringWriter();
        PrintWriter errors = new PrintWriter(errorSink);
        int status = kernel.call(name, arguments, output, errors);
        output.flush();
        errors.flush();
        return new Run(sink.toString(), errorSink.toString(), status);
    }

    /**
     * Runs the tokens through {@code handle} with two fresh writers and keeps what it left
     * behind.
     *
     * @param kernel the kernel under test; not null
     * @param tokens the command-line tokens, command name first; not null
     * @return the written text and the status; never null
     */
    static Run handle(ConsoleKernel kernel, List<String> tokens) {
        StringWriter sink = new StringWriter();
        PrintWriter output = new PrintWriter(sink);
        StringWriter errorSink = new StringWriter();
        PrintWriter errors = new PrintWriter(errorSink);
        int status = kernel.handle(tokens, output, errors);
        output.flush();
        errors.flush();
        return new Run(sink.toString(), errorSink.toString(), status);
    }

    /**
     * Returns the tokens as a new mutable list, in the order given.
     *
     * @param values the tokens to list; not null
     * @return a new list holding the tokens in order; never null
     */
    static List<String> tokens(String... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    /**
     * Returns the tokens, each made unique by {@link KernelNames#fresh}, as a new mutable list.
     *
     * @param values the tokens to make unique; not null
     * @return a new list of the unique tokens in order; never null
     */
    static List<String> freshTokens(String... values) {
        List<String> tokens = new ArrayList<>();
        for (String value : values) {
            tokens.add(KernelNames.fresh(value));
        }
        return tokens;
    }

    /**
     * Returns a new list holding the command name followed by the rest of the tokens.
     *
     * @param name the command name that goes first
     * @param rest the tokens after the name; not null
     * @return a new list, the name first; never null
     */
    static List<String> withName(String name, List<String> rest) {
        List<String> all = new ArrayList<>();
        all.add(name);
        all.addAll(rest);
        return all;
    }

    /**
     * Returns the name the scenes give to the command at an index.
     *
     * @param index the command index
     * @return the name of the command at the index; never null
     */
    static String commandName(int index) {
        return KernelNames.exactName() + "." + index;
    }

    /**
     * Fails the current check unless the run returned the failure status, wrote exactly one line
     * to its error writer and nothing to its output writer.
     *
     * @param run the run of {@code handle} to check; not null
     * @param when where the failure was provoked, for the message; not null
     */
    static void expectOneFailureLine(Run run, String when) {
        Verify.isTrue(run.status() == FAILURE_STATUS,
                "handle did not return status 1 " + when);
        Verify.isTrue(isOneLine(run.errorText()),
                "handle did not write exactly one failure line to the error writer " + when);
        Verify.isTrue(run.text().isEmpty(), "handle wrote to the output writer " + when);
    }

    /**
     * Tells whether the text is exactly one line that ends with {@link System#lineSeparator()}.
     *
     * @param writerText the text a writer holds; not null
     * @return {@code true} for one terminated line
     */
    static boolean isOneLine(String writerText) {
        String separator = System.lineSeparator();
        return writerText.endsWith(separator)
                && writerText.indexOf(separator) == writerText.length() - separator.length();
    }

    /**
     * Fails the current check unless the writer text is exactly one line of the expected text.
     *
     * <p>The line must end with {@link System#lineSeparator()}, the separator a {@code println}
     * of the kernel writes, so the check holds on every platform.
     *
     * @param writerText the text the kernel wrote to one of its writers; not null
     * @param expected the exact line expected, without a line ending; not null
     * @throws NullPointerException if an argument is {@code null}
     * @throws AssertionError if the text is not the expected line followed by one line separator
     */
    static void exactLine(String writerText, String expected) {
        Objects.requireNonNull(writerText, "writerText");
        Objects.requireNonNull(expected, "expected");
        Verify.isTrue(writerText.equals(expected + System.lineSeparator()),
                "the output is not the expected line");
    }

    /**
     * Runs an action that must throw a usage error with no foreign cause.
     *
     * <p>Only the kind is checked, never a code, because the package that owns the code names it.
     * Every throwable in the cause chain must be a {@link DiwanException}.
     *
     * @param action the action expected to throw; not null
     * @return the exception thrown, so the caller can check it further; never null
     * @throws NullPointerException if {@code action} is {@code null}
     * @throws AssertionError if the action does not throw, throws another exception, throws one
     *     that is not of kind {@link ErrorKind#USAGE}, or holds a foreign cause
     */
    static DiwanException expectUsage(Runnable action) {
        Objects.requireNonNull(action, "action");
        try {
            action.run();
        } catch (DiwanException error) {
            return checkUsage(error);
        } catch (RuntimeException error) {
            throw new AssertionError(
                    "expected a DiwanException of kind USAGE but got "
                            + error.getClass().getName(),
                    Verify.valueFree(error));
        }
        throw Verify.failure("expected a DiwanException of kind USAGE but nothing was thrown");
    }

    /**
     * Runs an action that must be refused as a null before any work starts.
     *
     * <p>The action must throw a {@link NullPointerException}. Afterwards the bootstrap step must
     * not have run, the end step must not have been called and neither writer may hold text. The
     * writers are flushed first, so output still held in a buffer is seen.
     *
     * @param scene the scene whose probes are read; not null
     * @param output the output writer the action gives the kernel; not null
     * @param sink the string writer {@code output} writes into; not null
     * @param errors the error writer the action gives the kernel; not null
     * @param errorSink the string writer {@code errors} writes into; not null
     * @param action the action expected to throw; not null
     * @throws NullPointerException if an argument is {@code null}
     * @throws AssertionError if the action does not throw a NullPointerException, or any probe
     *     shows work started
     */
    static void expectNpe(
            KernelScene scene, PrintWriter output, StringWriter sink, PrintWriter errors,
            StringWriter errorSink, Runnable action) {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(sink, "sink");
        Objects.requireNonNull(errors, "errors");
        Objects.requireNonNull(errorSink, "errorSink");
        Objects.requireNonNull(action, "action");
        Verify.expectNpe(action);
        output.flush();
        errors.flush();
        Verify.isTrue(scene.bootstrapRuns() == 0,
                "the bootstrap step ran before the null was refused");
        Verify.isTrue(scene.endCalls().isEmpty(),
                "the end step ran before the null was refused");
        Verify.isTrue(sink.getBuffer().length() == 0,
                "the writer got text before the null was refused");
        Verify.isTrue(errorSink.getBuffer().length() == 0,
                "the error writer got text before the null was refused");
    }

    /**
     * Reads the command names of a kernel and checks that the kernel returned a list.
     *
     * @param kernel the kernel under test; not null
     * @return the list the kernel returned, as it is, so a caller can probe it; never null
     * @throws NullPointerException if {@code kernel} is {@code null}
     * @throws AssertionError if the kernel returns {@code null}
     */
    static List<String> commandNames(ConsoleKernel kernel) {
        Objects.requireNonNull(kernel, "kernel");
        List<String> names = kernel.commandNames();
        Verify.isTrue(names != null, "commandNames returned null instead of a list");
        return names;
    }

    /**
     * Fails the current check when the marker text appears in a failure, its causes, its
     * suppressed exceptions or the context values of any {@link DiwanException} among them.
     *
     * <p>The printed trace is checked first by {@link KitTrace#markerFree}; this method adds only
     * the scan of context values, which a printed trace does not show.
     *
     * @param what the thing searched, named in the failure message; not null
     * @param failure the failure to search; not null
     * @param marker the text that must not appear; not null
     * @throws NullPointerException if an argument is {@code null}
     * @throws AssertionError if the marker appears in the trace or in a context value
     */
    static void markerFree(String what, Throwable failure, String marker) {
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(failure, "failure");
        Objects.requireNonNull(marker, "marker");
        KitTrace.markerFree(what, failure, marker);
        for (Throwable thrown : reachable(failure)) {
            if (thrown instanceof DiwanException
                    && holdsMarker(((DiwanException) thrown).context(), marker)) {
                Verify.fail(what + ": a context value carries a value it must not");
            }
        }
    }

    private static DiwanException checkUsage(DiwanException error) {
        Verify.isTrue(error.errorCode().kind() == ErrorKind.USAGE,
                "expected kind USAGE but was " + error.errorCode().kind());
        Verify.isTrue(holdsOnlyDiwanCauses(error), "the USAGE exception holds a foreign cause");
        return error;
    }

    private static boolean holdsOnlyDiwanCauses(Throwable thrown) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(thrown);
        Throwable current = thrown.getCause();
        while (current != null && seen.add(current)) {
            if (!(current instanceof DiwanException)) {
                return false;
            }
            current = current.getCause();
        }
        return true;
    }

    private static boolean holdsMarker(Map<String, Object> context, String marker) {
        for (Object value : context.values()) {
            if (Objects.toString(value, "").contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private static List<Throwable> reachable(Throwable root) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Throwable> pending = new ArrayList<>();
        List<Throwable> found = new ArrayList<>();
        pending.add(root);
        while (!pending.isEmpty()) {
            Throwable current = pending.remove(pending.size() - 1);
            if (seen.add(current)) {
                found.add(current);
                addIfPresent(pending, current.getCause());
                pending.addAll(Arrays.asList(current.getSuppressed()));
            }
        }
        return found;
    }

    private static void addIfPresent(List<Throwable> pending, Throwable next) {
        if (next != null) {
            pending.add(next);
        }
    }
}

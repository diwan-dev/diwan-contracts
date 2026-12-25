// --- about start ---
// desc: Test-only reference ConsoleKernel that keeps every rule of the contract, with one
// protected seam per defect a broken variant needs.
// outline: ReferenceKernel, bootstrap, handle, call, commandNames, terminate, maxCallDepth,
// onUnitStart, lastEndFailure, KernelCode, KernelError
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;

/**
 * A reference {@link ConsoleKernel} built from a kit fixture, correct under every rule of the
 * contract; it lives only in the tests of the kit and is never shipped.
 *
 * <p>Every defect a broken variant needs is one protected method with the correct behaviour as
 * its default, so a test subclass overrides exactly one. The lookup steps go through
 * {@link #nameMatches}, {@link #arrangeNames} and {@link #snapshot}; the failure steps through
 * {@link #newFailures()}; the bootstrap guard through {@link #newBootstrap(Runnable)}.
 *
 * <p>Thread safety: the only unit state is in thread-locals, never in a field per call.
 */
class ReferenceKernel implements ConsoleKernel {

    private static final String NO_COMMAND = "";
    private static final int MAX_STATUS = 255;
    private static final int FAILURE_STATUS = 1;

    private final KernelFixture fixture;
    private final int depthLimit;
    private final ReferenceRegistry plainRegistry;
    private final ReferenceRegistry registry;
    private final ReferenceFailures failures;
    private final ReferenceBootstrap guard;
    private final ThreadLocal<Frame> frames = ThreadLocal.withInitial(Frame::new);

    /**
     * Creates the reference kernel with a nested-call limit.
     *
     * @param fixture the kit fixture to register; never null
     * @param depthLimit the nested-call limit in levels, at least 1
     * @throws NullPointerException if {@code fixture} is null
     * @throws IllegalArgumentException if {@code depthLimit} is below 1
     */
    public ReferenceKernel(KernelFixture fixture, int depthLimit) {
        this.fixture = Objects.requireNonNull(fixture, "fixture");
        if (depthLimit < 1) {
            throw new IllegalArgumentException("depthLimit");
        }
        this.depthLimit = depthLimit;
        this.plainRegistry = new ReferenceRegistry(fixture);
        this.registry = new SeamRegistry(fixture);
        // newFailures and newBootstrap are overridable: a row must not use its own fields in them.
        this.failures = newFailures();
        this.guard = newBootstrap(fixture::bootstrapStep);
    }

    /**
     * Creates the reference kernel with the default nested-call limit, for subclass rows.
     *
     * @param fixture the kit fixture to register; never null
     * @throws NullPointerException if {@code fixture} is null
     */
    protected ReferenceKernel(KernelFixture fixture) {
        this(fixture, DEFAULT_MAX_CALL_DEPTH);
    }

    @Override
    public void bootstrap() {
        guard.bootstrap();
    }

    @Override
    public int handle(List<String> arguments, PrintWriter output, PrintWriter errors) {
        admit(NO_COMMAND, arguments, output, errors);
        List<String> copy = copyArguments(arguments);
        int before = currentDepth();
        boolean top = before == 0;
        int status;
        try {
            enter(before, true);
            if (top) {
                frames.get().unit = true;
                onUnitStart();
            }
            checkDepth(currentDepth());
            guard.bootstrap();
            status = reportedStatus(runHandled(copy, output, errors));
            if (!top && terminatesNestedHandle()) {
                fixture.endStep(copy, status);
            }
        } catch (Exception failure) {
            status = report(failure, copy, failureWriter(output, errors));
        } catch (Error error) {
            failures.errorPolicy(error, output, errors);
            throw error;
        } finally {
            restoreDepth(before);
        }
        finishRun(output, errors);
        return status;
    }

    @Override
    public int call(
            String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
        admit(command, arguments, output, errors);
        List<String> copy = copyArguments(arguments);
        int before = currentDepth();
        int status;
        try {
            enter(before, false);
            if (before == 0) {
                frames.get().unit = endsAfterCall();
                onUnitStart();
            }
            checkDepth(currentDepth());
            guard.bootstrap();
            status = reportedStatus(run(command, copy, output, errors));
        } catch (Exception failure) {
            failures.interruptPolicy(failure);
            finishFailedCall(output, errors);
            throw failures.exceptionPolicy(failure);
        } catch (Error error) {
            failures.errorPolicy(error, output, errors);
            throw error;
        } finally {
            restoreDepth(before);
        }
        finishRun(output, errors);
        return status;
    }

    @Override
    public List<String> commandNames() {
        guard.bootstrap();
        return registry.commandNames();
    }

    @Override
    public void terminate(List<String> arguments, int status) {
        Frame frame = frames.get();
        if (terminateNeedsUnit() && !frame.unit) {
            return;
        }
        frame.unit = false;
        List<String> copy = arguments == null
                ? new ArrayList<String>() : new ArrayList<String>(arguments);
        try {
            fixture.endStep(copy, endStatus(status));
        } catch (Exception failure) {
            endStepException(failure);
        } catch (Error error) {
            endStepError(error);
        }
    }

    @Override
    public int maxCallDepth() {
        return depthLimit;
    }

    /**
     * Returns the end-step failure that the current thread's last terminate kept.
     *
     * @return the kept Exception, or null when none was kept
     */
    Exception lastEndFailure() {
        return frames.get().endFailure;
    }

    /** Runs once at the start of every top-level unit, inside it; the reference does nothing. */
    protected void onUnitStart() {
        // Intentionally empty: a test overrides it to change global state inside a unit.
    }

    /**
     * Builds the failure policy; a row returns a subclass that breaks one step.
     *
     * @return the failure policy; never null
     */
    protected ReferenceFailures newFailures() {
        return new ReferenceFailures();
    }

    /**
     * Builds the bootstrap guard; a row returns a subclass that breaks one rule.
     *
     * @param step the fixture's bootstrap step; never null
     * @return the guard around the step; never null
     */
    protected ReferenceBootstrap newBootstrap(Runnable step) {
        return new ReferenceBootstrap(step);
    }

    /**
     * Tells whether a registered text is the asked one.
     *
     * @param registered the registered name or alias; never null
     * @param asked the text the caller typed; may be null
     * @return true only for an exact match
     */
    protected boolean nameMatches(String registered, String asked) {
        return plainRegistry.nameMatches(registered, asked);
    }

    /**
     * Sorts the listed names in place.
     *
     * @param names the names to sort; never null
     */
    protected void arrangeNames(List<String> names) {
        plainRegistry.arrangeNames(names);
    }

    /**
     * Returns the list that {@link #commandNames()} hands out.
     *
     * @param arranged the sorted names; never null
     * @return an unmodifiable list; never null
     */
    protected List<String> snapshot(List<String> arranged) {
        return plainRegistry.snapshot(arranged);
    }

    /**
     * Words the one line handle writes for a failure it reports.
     *
     * @param failure the failure handle turned into a status
     * @param arguments the tokens handle got; the reference never writes them
     * @return the failure line of the failure policy
     */
    protected String failureText(Exception failure, List<String> arguments) {
        return failures.failureLine(failure);
    }

    /**
     * Words the error for a command name that is not registered.
     *
     * @param name the asked name; the reference never writes it
     * @param rest the tokens after the name; the reference never writes them
     * @return a fixed message with no value in it
     */
    protected String unknownMessage(String name, List<String> rest) {
        return "the command is not registered";
    }

    /**
     * Returns the status handle gives for a failure it reports.
     *
     * @return {@code 1}; a row may return another status
     */
    protected int failureStatus() {
        return FAILURE_STATUS;
    }

    /**
     * Chooses the status that terminate hands to the end step.
     *
     * @param status the status terminate received
     * @return the received status itself; a row may hand on another one
     */
    protected int endStatus(int status) {
        return status;
    }

    /**
     * Maps a command status to the status the kernel reports.
     *
     * @param status the status the command returned
     * @return the status itself from 0 to 255, else 1
     */
    protected int reportedStatus(int status) {
        return status >= 0 && status <= MAX_STATUS ? status : FAILURE_STATUS;
    }

    /**
     * Ends one run on every return path except an Error. It is called once per run, not once per
     * writer, so a row that counts units overrides this and not {@link #finishWriter}.
     *
     * @param output the caller's output writer; never null
     * @param errors the caller's error writer; never null, may be {@code output}
     */
    protected void finishRun(PrintWriter output, PrintWriter errors) {
        finishWriter(output);
        finishWriter(errors);
    }

    /**
     * Ends a call that is about to throw. The reference writes no line, because the exception
     * tells the caller.
     *
     * @param output the caller's output writer; never null
     * @param errors the caller's error writer; never null, may be {@code output}
     */
    protected void finishFailedCall(PrintWriter output, PrintWriter errors) {
        finishRun(output, errors);
    }

    /**
     * Ends the use of one of the caller's writers.
     *
     * @param writer one writer of the run; never null
     */
    protected void finishWriter(PrintWriter writer) {
        writer.flush();
    }

    /**
     * Chooses the writer that takes the failure line of handle.
     *
     * @param output the caller's output writer
     * @param errors the caller's error writer
     * @return {@code errors} here
     */
    protected PrintWriter failureWriter(PrintWriter output, PrintWriter errors) {
        return errors;
    }

    /**
     * Chooses the writer a command gets as its error writer.
     *
     * @param output the caller's output writer
     * @param errors the caller's error writer
     * @return {@code errors} here
     */
    protected PrintWriter commandErrors(PrintWriter output, PrintWriter errors) {
        return errors;
    }

    /**
     * Copies the caller's list once on entry.
     *
     * @param arguments the caller's list; never null
     * @return a private copy; never null
     */
    protected List<String> copyArguments(List<String> arguments) {
        return new ArrayList<String>(arguments);
    }

    /**
     * Tells whether the null checks run before bootstrap.
     *
     * @return true here; a row returns false to bootstrap first
     */
    protected boolean nullChecksFirst() {
        return true;
    }

    /**
     * Tells whether terminate does nothing when no handle unit ran.
     *
     * @return true here
     */
    protected boolean terminateNeedsUnit() {
        return true;
    }

    /**
     * Tells whether a top-level call opens a unit that terminate then ends.
     *
     * @return false here
     */
    protected boolean endsAfterCall() {
        return false;
    }

    /**
     * Tells whether a nested handle runs the end step itself.
     *
     * @return false here
     */
    protected boolean terminatesNestedHandle() {
        return false;
    }

    /**
     * Handles an Exception of the end step.
     *
     * @param failure the Exception; never null
     */
    protected void endStepException(Exception failure) {
        frames.get().endFailure = failure;
    }

    /**
     * Handles an Error of the end step.
     *
     * @param error the Error; never null
     * @throws Error always, the same {@code error}
     */
    protected void endStepError(Error error) {
        throw error;
    }

    /**
     * Returns the depth of the current thread.
     *
     * @return the levels running now, 0 outside any call
     */
    protected int currentDepth() {
        return frames.get().depth;
    }

    /**
     * Stores the depth of the current thread.
     *
     * @param depth the levels running now
     */
    protected void storeDepth(int depth) {
        frames.get().depth = depth;
    }

    /**
     * Returns the level a new call takes.
     *
     * @param before the depth before the call
     * @param handle true for a handle, false for a call
     * @return {@code before + 1}; a row may leave a nested handle at {@code before}
     */
    protected int levelFor(int before, boolean handle) {
        return before + 1;
    }

    /**
     * Puts the depth back after a call, even a failed one.
     *
     * @param before the depth before the call
     */
    protected void restoreDepth(int before) {
        storeDepth(before);
    }

    /**
     * Words the error for a call past the limit.
     *
     * @param limit the effective limit
     * @return a message that names the limit and no argument
     */
    protected String tooDeepMessage(int limit) {
        return "nested calls are limited to " + limit + " levels";
    }

    private void enter(int before, boolean handle) {
        storeDepth(levelFor(before, handle));
    }

    private void checkDepth(int level) {
        int limit = maxCallDepth();
        if (level > limit) {
            throw new KernelError(KernelCode.TOO_DEEP, tooDeepMessage(limit));
        }
    }

    private void admit(
            String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
        if (nullChecksFirst()) {
            checkInput(command, arguments, output, errors);
            return;
        }
        guard.bootstrap();
        checkInput(command, arguments, output, errors);
    }

    private static void checkInput(
            String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(arguments, "arguments");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(errors, "errors");
        for (String token : arguments) {
            Objects.requireNonNull(token, "argument");
        }
    }

    private int runHandled(List<String> copy, PrintWriter output, PrintWriter errors)
            throws Exception {
        if (copy.isEmpty()) {
            return run(fixture.defaultCommand(), copy, output, errors);
        }
        List<String> rest = new ArrayList<String>(copy.subList(1, copy.size()));
        return run(copy.get(0), rest, output, errors);
    }

    private int run(String name, List<String> rest, PrintWriter output, PrintWriter errors)
            throws Exception {
        KitCommand command = registry.commandFor(name);
        if (command == null) {
            throw new KernelError(KernelCode.UNKNOWN_COMMAND, unknownMessage(name, rest));
        }
        return command.run(rest, output, commandErrors(output, errors));
    }

    private int report(Exception failure, List<String> arguments, PrintWriter writer) {
        failures.interruptPolicy(failure);
        writer.println(failureText(failure, arguments));
        return failureStatus();
    }

    private static final class Frame {
        private int depth;
        private boolean unit;
        private Exception endFailure;
    }

    private final class SeamRegistry extends ReferenceRegistry {

        SeamRegistry(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        boolean nameMatches(String registered, String asked) {
            return ReferenceKernel.this.nameMatches(registered, asked);
        }

        @Override
        void arrangeNames(List<String> names) {
            ReferenceKernel.this.arrangeNames(names);
        }

        @Override
        List<String> snapshot(List<String> arranged) {
            return ReferenceKernel.this.snapshot(arranged);
        }
    }

    /** The codes this reference owns for its two usage errors. */
    private enum KernelCode implements ErrorCode {

        /** A command name that is not registered. */
        UNKNOWN_COMMAND,

        /** A call nested deeper than the limit. */
        TOO_DEEP;

        @Override
        public String namespace() {
            return "diwan.test";
        }

        @Override
        public String caseName() {
            return name();
        }

        @Override
        public ErrorKind kind() {
            return ErrorKind.USAGE;
        }

        @Override
        public Set<String> contextKeys() {
            return Collections.emptySet();
        }
    }

    /** The usage error the reference throws, with no cause and no context. */
    private static final class KernelError extends DiwanException {

        private static final long serialVersionUID = 1L;

        KernelError(ErrorCode code, String message) {
            super(code, message, Collections.<String, Object>emptyMap(), null);
        }
    }
}

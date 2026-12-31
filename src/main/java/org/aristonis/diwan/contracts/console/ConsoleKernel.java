// --- about start ---
// desc: Contract of the console entry that runs named commands for one application.
// outline: DEFAULT_MAX_CALL_DEPTH, bootstrap, handle, call, commandNames, terminate, maxCallDepth
// --- about end ---
package org.aristonis.diwan.contracts.console;

import java.io.PrintWriter;
import java.util.List;

/**
 * Runs commands by name for one application, from code or from the command line.
 *
 * <p>The kernel lives as long as the application and is bootstrapped once. A unit of work
 * lives for one {@link #handle(List, PrintWriter, PrintWriter)} or one top-level
 * {@link #call(String, List, PrintWriter, PrintWriter)} and ends with
 * {@link #terminate(List, int)}. A unit never relies on {@code terminate} for durable state. One
 * kernel serves units one after another or at once.
 *
 * <p>The contract names no platform: the same contract serves a console entry, a queue worker,
 * a server or Android. The exit status belongs to the entry point, never to the kernel. A unit
 * changes no default {@code Locale}, no {@code user.timezone}, no system property, and neither
 * standard output nor standard error.
 *
 * @implSpec Implementations are thread-safe. Many threads may call {@code handle},
 *     {@code call} and {@code commandNames} on one kernel at once. No per-call data, such as
 *     the last output, a start time or a lazily built object, lives in a field, and the
 *     texts of concurrent calls that were given different writers never mix. A writer that the
 *     caller shares between concurrent calls receives their text interleaved.
 * @apiNote A method added later is a default method with a documented fallback, or comes from
 *     a superinterface that declares only methods this interface already declares, so
 *     existing implementations still compile.
 *
 *     <p>Rules every implementation follows:
 *     <ul>
 *       <li>Lookup is exact: the name must equal a registered name or alias, case-sensitive,
 *           not trimmed, not abbreviated and never compiled as a pattern. A prefix or another
 *           case is unknown.</li>
 *       <li>Arguments are the tokens of a {@code List} of {@code String}. The first token of
 *           {@code handle} is the command name; the name of {@code call} is a separate
 *           parameter. No arguments is {@code List.of()}. An empty list in {@code handle} runs
 *           the documented default command of the implementation, and the status rules still
 *           hold.</li>
 *       <li>The list is copied once on entry. Later changes by the caller are not seen, and the
 *           kernel keeps no reference to the list.</li>
 *       <li>A null command, list, element or writer throws {@code NullPointerException} before
 *           bootstrap and before any unit starts.</li>
 *       <li>A run has two writers, both of the caller: {@code output} for the result of the
 *           command and {@code errors} for warnings and errors. The command receives both, and
 *           the kernel writes the text of a run nowhere else. The one-writer forms of
 *           {@code handle} and {@code call} pass their writer as both.</li>
 *       <li>The kernel flushes both writers before it returns, on success, on failure and when
 *           an {@code Error} propagates. It never closes or stores either and offers no
 *           {@code output()} method. A writer in error state ({@code PrintWriter.checkError}
 *           true) does not change the status the kernel returns.</li>
 *       <li>Both parameters may be the same writer, and its text then keeps the order it was
 *           written in. Between two different writers no order is promised.</li>
 *       <li>Status is from 0 to 255 and 0 means success only. A failure the kernel reports is
 *           1. A parent process on POSIX sees only 8 bits, Windows has a 32-bit code with 259
 *           to avoid, and Java has no range of its own. A command status outside 0 to 255 is
 *           reported as 1, never clamped and never masked, so 256 is not 0; this holds in
 *           {@code handle} and in {@code call}. {@code terminate} receives the status that
 *           {@code handle} returns.</li>
 *       <li>Throwable policy: {@code handle} turns any {@code Exception}, from a command or
 *           from bootstrap, into status 1 and does not throw. An {@code Error} propagates
 *           from {@code handle} and from {@code call}. {@code call} passes a
 *           {@code org.aristonis.diwan.contracts.error.DiwanException} unchanged and wraps any
 *           other {@code Exception}, from a command or from bootstrap, as a
 *           {@code DiwanException} with
 *           {@code org.aristonis.diwan.contracts.error.DiwanCoreErrorCode.UNKNOWN}, the
 *           context key {@code causeType} holding the class name only, the cause kept and no
 *           value in the message. When the {@code Exception} is an
 *           {@code InterruptedException}, the kernel sets the interrupt flag of the current
 *           thread again before it reports the failure: status 1 in {@code handle}, the
 *           wrapped {@code DiwanException} in {@code call}.</li>
 *       <li>An unknown command makes {@code call} throw a {@code DiwanException} of kind
 *           {@code org.aristonis.diwan.contracts.error.ErrorKind.USAGE} with no foreign
 *           cause, and makes {@code handle} return a non-zero status (1) without throwing.
 *           This contract names no code for it: the implementing package owns the code, and a
 *           caller that needs the exact case matches
 *           {@code org.aristonis.diwan.contracts.error.ErrorCode#code()}.</li>
 *       <li>Failure is never silent: every {@code Exception} that {@code handle} turns into
 *           status 1 is reported as one line in {@code errors}, never in {@code output}
 *           unless both are the same writer. The line is free of the arguments after the
 *           command word. That line is the message of a {@code DiwanException}, which holds
 *           none, or only the class name of any other {@code Exception}. Each line break in
 *           the message ({@code \r\n}, {@code \r} or {@code \n}) is written as one space, so a
 *           message never adds a second line. The status is never the only trace.</li>
 *       <li>Privacy: no error text and no text the kernel writes holds an argument after the
 *           command word; how an unknown command is coded and worded belongs to the
 *           implementing package. No message carries values, and the message of a foreign
 *           exception is never copied; only its class name goes into {@code causeType}. The
 *           kept cause is the caller's to log; the kernel never writes it.</li>
 *       <li>Units and nesting: {@code handle} and {@code call} are one unit each, and the
 *           kernel keeps nothing of a unit in a field for the next one. A nested call on the
 *           same thread stays in the outer unit, with no second {@code terminate} and no
 *           second bootstrap. The top-level {@code handle} or {@code call} is level 1, so a
 *           limit of n lets n levels run and level n+1 throws. A unit and its depth belong to
 *           the thread that started them: work a command hands to another thread is not
 *           nested, and a call there is a new top-level call (level 1, its own unit, no
 *           {@code terminate}). A {@code handle} made from inside a command counts as a nested
 *           call for the depth. The depth is counted per thread and is restored after each
 *           call, even a failed one. The limit is {@link #maxCallDepth()}, which is
 *           {@link #DEFAULT_MAX_CALL_DEPTH} unless an implementation overrides it. A call
 *           past it throws a {@code DiwanException} of kind {@code USAGE} whose message names
 *           the effective limit, not the constant. {@code call} is not followed by
 *           {@code terminate}.</li>
 *     </ul>
 */
public interface ConsoleKernel {

    /**
     * The default limit of nested command calls, {@value #DEFAULT_MAX_CALL_DEPTH}, counted from
     * the top-level call.
     *
     * <p>The top-level {@code handle} or {@code call} is level 1, so a limit of n lets n levels
     * run and level n+1 throws.
     *
     * <p>{@link #maxCallDepth()} returns this value unless an implementation overrides it, so
     * read the method, not the constant, for the limit in force.
     *
     * <p>This is a compile-time constant copied into the class files of its callers, so
     * changing it is a BREAKING change.
     */
    int DEFAULT_MAX_CALL_DEPTH = 16;

    /**
     * Prepares the application (configuration, providers) and registers the commands.
     *
     * <p>The whole step runs once per kernel. A second call after success does nothing, and a
     * second caller that arrives while the first is working waits and returns only after the
     * first has finished, so no caller sees a half-ready kernel. The kernel is ready only after
     * the step succeeded. A failed bootstrap is final for the kernel object: it is never ready,
     * every later call throws again ({@link #handle(List, PrintWriter, PrintWriter)} returns 1
     * again) and no new attempt is made; to retry, make a new kernel. When bootstrap fails,
     * every caller waiting for it is released and gets the same failure.
     *
     * <p>A call to {@code bootstrap}, {@code handle}, {@code call} or {@code commandNames} from
     * the thread that is running bootstrap throws a {@code DiwanException} of kind
     * {@code USAGE} at once and never waits for itself; {@code handle} reports it as status 1.
     *
     * <p>{@link #call(String, List, PrintWriter, PrintWriter)},
     * {@link #handle(List, PrintWriter, PrintWriter)} and {@link #commandNames()} run this step
     * themselves under the same once-only guard, so an explicit call is optional.
     * {@link #terminate(List, int)} does not.
     *
     * @implSpec An implementation that reads its depth-limit key through
     *     {@link org.aristonis.diwan.contracts.config.ConfigSource} reads and checks it here,
     *     once. A value below 1 or not a number fails bootstrap with a
     *     {@code DiwanException} of kind {@code CONFIG}, with no fallback to the default and no
     *     argument text in the message.
     * @throws org.aristonis.diwan.contracts.error.DiwanException if the application cannot be
     *     made ready, of kind {@code CONFIG} for a bad depth-limit value, of kind {@code USAGE}
     *     when called from the thread that is running bootstrap; a non-Diwan
     *     {@code Exception} of the step is wrapped as {@code UNKNOWN} with {@code causeType}
     *     and the cause kept, and an {@code Error} propagates
     */
    void bootstrap();

    /**
     * Runs the command named by the first token with one writer for output and errors.
     *
     * <p>The failure line and every warning go to the same writer as the output. Use
     * {@link #handle(List, PrintWriter, PrintWriter)} when a program reads the output.
     *
     * @implSpec The default passes {@code output} as both writers of
     *     {@link #handle(List, PrintWriter, PrintWriter)}. An implementation that overrides it
     *     keeps that result.
     * @param arguments the command-line tokens, command name first; never null, no null element
     * @param output the caller's writer for the output and the errors of the run; never null
     * @return the exit status of the command, from 0 to 255; 1 for any failure the kernel
     *     reports
     * @throws NullPointerException if {@code arguments}, an element of it or {@code output} is
     *     null
     */
    default int handle(List<String> arguments, PrintWriter output) {
        return handle(arguments, output, output);
    }

    /**
     * Runs the command named by the first token and returns its exit status.
     *
     * <p>The first token is the command name. An empty list runs the documented default
     * command of the implementation. This method starts one unit and does not call
     * {@code terminate}; the entry code does.
     *
     * <p>Any {@code Exception}, from the command or from bootstrap, becomes status 1 and is not
     * thrown. Each such failure leaves one line in {@code errors}, free of the arguments after
     * the command word. The status goes on to {@link #terminate(List, int)}.
     *
     * <p>The rules in the type documentation apply: lookup, arguments, writers, status,
     * failures and nesting.
     *
     * @param arguments the command-line tokens, command name first; never null, no null element
     * @param output the caller's writer for the output of the command; never null
     * @param errors the caller's writer for the failure line, warnings and errors; never null,
     *     may be {@code output}
     * @return the exit status of the command, from 0 to 255; 1 for any failure the kernel
     *     reports
     * @throws NullPointerException if {@code arguments}, an element of it, {@code output} or
     *     {@code errors} is null
     */
    int handle(List<String> arguments, PrintWriter output, PrintWriter errors);

    /**
     * Runs the named command from code with one writer for output and errors.
     *
     * <p>Every warning of the command goes to the same writer as its output. Use
     * {@link #call(String, List, PrintWriter, PrintWriter)} to keep them apart.
     *
     * @implSpec The default passes {@code output} as both writers of
     *     {@link #call(String, List, PrintWriter, PrintWriter)}. An implementation that
     *     overrides it keeps that result.
     * @param command the exact command name; never null
     * @param arguments the tokens after the name, {@code List.of()} for none; never null, no
     *     null element
     * @param output the caller's writer for the output and the errors of the run; never null
     * @return the exit status of the command, from 0 to 255
     * @throws NullPointerException if {@code command}, {@code arguments}, an element of it or
     *     {@code output} is null
     * @throws org.aristonis.diwan.contracts.error.DiwanException as for
     *     {@link #call(String, List, PrintWriter, PrintWriter)}
     */
    default int call(String command, List<String> arguments, PrintWriter output) {
        return call(command, arguments, output, output);
    }

    /**
     * Runs the named command from code and returns its exit status.
     *
     * <p>The tokens do not include the name, and {@code List.of()} means no arguments. A
     * {@code DiwanException} from the command or from bootstrap passes unchanged, and any other
     * {@code Exception} is wrapped as a {@code DiwanException} of code {@code UNKNOWN}. The
     * failure reaches the caller as that exception, so the kernel writes no line for it.
     *
     * <p>A call made from inside a running command stays in the outer unit and writes to the
     * writers it is given. {@code call} is not followed by {@code terminate}.
     *
     * <p>The rules in the type documentation apply: lookup, arguments, writers, status,
     * failures and nesting.
     *
     * @param command the exact command name; never null
     * @param arguments the tokens after the name, {@code List.of()} for none; never null, no
     *     null element
     * @param output the caller's writer for the output of the command; never null
     * @param errors the caller's writer for the warnings and errors of the command; never null,
     *     may be {@code output}
     * @return the exit status of the command, from 0 to 255
     * @throws NullPointerException if {@code command}, {@code arguments}, an element of it,
     *     {@code output} or {@code errors} is null
     * @throws org.aristonis.diwan.contracts.error.DiwanException of kind {@code USAGE} if the
     *     command is unknown or the nesting is deeper than {@link #maxCallDepth()}; of another
     *     kind, or {@code UNKNOWN} for a foreign exception, if bootstrap or the command fails
     */
    int call(String command, List<String> arguments, PrintWriter output, PrintWriter errors);

    /**
     * Lists every name {@link #call(String, List, PrintWriter, PrintWriter)} accepts, aliases
     * included.
     *
     * <p>Every name in the list is accepted by {@code call}. The order is
     * {@code String.compareTo}, with no {@code Collator} and no locale, so it is the same under
     * every default locale. The list is an unmodifiable snapshot, not a live view: a command
     * registered later is not in it, and each call returns a new snapshot. This method runs
     * bootstrap first.
     *
     * @return the command names in {@code String.compareTo} order; never null
     * @throws org.aristonis.diwan.contracts.error.DiwanException if bootstrap fails, as for
     *     {@link #bootstrap()}
     */
    List<String> commandNames();

    /**
     * Ends the unit of work that a {@link #handle(List, PrintWriter, PrintWriter)} run started.
     *
     * <p>This ends one unit; it is not an application shutdown, and a hard kill gives no run
     * at all. The entry code calls it in a {@code finally} block after {@code handle}, with
     * the status {@code handle} returned, or 1 when an {@code Error} left {@code handle}. The
     * entry code then exits with that status or, when an {@code Error} left {@code handle},
     * lets the {@code Error} go on after {@code terminate}. {@code handle} does not call it, and
     * {@link #call(String, List, PrintWriter, PrintWriter)} is not followed by it. It runs on
     * the thread that called {@code handle}. Durable state is committed per unit, not here.
     *
     * <p>It does nothing when no unit ran, so {@code terminate(null, status)} after a
     * {@code handle} that refused its input never hides the {@code NullPointerException}. It
     * does not run bootstrap. An {@code Exception} inside it stays inside: the remaining end
     * steps still run and the implementation reports it, never drops it silently. An
     * {@code Error} propagates.
     *
     * @param arguments the list given to {@code handle}, or null when {@code handle} refused it
     * @param status the status {@code handle} returned, or 1 after an {@code Error}
     * @throws Error if an end step throws one
     */
    void terminate(List<String> arguments, int status);

    /**
     * Returns the nested-call limit this kernel really uses.
     *
     * <p>The default returns {@link #DEFAULT_MAX_CALL_DEPTH}. Before bootstrap it returns
     * {@link #DEFAULT_MAX_CALL_DEPTH} unless the implementation read its key when it was
     * built. This method never throws and never starts a bootstrap.
     *
     * @implSpec An implementation may return another value from its own configuration key,
     *     read through {@link org.aristonis.diwan.contracts.config.ConfigSource}. The
     *     implementing package documents the key, never this contract, and documents whether
     *     it reads the key at construction or at bootstrap. The value is at least 1; a bad
     *     value fails bootstrap with kind {@code CONFIG}, with no fallback (see
     *     {@link #bootstrap()}). The nested-call error and every document report this value,
     *     not the constant.
     * @return the nested-call limit in levels, at least 1
     */
    default int maxCallDepth() {
        return DEFAULT_MAX_CALL_DEPTH;
    }
}

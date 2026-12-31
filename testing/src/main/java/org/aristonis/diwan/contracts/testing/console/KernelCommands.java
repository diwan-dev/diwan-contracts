// --- about start ---
// desc: The command bodies that a kernel check registers: each writes its lines, returns a fixed
// status, throws a chosen throwable, records the tokens it received, or calls the kernel of its
// scene.
// outline: KernelCommands, Received, writeLine, writeBoth, returnStatus, throwing,
// throwingError, writeThenThrow, writeThenThrowError, recordInto, callNested, handleNested,
// echoTokens
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The command bodies that the kit registers on a console kernel under test.
 *
 * <p>Each factory returns one {@link KitCommand} that does one thing a check needs: it writes one
 * or two lines, returns a status, throws, records the tokens it received, or calls the kernel of
 * its scene. A body writes only to the writers it is given and keeps no state of its own; a
 * body that records writes only to the holder handed in.
 *
 * <p>Thread safety: the factories hold no state and are safe to call from any thread. A recording
 * body locks the holder it was given, so a holder shared between threads is safe when the caller
 * hands in a synchronized list or a list guarded by the same lock.
 */
final class KernelCommands {

    private static final int SUCCESS_STATUS = 0;

    private KernelCommands() {}

    /** The arguments and the output writer of one recorded run, as the body received them. */
    static final class Received {

        private final List<String> arguments;
        private final PrintWriter output;

        /**
         * Creates the record of one run.
         *
         * @param arguments the tokens the run received; copied, so a later change by the caller
         *     does not reach the record
         * @param output the writer the run received
         */
        Received(List<String> arguments, PrintWriter output) {
            this.arguments = Collections.unmodifiableList(new ArrayList<>(arguments));
            this.output = output;
        }

        /**
         * Returns the tokens of the run, in the order the kernel passed them.
         *
         * @return an unmodifiable copy of the tokens; never null
         */
        List<String> arguments() {
            return arguments;
        }

        /**
         * Returns the output writer of the run.
         *
         * @return the writer the run received
         */
        PrintWriter output() {
            return output;
        }
    }

    /**
     * Creates a body that writes one line to its output writer and returns a status.
     *
     * @param line the exact text of the line, without the line separator; not null
     * @param status the status the body returns
     * @return the body; never null
     * @throws NullPointerException if {@code line} is {@code null}
     */
    static KitCommand writeLine(String line, int status) {
        Objects.requireNonNull(line, "line");
        return (arguments, output, errors) -> {
            output.println(line);
            return status;
        };
    }

    /**
     * Creates a body that writes one line to each of its writers and returns a status.
     *
     * @param line the exact text of the output line, without the line separator; not null
     * @param errorLine the exact text of the error line, without the line separator; not null
     * @param status the status the body returns
     * @return the body; never null
     * @throws NullPointerException if {@code line} or {@code errorLine} is {@code null}
     */
    static KitCommand writeBoth(String line, String errorLine, int status) {
        Objects.requireNonNull(line, "line");
        Objects.requireNonNull(errorLine, "errorLine");
        return (arguments, output, errors) -> {
            output.println(line);
            errors.println(errorLine);
            return status;
        };
    }

    /**
     * Creates a body that returns a fixed status and writes nothing.
     *
     * @param status the status the body returns
     * @return the body; never null
     */
    static KitCommand returnStatus(int status) {
        return (arguments, output, errors) -> status;
    }

    /**
     * Creates a body that throws the given exception on every run.
     *
     * @param failure the exception to throw; not null
     * @return the body; never null
     * @throws NullPointerException if {@code failure} is {@code null}
     */
    static KitCommand throwing(Exception failure) {
        Objects.requireNonNull(failure, "failure");
        return (arguments, output, errors) -> {
            throw failure;
        };
    }

    /**
     * Creates a body that throws the given error on every run.
     *
     * @param failure the error to throw; not null
     * @return the body; never null
     * @throws NullPointerException if {@code failure} is {@code null}
     */
    static KitCommand throwingError(Error failure) {
        Objects.requireNonNull(failure, "failure");
        return (arguments, output, errors) -> {
            throw failure;
        };
    }

    /**
     * Creates a body that writes one line to each of its writers and then throws the given
     * exception, so a kernel that does not flush after a failure leaves a line unflushed.
     *
     * @param line the exact text of the line, without the line separator; not null
     * @param failure the exception to throw after the write; not null
     * @return the body; never null
     * @throws NullPointerException if {@code line} or {@code failure} is {@code null}
     */
    static KitCommand writeThenThrow(String line, Exception failure) {
        Objects.requireNonNull(line, "line");
        Objects.requireNonNull(failure, "failure");
        return (arguments, output, errors) -> {
            output.println(line);
            errors.println(line);
            throw failure;
        };
    }

    /**
     * Creates a body that writes one line to each of its writers and then throws the given error,
     * so a kernel that does not flush before the error leaves a line unflushed.
     *
     * @param line the exact text of the line, without the line separator; not null
     * @param failure the error to throw after the write; not null
     * @return the body; never null
     * @throws NullPointerException if {@code line} or {@code failure} is {@code null}
     */
    static KitCommand writeThenThrowError(String line, Error failure) {
        Objects.requireNonNull(line, "line");
        Objects.requireNonNull(failure, "failure");
        return (arguments, output, errors) -> {
            output.println(line);
            errors.println(line);
            throw failure;
        };
    }

    /**
     * Creates a body that adds the record of each run to the holder and returns a status.
     *
     * @param holder the list that receives one record per run; not null
     * @param status the status the body returns
     * @return the body; never null
     * @throws NullPointerException if {@code holder} is {@code null}
     */
    static KitCommand recordInto(List<Received> holder, int status) {
        Objects.requireNonNull(holder, "holder");
        return (arguments, output, errors) -> {
            Received received = new Received(arguments, output);
            synchronized (holder) {
                holder.add(received);
            }
            return status;
        };
    }

    /**
     * Creates a body that runs a named command of the scene's kernel and returns its status.
     *
     * @param scene the scene whose kernel runs the command; not null
     * @param command the name of the command to run; not null
     * @return the body; never null
     * @throws NullPointerException if {@code scene} or {@code command} is {@code null}
     */
    static KitCommand callNested(KernelScene scene, String command) {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(command, "command");
        return (arguments, output, errors) ->
                scene.kernel().call(command, arguments, output, errors);
    }

    /**
     * Creates a body that hands its tokens to the scene's kernel as a unit of work.
     *
     * @param scene the scene whose kernel handles the unit; not null
     * @return the body; never null
     * @throws NullPointerException if {@code scene} is {@code null}
     */
    static KitCommand handleNested(KernelScene scene) {
        Objects.requireNonNull(scene, "scene");
        return (arguments, output, errors) -> scene.kernel().handle(arguments, output, errors);
    }

    /**
     * Creates a body that writes its tokens joined by a separator on one line and returns 0.
     *
     * @param separator the text placed between two tokens; not null
     * @return the body; never null
     * @throws NullPointerException if {@code separator} is {@code null}
     */
    static KitCommand echoTokens(String separator) {
        Objects.requireNonNull(separator, "separator");
        return (arguments, output, errors) -> {
            output.println(String.join(separator, arguments));
            return SUCCESS_STATUS;
        };
    }
}

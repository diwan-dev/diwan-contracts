// --- about start ---
// desc: The body of one command that the kit registers on a console kernel under test, run with
// the argument tokens and the caller writer.
// outline: run
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.util.List;

/**
 * The body of one command that the kit registers on the console kernel under test.
 *
 * <p>The kit writes every body. A body writes only to the writer it is given and returns a status
 * the kit chose, or throws what the check needs: an {@code Exception}, an {@code Error} or an
 * {@code InterruptedException}. The body declares {@code throws Exception} so a check can throw a
 * checked exception without wrapping it.
 *
 * <p>Thread safety: a body holds no shared state of its own; whether a call is safe next to other
 * calls depends on the check that wrote the body.
 */
@FunctionalInterface
public interface KitCommand {

    /**
     * Runs the command with the tokens the kernel passes and the caller writer.
     *
     * @param arguments the tokens after the command name, in order; never null
     * @param output the writer of the caller; never null
     * @return the status the kit chose
     * @throws Exception if the check that wrote the body needs a failure; the client's
     *     registration never catches it, so the kernel applies its own failure rules
     */
    int run(List<String> arguments, PrintWriter output) throws Exception;
}

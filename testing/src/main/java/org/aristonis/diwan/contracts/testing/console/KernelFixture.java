// --- about start ---
// desc: The parts the kit gives the kernel factory: the kit commands, the aliases, the default
// command and the two lifecycle steps the kernel under test must run.
// outline: commands, aliases, defaultCommand, bootstrapStep, endStep
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.List;
import java.util.Map;

/**
 * The parts the kit gives the kernel factory, from which the client builds the kernel under test.
 *
 * <p>The kit fills the fixture before the factory runs. The factory registers {@link #commands()}
 * under their names, {@link #aliases()} as alternative names, and {@link #defaultCommand()} as the
 * command an empty argument list runs, then wires {@link #bootstrapStep()} and
 * {@link #endStep(List, int)} into its own bootstrap and terminate. The names are built at run
 * time, so a kernel cannot pass by knowing a fixed name.
 *
 * <p>The maps are unmodifiable and keep insertion order. The kit never changes the fixture after
 * the factory returned.
 *
 * <p>Clients call the fixture and do not implement it. Members may be added later as default
 * methods.
 *
 * <p>Thread safety: every member is safe to call from any thread.
 */
public interface KernelFixture {

    /**
     * Returns the kit commands the kernel must register, by name.
     *
     * @return the unmodifiable map from command name to kit command, in insertion order, never
     *         {@code null} and never empty
     */
    Map<String, KitCommand> commands();

    /**
     * Returns the aliases the kernel must register, by alias.
     *
     * @return the unmodifiable map from alias to command name, in insertion order, never
     *         {@code null}; each value is a key of {@link #commands()}
     */
    Map<String, String> aliases();

    /**
     * Returns the name of the command that an empty argument list runs.
     *
     * @return the default command name, a key of {@link #commands()}, never {@code null}
     */
    String defaultCommand();

    /**
     * Runs the step the kernel must call once inside its client bootstrap.
     *
     * <p>The kernel calls it during bootstrap and never at construction. A kernel that bootstraps
     * inside the factory fails the check with a clear message.
     */
    void bootstrapStep();

    /**
     * Runs the step the kernel must call from its terminate.
     *
     * @param arguments the list of arguments the kernel got for the run, never {@code null}
     * @param status the exit status the kernel returned for the run
     */
    void endStep(List<String> arguments, int status);
}

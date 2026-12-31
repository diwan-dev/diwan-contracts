// --- about start ---
// desc: The kit's holder of the kernel fixture parts: the commands, the aliases, the default
// command and the two lifecycle steps, copied once when the kit builds it.
// outline: KernelFixtureImpl, commands, aliases, defaultCommand, bootstrapStep, endStep
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * The kit's holder of the kernel fixture parts, copied once from the values the kit builds.
 *
 * <p>The maps are unmodifiable views over private copies, so the factory cannot change the
 * fixture after construction and sees the insertion order the kit chose. The holder keeps no
 * reference to a kernel, so a kernel under test never reaches the kit through it.
 *
 * <p>Thread safety: the copies are made only in the constructor, so every member is safe to call
 * from any thread once construction has returned.
 */
final class KernelFixtureImpl implements KernelFixture {

    private final Map<String, KitCommand> commands;
    private final Map<String, String> aliases;
    private final String defaultCommand;
    private final Runnable bootstrap;
    private final BiConsumer<List<String>, Integer> end;

    /**
     * Creates the fixture from the parts the kit built; the maps are copied.
     *
     * @param commands the kit commands by name; not null
     * @param aliases the aliases by alias, each value a key of {@code commands}; not null
     * @param defaultCommand the name an empty argument list runs; not null
     * @param bootstrapStep the step the kernel runs inside its bootstrap; not null
     * @param endStep the step the kernel runs from its terminate, given the arguments and the
     *     status; not null
     * @throws NullPointerException if any argument is {@code null}
     */
    KernelFixtureImpl(
            Map<String, KitCommand> commands,
            Map<String, String> aliases,
            String defaultCommand,
            Runnable bootstrapStep,
            BiConsumer<List<String>, Integer> endStep) {
        this.commands = Collections.unmodifiableMap(
                new LinkedHashMap<>(Objects.requireNonNull(commands, "commands")));
        this.aliases = Collections.unmodifiableMap(
                new LinkedHashMap<>(Objects.requireNonNull(aliases, "aliases")));
        this.defaultCommand = Objects.requireNonNull(defaultCommand, "defaultCommand");
        this.bootstrap = Objects.requireNonNull(bootstrapStep, "bootstrapStep");
        this.end = Objects.requireNonNull(endStep, "endStep");
    }

    @Override
    public Map<String, KitCommand> commands() {
        return commands;
    }

    @Override
    public Map<String, String> aliases() {
        return aliases;
    }

    @Override
    public String defaultCommand() {
        return defaultCommand;
    }

    @Override
    public void bootstrapStep() {
        bootstrap.run();
    }

    @Override
    public void endStep(List<String> arguments, int status) {
        end.accept(arguments, status);
    }
}

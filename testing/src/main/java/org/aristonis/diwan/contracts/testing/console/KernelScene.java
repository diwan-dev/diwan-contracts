// --- about start ---
// desc: The one place a kernel check builds its fixture and its kernel from: a builder for the
// kit parts, the holder a command reads the kernel from, and the thread safe probes of the two
// lifecycle steps.
// outline: KernelScene, EndStep, EndCall, command, alias, defaultTo, onBootstrap, onEnd, start,
// kernel, bootstrapRuns, endCalls
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The scene of one kernel check: it collects the kit commands, builds the fixture, builds the
 * kernel once through the factory of the implementation under test and keeps the probes.
 *
 * <p>A kit command that must reach its kernel (a nested call, a nested handle, a call from the
 * bootstrap step) closes over the scene and calls {@link #kernel()} when it runs, never earlier.
 * The kernel lives in a holder owned by the scene, so there is no static state and no thread
 * local, and two checks share nothing. A kernel that runs a kit command while its own factory is
 * still running finds the holder empty and the check fails with a fixed message.
 *
 * <p>The probes count the runs of the bootstrap step and record every call of the end step with
 * a copy of its arguments and its status. Every failure text names the rule and never a value.
 *
 * <p>Thread safety: the builder methods are for the one thread that sets the scene up. The
 * holder and the probes are safe to use from any thread once {@link #start} has been called.
 */
final class KernelScene {

    /** The failure text of a kernel that ran kit code before its factory returned. */
    private static final String EARLY_RUN =
            "the kernel ran code before the factory returned";

    /** The failure text of a kernel that ran its bootstrap step inside its factory. */
    private static final String EARLY_BOOTSTRAP =
            "the kernel ran its bootstrap step before the factory returned";

    /** The kernel under test, empty until the factory has returned. */
    private final AtomicReference<ConsoleKernel> holder = new AtomicReference<>();

    private final Map<String, KitCommand> commands = new LinkedHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();
    private final AtomicInteger bootstrapRuns = new AtomicInteger();
    private final List<EndCall> endCalls = Collections.synchronizedList(new ArrayList<>());
    private String defaultCommand;
    private Runnable bootstrapExtra = () -> { };
    private EndStep endExtra = (arguments, status) -> { };

    /** The step a kernel runs from its terminate, given the arguments and the status. */
    interface EndStep {

        /**
         * Runs the step.
         *
         * @param arguments the argument tokens the kernel passes; not null
         * @param status the status the kernel passes
         */
        void run(List<String> arguments, int status);
    }

    /** One recorded call of the end step: a copy of the arguments and the status. */
    static final class EndCall {

        private final List<String> arguments;
        private final int status;

        /**
         * Creates the record with a private copy of the arguments.
         *
         * @param arguments the argument tokens of the call; copied
         * @param status the status of the call
         */
        EndCall(List<String> arguments, int status) {
            this.arguments = Collections.unmodifiableList(new ArrayList<>(arguments));
            this.status = status;
        }

        /**
         * Returns the argument tokens of the call.
         *
         * @return the unmodifiable copy of the arguments; never null
         */
        List<String> arguments() {
            return arguments;
        }

        /**
         * Returns the status of the call.
         *
         * @return the status the kernel passed
         */
        int status() {
            return status;
        }
    }

    /**
     * Registers a kit command.
     *
     * @param name the name the command runs under; not null
     * @param body the command body; not null
     * @return this scene
     * @throws NullPointerException if an argument is {@code null}
     */
    KernelScene command(String name, KitCommand body) {
        commands.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(body, "body"));
        return this;
    }

    /**
     * Registers an alias of a command name.
     *
     * @param alias the alias; not null
     * @param name the command name it stands for; not null
     * @return this scene
     * @throws NullPointerException if an argument is {@code null}
     */
    KernelScene alias(String alias, String name) {
        aliases.put(Objects.requireNonNull(alias, "alias"), Objects.requireNonNull(name, "name"));
        return this;
    }

    /**
     * Sets the name an empty argument list runs.
     *
     * @param name the default command name; not null
     * @return this scene
     * @throws NullPointerException if {@code name} is {@code null}
     */
    KernelScene defaultTo(String name) {
        this.defaultCommand = Objects.requireNonNull(name, "name");
        return this;
    }

    /**
     * Sets a step to run inside the bootstrap step, after it is counted.
     *
     * @param step the step; not null
     * @return this scene
     * @throws NullPointerException if {@code step} is {@code null}
     */
    KernelScene onBootstrap(Runnable step) {
        this.bootstrapExtra = Objects.requireNonNull(step, "step");
        return this;
    }

    /**
     * Sets a step to run inside the end step, after the call is recorded.
     *
     * @param step the step; not null
     * @return this scene
     * @throws NullPointerException if {@code step} is {@code null}
     */
    KernelScene onEnd(EndStep step) {
        this.endExtra = Objects.requireNonNull(step, "step");
        return this;
    }

    /**
     * Freezes the scene into a fixture, builds the kernel once and keeps it in the holder.
     *
     * @param factory the factory of the implementation under test; not null
     * @return the kernel the factory built; never null
     * @throws NullPointerException if {@code factory} is {@code null}
     * @throws IllegalStateException if no default command was set
     * @throws AssertionError if the factory returns {@code null} or runs the bootstrap step
     */
    ConsoleKernel start(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Objects.requireNonNull(factory, "factory");
        if (defaultCommand == null) {
            throw new IllegalStateException("the scene has no default command");
        }
        final Runnable extraBootstrap = bootstrapExtra;
        final EndStep extraEnd = endExtra;
        KernelFixture fixture = new KernelFixtureImpl(
                commands,
                aliases,
                defaultCommand,
                () -> {
                    bootstrapRuns.incrementAndGet();
                    extraBootstrap.run();
                },
                (arguments, status) -> {
                    endCalls.add(new EndCall(arguments, status));
                    extraEnd.run(arguments, status);
                });
        ConsoleKernel kernel =
                Verify.built(() -> factory.apply(fixture), "console kernel");
        if (bootstrapRuns.get() != 0) {
            Verify.fail(EARLY_BOOTSTRAP);
        }
        holder.set(kernel);
        return kernel;
    }

    /**
     * Returns the kernel under test for a kit command that runs while the kernel is working.
     *
     * @return the kernel the factory built; never null
     * @throws AssertionError if the factory has not returned yet
     */
    ConsoleKernel kernel() {
        ConsoleKernel kernel = holder.get();
        if (kernel == null) {
            Verify.fail(EARLY_RUN);
        }
        return kernel;
    }

    /**
     * Returns how many times the kernel ran the bootstrap step.
     *
     * @return the number of runs so far
     */
    int bootstrapRuns() {
        return bootstrapRuns.get();
    }

    /**
     * Returns the end step calls recorded so far.
     *
     * @return a snapshot copy in call order; never null
     */
    List<EndCall> endCalls() {
        synchronized (endCalls) {
            return new ArrayList<>(endCalls);
        }
    }
}

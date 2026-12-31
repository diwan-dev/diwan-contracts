// --- about start ---
// desc: Runs every rule of the ConsoleKernel contract against an implementation, as plain
// checks; verifyAll skips the locale check through KitLocale.
// outline: KernelContract, LOCALE_CHECKS, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;

/**
 * The contract test kit for {@link ConsoleKernel}: it runs every rule of the kernel contract
 * against an implementation that the client builds through a factory from a {@link KernelFixture}.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend, because
 * a test framework finds tests by annotation and a base class without annotations would run
 * nothing.
 *
 * <p>The kit runs 60 checks, named {@code kernel.<group>.<rule>}; {@link #verifyAll()} runs 59 of
 * them and skips the one that sets the JVM default locale.
 *
 * <p><strong>One check sets the JVM default locale</strong> for the whole process to prove that
 * command names are matched the same way in every locale, and restores it afterwards. That check
 * is {@code kernel.locale.turkishLookup}. It is part of {@link #checks()} but {@link #verifyAll()}
 * leaves it out, so run it on its own, never in parallel with tests that depend on the default
 * locale.
 *
 * <p>The checks that need a second thread start daemon threads with fixed bounds and never sleep,
 * so a kernel that blocks forever fails a check and does not hang the run.
 *
 * <p>The factory receives a {@link KernelFixture} and returns a kernel built from it. The client
 * registers {@link KernelFixture#commands()} under their names, {@link KernelFixture#aliases()}
 * as alternative names and {@link KernelFixture#defaultCommand()} as the command an empty argument
 * list runs, and wires {@link KernelFixture#bootstrapStep()} and
 * {@link KernelFixture#endStep(List, int)} into its own bootstrap and terminate. For example:
 *
 * <pre>{@code
 * new KernelContract(fixture -> {
 *     MyKernel kernel = new MyKernel();
 *     fixture.commands().forEach((name, command) ->
 *             kernel.register(name, (arguments, output, errors) -> {
 *                 try {
 *                     return command.run(arguments, output, errors);
 *                 } catch (RuntimeException | Error e) {
 *                     throw e;
 *                 } catch (Exception e) {
 *                     throw new IllegalStateException(e);
 *                 }
 *             }));
 *     fixture.aliases().forEach(kernel::alias);
 *     kernel.setDefault(fixture.defaultCommand());
 *     kernel.onBootstrap(fixture::bootstrapStep);
 *     kernel.onEnd(fixture::endStep);
 *     return kernel;
 * }).verifyAll();
 * }</pre>
 *
 * <p>Register only the commands and aliases of the fixture, and turn off the commands your kernel
 * brings itself, such as {@code list} and {@code help}: the kit expects
 * {@link ConsoleKernel#commandNames()} to hold exactly the registered names.
 *
 * <p>{@code KitCommand.run} declares {@code throws Exception}. A client command interface that
 * does not declare it needs an adapter like the lambda above: it rethrows a
 * {@link RuntimeException} or an {@link Error} as it is and wraps a checked {@link Exception}. A
 * client interface that declares {@code throws Exception} can take {@code command::run} directly.
 * The bootstrap step is the method reference {@code fixture::bootstrapStep}, never the call
 * {@code fixture.bootstrapStep()} passed as a value.
 *
 * <p>Each check builds its own kernels from the factory, a new kernel on every call, and a check
 * may call the factory more than once. The factory must not bootstrap the kernel and must not run
 * a command before it returns; a factory that does fails the check that asked for the kernel.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new KernelContract(MyKernel::from).verifyAll()}, or a {@code @TestFactory} that
 *       makes one dynamic test per element of {@link #checks()}, each calling
 *       {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code KernelContract { MyKernel.from(it) }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 *   <li>Plain {@code main}: call {@code verifyAll()} and let the {@link AssertionError} end the
 *       program.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p>The kit moves with the contract version. When the rules of a contract grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one. A check name never changes once shipped.
 *
 * <p>The kit does not pin these rules of the kernel contract, so no check fails when an
 * implementation breaks them. An implementation must test them itself.
 * <ul>
 *   <li>A bad depth-limit value: it is a configuration error that needs the package's own key, so
 *       the kit cannot set it.
 *   <li>The rule that the kernel keeps no reference to the argument list or to a writer after a
 *       call returns.
 *   <li>A change of the argument list by another thread during the copy.
 *   <li>Leaks held inside the implementation, such as thread-locals and caches.
 *   <li>An {@link Exception} thrown by an end step is reported, and the other end steps still run
 *       after it.
 *   <li>A kernel whose waiting callers spin and stay {@code RUNNABLE} instead of blocking: the
 *       bootstrap checks read a thread that does not block as not waiting, so they report such a
 *       kernel as not waiting.
 *   <li>The process exit and the platform entry, such as a {@code main} method.
 * </ul>
 * The kernel has no {@code output()} method, so the kit reads output only from the writers it
 * passes to {@code call} and {@code handle}.
 *
 * <p>Thread safety: {@link #checks()} is safe to call from any thread. A check runs on the thread
 * that calls it, and the kernel under test belongs to the caller.
 */
public final class KernelContract {

    /** The names of the checks that set the JVM default locale; {@code verifyAll} skips them. */
    static final Set<String> LOCALE_CHECKS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Collections.singletonList(KernelLocaleChecks.TURKISH_LOOKUP)));

    private final Function<KernelFixture, ? extends ConsoleKernel> factory;
    private final KernelWaits waits;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a function that builds a new kernel from the given fixture; it returns a
     *     fresh instance on every call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public KernelContract(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        this(factory, KernelWaits.STANDARD);
    }

    /**
     * Creates the kit with other wait limits, for the kit's own tests of kernels that hang.
     *
     * @param factory a function that builds a new kernel from the given fixture
     * @param waits the wait limits of the checks that hold a thread
     * @throws NullPointerException if an argument is {@code null}
     */
    KernelContract(
            Function<KernelFixture, ? extends ConsoleKernel> factory, KernelWaits waits) {
        this.factory = Objects.requireNonNull(factory, "factory");
        this.waits = Objects.requireNonNull(waits, "waits");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code kernel.<group>.<rule>} and never change or disappear once
     * shipped. Every call builds the list again; the checks hold no state of their own, and the
     * factory runs only when a check runs.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(KernelLookupChecks.of(factory));
        all.addAll(KernelArgsChecks.of(factory));
        all.addAll(KernelNullChecks.of(factory));
        all.addAll(KernelWriterChecks.of(factory));
        all.addAll(KernelStatusChecks.of(factory));
        all.addAll(KernelThrowableChecks.of(factory));
        all.addAll(KernelUnknownChecks.of(factory));
        all.addAll(KernelPrivacyChecks.of(factory));
        all.addAll(KernelTerminateChecks.of(factory));
        all.addAll(KernelBootstrapChecks.of(factory, waits));
        all.addAll(KernelDepthChecks.of(factory, waits));
        all.addAll(KernelUnitChecks.of(factory, waits));
        all.addAll(KernelGlobalChecks.of(factory));
        all.addAll(KernelNameChecks.of(factory));
        all.addAll(KernelLocaleChecks.of(factory));
        return Collections.unmodifiableList(all);
    }

    /**
     * Runs every check except the locale check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message of the error lists each failed
     * rule by name and detail, one per line, and each failure is also attached as a suppressed
     * error.
     *
     * <p>The check {@code kernel.locale.turkishLookup} is not run, because it sets the JVM default
     * locale. Run it on its own, from {@link #checks()}, and never in parallel with tests that
     * depend on the default locale.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(KitLocale.without(checks(), LOCALE_CHECKS), "kernel");
    }
}

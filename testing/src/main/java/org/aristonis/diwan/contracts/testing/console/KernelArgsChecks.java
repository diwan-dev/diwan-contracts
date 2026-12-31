// --- about start ---
// desc: The checks of the arguments a console kernel passes to a command: the tokens after the
// name arrive in order, an empty list stays empty, an empty handle runs the default command, and
// a list the caller changes after a run is not seen by a command that kept it.
// outline: KernelArgsChecks, of, tokensAfterNameInOrder, emptyListReachesTheCommand,
// emptyHandleRunsDefault, callerListChangeIsNotSeen
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the argument tokens a command receives: the order of the tokens, the empty list,
 * the default command of an empty unit of work and the copy a kernel makes of the caller's list.
 *
 * <p>Check names have the shape {@code kernel.args.<rule>} and never change once shipped. Every
 * check builds its own scene and its own kernel from the factory, so no check depends on another.
 * The check that keeps a list changes only the list it created itself.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelArgsChecks {

    private static final int BODY_STATUS = 5;
    private static final int DEFAULT_STATUS = 7;
    private static final int BOOTSTRAP_ONCE = 1;
    private static final String DEFAULT_LINE = "the default body ran";

    private KernelArgsChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.args.tokensAfterNameInOrder",
                () -> tokensAfterNameInOrder(factory)));
        checks.add(new ContractCheck("kernel.args.emptyListReachesTheCommand",
                () -> emptyListReachesTheCommand(factory)));
        checks.add(new ContractCheck("kernel.args.emptyHandleRunsDefault",
                () -> emptyHandleRunsDefault(factory)));
        checks.add(new ContractCheck("kernel.args.callerListChangeIsNotSeen",
                () -> callerListChangeIsNotSeen(factory)));
        return checks;
    }

    private static void tokensAfterNameInOrder(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        List<KernelCommands.Received> seen = new ArrayList<>();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.recordInto(seen, BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        List<String> given = KernelExpect.freshTokens("one", "two", "three");
        KernelExpect.Run handled = KernelExpect.handle(kernel, KernelExpect.withName(name, given));
        Verify.isTrue(handled.status() == BODY_STATUS,
                "handle did not return the status of the command");
        Verify.isTrue(seen.size() == 1 && given.equals(seen.get(0).arguments()),
                "handle did not pass the tokens after the first one in order");
        Verify.isTrue(scene.bootstrapRuns() == BOOTSTRAP_ONCE,
                "the bootstrap step did not run once after the first handle");
        KernelExpect.Run called = KernelExpect.call(kernel, KernelNames.fresh(name), given);
        Verify.isTrue(called.status() == BODY_STATUS,
                "call did not return the status of the command");
        Verify.isTrue(seen.size() == 2 && given.equals(seen.get(1).arguments()),
                "call did not pass the tokens in order");
    }

    private static void emptyListReachesTheCommand(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        List<KernelCommands.Received> seen = new ArrayList<>();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.recordInto(seen, BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        KernelExpect.Run called = KernelExpect.call(kernel, name, Collections.<String>emptyList());
        Verify.isTrue(called.status() == BODY_STATUS,
                "call did not return the status of the command for an empty list");
        Verify.isTrue(seen.size() == 1 && seen.get(0).arguments().isEmpty(),
                "call did not pass an empty list to the command");
        KernelExpect.Run handled = KernelExpect.handle(
                kernel, KernelExpect.withName(
                        KernelNames.fresh(name), Collections.<String>emptyList()));
        Verify.isTrue(handled.status() == BODY_STATUS,
                "handle did not return the status of the command for a lone name");
        Verify.isTrue(seen.size() == 2 && seen.get(1).arguments().isEmpty(),
                "handle did not pass an empty list for a lone name");
    }

    private static void emptyHandleRunsDefault(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        String other = KernelNames.aliasName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(DEFAULT_LINE, DEFAULT_STATUS))
                .command(other, KernelCommands.returnStatus(BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        KernelExpect.Run handled = KernelExpect.handle(kernel, Collections.<String>emptyList());
        KernelExpect.exactLine(handled.text(), DEFAULT_LINE);
        Verify.isTrue(handled.status() == DEFAULT_STATUS,
                "handle of an empty list did not return the status of the default command");
    }

    private static void callerListChangeIsNotSeen(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        List<List<String>> kept = new ArrayList<>();
        KernelScene scene = new KernelScene()
                .command(name, (arguments, output, errors) -> {
                    kept.add(arguments);
                    return BODY_STATUS;
                })
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        List<String> original = KernelExpect.freshTokens("one", "two");
        List<String> caller = KernelExpect.freshTokens("one", "two");
        KernelExpect.Run first = KernelExpect.call(kernel, name, caller);
        Verify.isTrue(first.status() == BODY_STATUS && kept.size() == 1
                        && original.equals(kept.get(0)),
                "call did not pass the tokens of the caller to the command");
        caller.set(0, "changed");
        caller.add("added");
        Verify.isTrue(original.equals(kept.get(0)),
                "a list kept by a command changed when the caller changed its own list");
        KernelExpect.Run second = KernelExpect.handle(
                kernel, KernelExpect.withName(KernelNames.fresh(name), original));
        Verify.isTrue(second.status() == BODY_STATUS && kept.size() == 2
                        && original.equals(kept.get(1)) && original.equals(kept.get(0)),
                "a later run did not see the original tokens");
    }
}

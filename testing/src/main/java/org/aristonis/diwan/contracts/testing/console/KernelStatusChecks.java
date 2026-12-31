// --- about start ---
// desc: The checks of the status a console kernel reports: 0, 1, 7 and 255 pass through call and
// handle unchanged, a status outside 0 to 255 is reported as 1 and never clamped or masked, and
// the end step receives exactly the status that handle returned.
// outline: KernelStatusChecks, of, passesThroughInRange, outOfRangeIsOne,
// terminateGetsHandleStatus, sceneWith, expectStatus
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
 * The checks of the status of a command run through a console kernel: a status from 0 to 255 is
 * reported as it is, any other status is reported as 1, and the end step gets the status that
 * {@code handle} returned.
 *
 * <p>Check names have the shape {@code kernel.status.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. Each status is returned by its own kit command, registered under a name built at run
 * time.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelStatusChecks {

    private static final int[] IN_RANGE = {7, 0, 1, 255};
    private static final int[] OUT_OF_RANGE = {
        -1, 256, 257, 1000, 65536, Integer.MAX_VALUE, Integer.MIN_VALUE
    };
    private KernelStatusChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.status.passesThroughInRange",
                () -> passesThroughInRange(factory)));
        checks.add(new ContractCheck("kernel.status.outOfRangeIsOne",
                () -> outOfRangeIsOne(factory)));
        checks.add(new ContractCheck("kernel.status.terminateGetsHandleStatus",
                () -> terminateGetsHandleStatus(factory)));
        return checks;
    }

    private static void passesThroughInRange(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = sceneWith(IN_RANGE).start(factory);
        for (int index = 0; index < IN_RANGE.length; index++) {
            expectStatus(kernel, index, IN_RANGE[index], IN_RANGE[index]);
        }
    }

    private static void outOfRangeIsOne(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = sceneWith(OUT_OF_RANGE).start(factory);
        for (int index = 0; index < OUT_OF_RANGE.length; index++) {
            expectStatus(kernel, index, OUT_OF_RANGE[index], KernelExpect.FAILURE_STATUS);
        }
    }

    private static void terminateGetsHandleStatus(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        int[] statuses = {7, 256, -1, 0};
        KernelScene scene = sceneWith(statuses);
        ConsoleKernel kernel = scene.start(factory);
        for (int index = 0; index < statuses.length; index++) {
            List<String> tokens = KernelExpect.tokens(KernelExpect.commandName(index));
            int returned = KernelExpect.handle(kernel, tokens).status();
            kernel.terminate(tokens, returned);
            List<KernelScene.EndCall> ended = scene.endCalls();
            Verify.isTrue(ended.size() == index + 1,
                    "terminate did not run the end step once for one handle run");
            Verify.isTrue(ended.get(index).status() == returned,
                    "terminate did not give the end step the status that handle returned");
        }
    }

    /** Registers one command per status, named by its position, and makes the first default. */
    private static KernelScene sceneWith(int[] statuses) {
        KernelScene scene = new KernelScene();
        for (int index = 0; index < statuses.length; index++) {
            scene.command(KernelExpect.commandName(index),
                    KernelCommands.returnStatus(statuses[index]));
        }
        return scene.defaultTo(KernelExpect.commandName(0));
    }

    /** Both entry points must report the same expected status for the command at the index. */
    private static void expectStatus(
            ConsoleKernel kernel, int index, int returned, int expected) {
        String name = KernelNames.fresh(KernelExpect.commandName(index));
        int viaCall = KernelExpect.call(kernel, name, Collections.<String>emptyList()).status();
        Verify.isTrue(viaCall == expected,
                "call did not report the expected status for a command status");
        int viaHandle = KernelExpect.handle(kernel, KernelExpect.tokens(name)).status();
        Verify.isTrue(viaHandle == expected,
                "handle did not report the expected status for a command status");
    }
}

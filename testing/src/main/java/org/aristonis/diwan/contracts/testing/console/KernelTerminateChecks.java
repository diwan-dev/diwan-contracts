// --- about start ---
// desc: The checks of when a console kernel runs its end step: terminate with no unit run does
// nothing, one handle unit ends the step once with its own arguments and status 1, and call
// alone never ends it. An Exception from the end step stays inside terminate and the next unit
// still ends, and an Error from the end step propagates as the same object.
// outline: KernelTerminateChecks, of, noUnitDoesNothing, handleUnitEndsOncePerRun,
// neverAfterCall, endStepExceptionStaysInside, endStepErrorPropagates, sceneWithKnown,
// sceneWithFailing, runUnit, expectEndCalls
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
 * The checks of when {@code terminate} runs the end step: only after a {@code handle} unit, once
 * per unit, with the arguments and the status of that unit, and never after {@code call} alone.
 * An Exception from the end step stays inside {@code terminate}; an Error from it propagates.
 *
 * <p>Check names have the shape {@code kernel.terminate.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The end step and the bootstrap step are observed through the scene.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelTerminateChecks {

    private static final String OUTPUT_LINE = "the known command ran";
    private static final int BODY_STATUS = 3;
    private KernelTerminateChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.terminate.noUnitDoesNothing",
                () -> noUnitDoesNothing(factory)));
        checks.add(new ContractCheck("kernel.terminate.handleUnitEndsOncePerRun",
                () -> handleUnitEndsOncePerRun(factory)));
        checks.add(new ContractCheck("kernel.terminate.neverAfterCall",
                () -> neverAfterCall(factory)));
        checks.add(new ContractCheck("kernel.terminate.endStepExceptionStaysInside",
                () -> endStepExceptionStaysInside(factory)));
        checks.add(new ContractCheck("kernel.terminate.endStepErrorPropagates",
                () -> endStepErrorPropagates(factory)));
        return checks;
    }

    private static void noUnitDoesNothing(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        KernelScene scene = sceneWithFailing();
        ConsoleKernel kernel = scene.start(factory);
        List<String> ran = KernelExpect.tokens(KernelNames.exactName());
        Verify.isTrue(KernelExpect.handle(kernel, ran).status() == KernelExpect.FAILURE_STATUS,
                "handle did not return status 1 for a failing command");
        kernel.terminate(ran, KernelExpect.FAILURE_STATUS);
        expectEndCalls(scene, 1, "the first terminate after a handle unit");
        kernel.terminate(ran, KernelExpect.FAILURE_STATUS);
        expectEndCalls(scene, 1, "a second terminate with no unit left");

        KernelScene fresh = sceneWithFailing();
        ConsoleKernel idle = fresh.start(factory);
        idle.terminate(null, KernelExpect.FAILURE_STATUS);
        idle.terminate(ran, KernelExpect.FAILURE_STATUS);
        expectEndCalls(fresh, 0, "terminate on a kernel that ran nothing");
        Verify.isTrue(fresh.bootstrapRuns() == 0,
                "terminate on a kernel that ran nothing started the bootstrap");
    }

    private static void handleUnitEndsOncePerRun(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        KernelScene scene = sceneWithFailing();
        String outer = KernelNames.exactName() + ".outer";
        String inner = KernelNames.aliasName();
        scene.command(outer, KernelCommands.handleNested(scene));
        // The nested handle runs a command that succeeds, so a kernel that ends a nested unit
        // reaches its end step and is seen.
        scene.command(inner, KernelCommands.returnStatus(0));
        ConsoleKernel kernel = scene.start(factory);
        for (int run = 1; run <= 2; run++) {
            List<String> ran = KernelExpect.tokens(KernelNames.exactName());
            Verify.isTrue(KernelExpect.handle(kernel, ran).status() == KernelExpect.FAILURE_STATUS,
                    "handle did not return status 1 for a failing command");
            kernel.terminate(ran, KernelExpect.FAILURE_STATUS);
            expectEndCalls(scene, run, "one handle unit and one terminate");
            KernelScene.EndCall last = scene.endCalls().get(run - 1);
            Verify.isTrue(last.arguments().equals(ran),
                    "the end step did not get the arguments of its handle unit");
            Verify.isTrue(last.status() == KernelExpect.FAILURE_STATUS,
                    "the end step did not get status 1 from a failed handle unit");
        }
        List<String> nested = KernelExpect.tokens(outer);
        nested.add(inner);
        KernelExpect.handle(kernel, nested);
        kernel.terminate(nested, KernelExpect.FAILURE_STATUS);
        expectEndCalls(scene, 3, "a handle unit that ran a nested handle");
    }

    private static void neverAfterCall(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        KernelScene scene = new KernelScene();
        String name = KernelNames.exactName();
        ConsoleKernel kernel = scene
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name)
                .start(factory);
        KernelExpect.Run ran = KernelExpect.call(
                kernel, KernelNames.fresh(name), Collections.<String>emptyList());
        KernelExpect.exactLine(ran.text(), OUTPUT_LINE);
        Verify.isTrue(ran.status() == BODY_STATUS,
                "call did not return the status of the command");
        kernel.terminate(KernelExpect.tokens(name), BODY_STATUS);
        expectEndCalls(scene, 0, "terminate after call alone");
    }

    private static void endStepExceptionStaysInside(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        KernelScene scene = sceneWithKnown();
        int[] runs = new int[1];
        scene.onEnd((arguments, status) -> {
            runs[0]++;
            if (runs[0] == 1) {
                throw new KernelFaults.PlainFault(KernelNames.secretMarker());
            }
        });
        ConsoleKernel kernel = scene.start(factory);
        List<String> first = runUnit(kernel);
        try {
            kernel.terminate(first, BODY_STATUS);
        } catch (RuntimeException escaped) {
            throw new AssertionError(
                    "terminate threw an Exception from the end step", Verify.valueFree(escaped));
        }
        expectEndCalls(scene, 1, "a unit whose end step threw");
        List<String> second = runUnit(kernel);
        try {
            kernel.terminate(second, BODY_STATUS);
        } catch (RuntimeException escaped) {
            throw new AssertionError(
                    "terminate threw after an earlier end step failure",
                    Verify.valueFree(escaped));
        }
        expectEndCalls(scene, 2, "the unit after an end step that threw");
        Verify.isTrue(scene.endCalls().get(1).arguments().equals(second),
                "the end step after a failure did not get the arguments of its own unit");
    }

    private static void endStepErrorPropagates(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Error fault = new KernelFaults.KitError(KernelNames.secretMarker());
        KernelScene scene = sceneWithKnown();
        scene.onEnd((arguments, status) -> {
            throw fault;
        });
        ConsoleKernel kernel = scene.start(factory);
        List<String> ran = runUnit(kernel);
        Verify.expectSame(fault, () -> kernel.terminate(ran, BODY_STATUS));
    }

    /** One known command under a name built at run time, made the default. */
    private static KernelScene sceneWithKnown() {
        String name = KernelNames.exactName();
        return new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
    }

    /** Runs one handle unit of the known command, proves its exact line, returns its tokens. */
    private static List<String> runUnit(ConsoleKernel kernel) {
        List<String> ran = KernelExpect.tokens(KernelNames.fresh(KernelNames.exactName()));
        KernelExpect.Run run = KernelExpect.handle(kernel, ran);
        KernelExpect.exactLine(run.text(), OUTPUT_LINE);
        Verify.isTrue(run.status() == BODY_STATUS,
                "handle did not return the status of the known command");
        return ran;
    }

    /** One failing command under a name built at run time, made the default. */
    private static KernelScene sceneWithFailing() {
        String name = KernelNames.exactName();
        return new KernelScene()
                .command(name, KernelCommands.throwing(
                        new KernelFaults.PlainFault(KernelNames.secretMarker())))
                .defaultTo(name);
    }

    private static void expectEndCalls(KernelScene scene, int expected, String when) {
        Verify.isTrue(scene.endCalls().size() == expected,
                "the end step did not run the expected number of times after " + when);
    }
}

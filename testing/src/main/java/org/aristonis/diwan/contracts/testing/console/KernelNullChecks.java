// --- about start ---
// desc: The checks of the null inputs of a console kernel: a null command, list, list element,
// output writer or errors writer is refused with a NullPointerException by call and by handle,
// and the refusal comes before the bootstrap step, the end step, any command and any output.
// outline: KernelNullChecks, of, callRejectsNull, handleRejectsNull, nullRefusedBeforeAnyWork,
// Rig, Attempt, callAttempts, handleAttempts, withNull
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the null inputs of a kernel: the command name, the argument list, an element of
 * the list, the output writer and the errors writer, each given to {@code call} and to
 * {@code handle}; a null output is also given to the one-writer forms.
 *
 * <p>Check names have the shape {@code kernel.nulls.<rule>} and never change once shipped. Every
 * check builds its own scenes and its own kernels from the factory. The first rule needs only the
 * exception type; the last rule needs the refusal to come before any work.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelNullChecks {

    private static final int BODY_STATUS = 5;
    private static final String BODY_LINE = "the command ran";

    private KernelNullChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.nulls.callRejectsNull",
                () -> callRejectsNull(factory)));
        checks.add(new ContractCheck("kernel.nulls.handleRejectsNull",
                () -> handleRejectsNull(factory)));
        checks.add(new ContractCheck("kernel.nulls.nullRefusedBeforeAnyWork",
                () -> nullRefusedBeforeAnyWork(factory)));
        return checks;
    }

    /** One scene, its kernel, the writers the kernel is given and the commands that ran. */
    private static final class Rig {

        private final String name = KernelNames.exactName();
        private final List<String> ran = new ArrayList<>();
        private final StringWriter sink = new StringWriter();
        private final PrintWriter output = new PrintWriter(sink);
        private final StringWriter errorSink = new StringWriter();
        private final PrintWriter errors = new PrintWriter(errorSink);
        private final KernelScene scene;
        private final ConsoleKernel kernel;

        Rig(Function<KernelFixture, ? extends ConsoleKernel> factory) {
            this.scene = new KernelScene()
                    .command(name, (arguments, writer, errorWriter) -> {
                        ran.add(name);
                        writer.println(BODY_LINE);
                        return BODY_STATUS;
                    })
                    .defaultTo(name);
            this.kernel = scene.start(factory);
        }
    }

    /** One call of a kernel with a null in it. */
    private interface Attempt {
        void run(ConsoleKernel kernel, PrintWriter output, PrintWriter errors);
    }

    private static void callRejectsNull(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Rig positive = new Rig(factory);
        KernelExpect.Run run = KernelExpect.call(
                positive.kernel, positive.name, KernelExpect.freshTokens("one"));
        KernelExpect.exactLine(run.text(), BODY_LINE);
        Verify.isTrue(run.status() == BODY_STATUS,
                "call did not return the status of the command");
        String name = KernelNames.exactName();
        for (Attempt attempt : callAttempts(name)) {
            Rig rig = new Rig(factory);
            Verify.expectNpe(() -> attempt.run(rig.kernel, rig.output, rig.errors));
        }
    }

    private static void handleRejectsNull(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Rig positive = new Rig(factory);
        KernelExpect.Run run = KernelExpect.handle(
                positive.kernel,
                KernelExpect.withName(positive.name, KernelExpect.freshTokens("one")));
        KernelExpect.exactLine(run.text(), BODY_LINE);
        Verify.isTrue(run.status() == BODY_STATUS,
                "handle did not return the status of the command");
        String name = KernelNames.exactName();
        for (Attempt attempt : handleAttempts(name)) {
            Rig rig = new Rig(factory);
            Verify.expectNpe(() -> attempt.run(rig.kernel, rig.output, rig.errors));
        }
    }

    private static void nullRefusedBeforeAnyWork(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Rig positive = new Rig(factory);
        KernelExpect.Run run = KernelExpect.call(
                positive.kernel, positive.name, KernelExpect.freshTokens("one"));
        KernelExpect.exactLine(run.text(), BODY_LINE);
        Verify.isTrue(run.status() == BODY_STATUS,
                "call did not return the status of the command");
        String name = KernelNames.exactName();
        List<Attempt> attempts = callAttempts(name);
        attempts.addAll(handleAttempts(name));
        for (Attempt attempt : attempts) {
            Rig rig = new Rig(factory);
            KernelExpect.expectNpe(rig.scene, rig.output, rig.sink, rig.errors, rig.errorSink,
                    () -> attempt.run(rig.kernel, rig.output, rig.errors));
            Verify.isTrue(rig.ran.isEmpty(), "a command ran before the null was refused");
        }
    }

    private static List<Attempt> callAttempts(String name) {
        List<Attempt> attempts = new ArrayList<>();
        attempts.add((kernel, output, errors) ->
                kernel.call(null, KernelExpect.freshTokens("one"), output, errors));
        attempts.add((kernel, output, errors) -> kernel.call(name, null, output, errors));
        attempts.add((kernel, output, errors) -> kernel.call(
                name, withNull(KernelExpect.freshTokens("one")), output, errors));
        attempts.add((kernel, output, errors) ->
                kernel.call(name, KernelExpect.freshTokens("one"), null, errors));
        attempts.add((kernel, output, errors) ->
                kernel.call(name, KernelExpect.freshTokens("one"), output, null));
        attempts.add((kernel, output, errors) ->
                kernel.call(name, KernelExpect.freshTokens("one"), null));
        return attempts;
    }

    private static List<Attempt> handleAttempts(String name) {
        List<Attempt> attempts = new ArrayList<>();
        attempts.add((kernel, output, errors) -> kernel.handle(null, output, errors));
        attempts.add((kernel, output, errors) ->
                kernel.handle(withNull(new ArrayList<String>()), output, errors));
        attempts.add((kernel, output, errors) -> kernel.handle(
                withNull(KernelExpect.withName(name, KernelExpect.freshTokens("one"))),
                output, errors));
        attempts.add((kernel, output, errors) -> kernel.handle(
                KernelExpect.withName(name, KernelExpect.freshTokens("one")), null, errors));
        attempts.add((kernel, output, errors) -> kernel.handle(
                KernelExpect.withName(name, KernelExpect.freshTokens("one")), output, null));
        attempts.add((kernel, output, errors) -> kernel.handle(
                KernelExpect.withName(name, KernelExpect.freshTokens("one")), null));
        return attempts;
    }

    private static List<String> withNull(List<String> list) {
        List<String> all = new ArrayList<>(list);
        all.add(null);
        return all;
    }
}

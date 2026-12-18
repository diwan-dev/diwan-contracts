// --- about start ---
// desc: The checks of a command name the kernel does not know: call throws a DiwanException of
// kind USAGE that holds no foreign cause, and handle returns status 1 with exactly one failure
// line. Neither repeats an argument given after the unknown name, and no error code is named.
// outline: KernelUnknownChecks, of, callThrowsUsageWithoutForeignCause,
// handleReturnsOneWithOneLine, markerArguments, sceneWithKnown, expectKnownRuns
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of an unknown command name: {@code call} throws a {@link DiwanException} of kind
 * USAGE without a foreign cause, and {@code handle} returns status 1 with one failure line.
 *
 * <p>Check names have the shape {@code kernel.unknown.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The unknown name is an ordinary missing name and the secret marker follows it as an
 * argument, so a kernel that echoes the arguments is caught.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelUnknownChecks {

    private static final String OUTPUT_LINE = "the known command ran";
    private static final int BODY_STATUS = 3;
    private KernelUnknownChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.unknown.callThrowsUsageWithoutForeignCause",
                () -> callThrowsUsageWithoutForeignCause(factory)));
        checks.add(new ContractCheck("kernel.unknown.handleReturnsOneWithOneLine",
                () -> handleReturnsOneWithOneLine(factory)));
        return checks;
    }

    private static void callThrowsUsageWithoutForeignCause(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = sceneWithKnown().start(factory);
        expectKnownRuns(kernel);
        String marker = KernelNames.secretMarker();
        DiwanException usage = KernelExpect.expectUsage(
                () -> kernel.call(KernelNames.missingName(), markerArguments(marker),
                        new PrintWriter(new StringWriter())));
        KernelExpect.markerFree("the exception for an unknown command", usage, marker);
    }

    private static void handleReturnsOneWithOneLine(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = sceneWithKnown().start(factory);
        expectKnownRuns(kernel);
        String marker = KernelNames.secretMarker();
        KernelExpect.Run ran = KernelExpect.handle(
                kernel, KernelExpect.tokens(KernelNames.missingName(), marker));
        Verify.isTrue(ran.status() == KernelExpect.FAILURE_STATUS,
                "handle did not return status 1 for an unknown name");
        String text = ran.text();
        String separator = System.lineSeparator();
        Verify.isTrue(text.endsWith(separator)
                        && text.indexOf(separator) == text.length() - separator.length(),
                "handle did not write exactly one failure line for an unknown name");
        Verify.isTrue(!text.contains(OUTPUT_LINE),
                "handle ran a command body for an unknown name");
        Verify.isTrue(!text.contains(marker),
                "the failure line for an unknown name repeats an argument");
    }

    private static List<String> markerArguments(String marker) {
        List<String> arguments = new ArrayList<>();
        arguments.add(marker);
        return arguments;
    }

    /** One known command under a name built at run time, made the default. */
    private static KernelScene sceneWithKnown() {
        String name = KernelNames.exactName();
        return new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
    }

    /** The positive run first: the known name gives its exact line and status through call. */
    private static void expectKnownRuns(ConsoleKernel kernel) {
        String name = KernelNames.fresh(KernelNames.exactName());
        KernelExpect.Run ran = KernelExpect.call(kernel, name, Collections.<String>emptyList());
        KernelExpect.exactLine(ran.text(), OUTPUT_LINE);
        Verify.isTrue(ran.status() == BODY_STATUS,
                "call did not return the status of the known command");
    }
}

// --- about start ---
// desc: The checks that a console kernel keeps values out of what it writes and throws: an
// argument after the command word never appears in the output or in an error, on a failing
// command and on an unknown one, and the message of a foreign exception is never copied into the
// output, the message or the context of the error call throws.
// outline: KernelPrivacyChecks, of, failingCommandKeepsArgumentOut,
// unknownCommandKeepsArgumentOut, foreignExceptionKeepsMessageOut, thrownBy, expectTextFree,
// expectWrapperFree, sceneWith, tokens, arguments
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks that a console kernel keeps values out of its output and its errors: an argument
 * given after the command word, and the message of a foreign exception.
 *
 * <p>Check names have the shape {@code kernel.privacy.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The value that must stay out is the secret marker, passed as an argument or held as
 * the message of the thrown fault.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelPrivacyChecks {

    private static final String FAULT_TEXT = "the failing command text";
    private static final String OUTPUT_LINE = "the known command ran";
    private static final int BODY_STATUS = 3;

    private KernelPrivacyChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.privacy.failingCommandKeepsArgumentOut",
                () -> failingCommandKeepsArgumentOut(factory)));
        checks.add(new ContractCheck("kernel.privacy.unknownCommandKeepsArgumentOut",
                () -> unknownCommandKeepsArgumentOut(factory)));
        checks.add(new ContractCheck("kernel.privacy.foreignExceptionKeepsMessageOut",
                () -> foreignExceptionKeepsMessageOut(factory)));
        return checks;
    }

    private static void failingCommandKeepsArgumentOut(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        DiwanException fault = new KernelFaults.DiwanFault(FAULT_TEXT);
        ConsoleKernel kernel = sceneWith(KernelCommands.throwing(fault)).start(factory);
        List<String> tokens = tokens(KernelNames.exactName(), marker);
        KernelExpect.Run ran = KernelExpect.handle(kernel, tokens);
        KernelExpect.exactLine(ran.errorText(), fault.getMessage());
        expectTextFree(ran, marker);
        KernelExpect.markerFree("the exception call throws for a failing command",
                thrownBy(kernel, KernelNames.exactName(), marker), marker);
    }

    private static void unknownCommandKeepsArgumentOut(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        ConsoleKernel kernel = sceneWith(KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .start(factory);
        KernelExpect.Run known = KernelExpect.handle(kernel, new ArrayList<String>());
        KernelExpect.exactLine(known.text(), OUTPUT_LINE);
        List<String> tokens = tokens(KernelNames.missingName(), marker);
        expectTextFree(KernelExpect.handle(kernel, tokens), marker);
        KernelExpect.markerFree("the exception call throws for an unknown command",
                thrownBy(kernel, KernelNames.missingName(), marker), marker);
    }

    private static void foreignExceptionKeepsMessageOut(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        Exception fault = new KernelFaults.PlainFault(marker);
        ConsoleKernel kernel = sceneWith(KernelCommands.throwing(fault)).start(factory);
        List<String> tokens = tokens(KernelNames.exactName(), marker);
        KernelExpect.Run ran = KernelExpect.handle(kernel, tokens);
        KernelExpect.exactLine(ran.errorText(), fault.getClass().getName());
        expectTextFree(ran, marker);
        expectWrapperFree(thrownBy(kernel, KernelNames.exactName(), marker), marker);
    }

    /** One command under a name built at run time, made the default. */
    private static KernelScene sceneWith(KitCommand body) {
        String name = KernelNames.exactName();
        return new KernelScene().command(name, body).defaultTo(name);
    }

    /** Runs call with the marker as its only argument and returns the DiwanException thrown. */
    private static DiwanException thrownBy(ConsoleKernel kernel, String name, String marker) {
        List<String> arguments = arguments(marker);
        try {
            KernelExpect.call(kernel, KernelNames.fresh(name), arguments);
        } catch (DiwanException error) {
            return error;
        } catch (RuntimeException error) {
            throw new AssertionError(
                    "call threw an exception that is not a DiwanException",
                    Verify.valueFree(error));
        } catch (Error error) {
            throw Verify.failure("call let an Error escape: " + error.getClass().getName());
        }
        throw Verify.failure("call did not throw for a failing or unknown command");
    }

    /** Neither writer of the run may hold the marker. */
    private static void expectTextFree(KernelExpect.Run ran, String marker) {
        Verify.isTrue(!ran.text().contains(marker), "the output holds a value it must not");
        Verify.isTrue(!ran.errorText().contains(marker),
                "the error text holds a value it must not");
    }

    /**
     * The wrapper keeps the foreign exception as its cause for the caller to log, so the cause
     * is not searched; the message, the printed form, the context values and the suppressed
     * exceptions are.
     */
    private static void expectWrapperFree(DiwanException wrapped, String marker) {
        String message = wrapped.getMessage();
        Verify.isTrue(message != null && !message.contains(marker),
                "the message of the error holds a value it must not");
        for (Object value : wrapped.context().values()) {
            Verify.isTrue(!String.valueOf(value).contains(marker),
                    "a context value of the error holds a value it must not");
        }
        Verify.isTrue(!String.valueOf(wrapped).contains(marker),
                "the printed form of the error holds a value it must not");
        for (Throwable suppressed : wrapped.getSuppressed()) {
            Verify.isTrue(!String.valueOf(suppressed.getMessage()).contains(marker)
                            && !String.valueOf(suppressed).contains(marker),
                    "a suppressed exception of the error holds a value it must not");
        }
    }

    /** The command word followed by one argument. */
    private static List<String> tokens(String name, String marker) {
        List<String> tokens = new ArrayList<>();
        tokens.add(KernelNames.fresh(name));
        tokens.add(marker);
        return tokens;
    }

    private static List<String> arguments(String marker) {
        List<String> arguments = new ArrayList<>();
        arguments.add(marker);
        return arguments;
    }
}

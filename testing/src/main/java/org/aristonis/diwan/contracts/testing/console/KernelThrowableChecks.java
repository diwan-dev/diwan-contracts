// --- about start ---
// desc: The checks of how a console kernel treats an Exception from a command: handle turns it
// into status 1 and one failure line (the message of a DiwanException, only the class name of
// another Exception), call passes a DiwanException on as the same object and wraps any other
// Exception as UNKNOWN with the class name as causeType, the cause kept and no value in the
// message. An Error propagates from both as the same object, and an InterruptedException leaves
// the interrupt flag of the thread set.
// outline: KernelThrowableChecks, of, handleTurnsExceptionIntoOne, handleWritesOneFailureLine,
// messageLineBreaksAreSpaces, callKeepsDiwanExceptionSame, callWrapsOtherAsUnknown,
// errorPropagates, interruptFlagIsKept, CheckedFault, sceneWith, runHandle, runCall,
// expectContextFree, expectFlagSet
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.error.DiwanCoreErrorCode;
import org.aristonis.diwan.contracts.error.DiwanException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the Exceptions a command throws through a console kernel: {@code handle} turns
 * one into status 1 and one failure line without throwing, and {@code call} passes a
 * {@link DiwanException} on unchanged and wraps any other Exception as one with code
 * {@code UNKNOWN}. An Error propagates from both, and an InterruptedException leaves the
 * interrupt flag of the current thread set.
 *
 * <p>Check names have the shape {@code kernel.throwable.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. The text of every thrown fault is the secret marker, so a failure line or a wrapper
 * that repeats a foreign message is caught.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelThrowableChecks {

    private static final String CAUSE_TYPE_KEY = "causeType";

    private KernelThrowableChecks() {}

    /** A checked Exception, to prove the kernel also handles one a command must declare. */
    private static final class CheckedFault extends Exception {

        private static final long serialVersionUID = 1L;

        CheckedFault(String text) {
            super(text);
        }
    }

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.throwable.handleTurnsExceptionIntoOne",
                () -> handleTurnsExceptionIntoOne(factory)));
        checks.add(new ContractCheck("kernel.throwable.handleWritesOneFailureLine",
                () -> handleWritesOneFailureLine(factory)));
        checks.add(new ContractCheck("kernel.throwable.messageLineBreaksAreSpaces",
                () -> messageLineBreaksAreSpaces(factory)));
        checks.add(new ContractCheck("kernel.throwable.callKeepsDiwanExceptionSame",
                () -> callKeepsDiwanExceptionSame(factory)));
        checks.add(new ContractCheck("kernel.throwable.callWrapsOtherAsUnknown",
                () -> callWrapsOtherAsUnknown(factory)));
        checks.add(new ContractCheck("kernel.throwable.errorPropagates",
                () -> errorPropagates(factory)));
        checks.add(new ContractCheck("kernel.throwable.interruptFlagIsKept",
                () -> interruptFlagIsKept(factory)));
        return checks;
    }

    private static void handleTurnsExceptionIntoOne(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        Exception[] faults = {
            new KernelFaults.DiwanFault(marker),
            new KernelFaults.PlainFault(marker),
            new CheckedFault(marker)
        };
        ConsoleKernel kernel = sceneWith(faults).start(factory);
        for (int index = 0; index < faults.length; index++) {
            int status = runHandle(kernel, index).status();
            Verify.isTrue(status == KernelExpect.FAILURE_STATUS,
                    "handle did not return status 1 for an Exception from a command");
        }
    }

    private static void handleWritesOneFailureLine(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        DiwanException diwan = new KernelFaults.DiwanFault(marker);
        Exception[] faults = {
            diwan, new KernelFaults.PlainFault(marker), new CheckedFault(marker)
        };
        ConsoleKernel kernel = sceneWith(faults).start(factory);
        KernelExpect.exactLine(runHandle(kernel, 0).errorText(), diwan.getMessage());
        for (int index = 1; index < faults.length; index++) {
            KernelExpect.exactLine(
                    runHandle(kernel, index).errorText(), faults[index].getClass().getName());
        }
    }

    private static void messageLineBreaksAreSpaces(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        Exception[] faults = {
            new KernelFaults.DiwanFault(marker + "\r\ntwo\nthree\rfour")
        };
        String expected = new KernelFaults.DiwanFault(marker + " two three four").getMessage();
        ConsoleKernel kernel = sceneWith(faults).start(factory);
        KernelExpect.exactLine(runHandle(kernel, 0).errorText(), expected);
    }

    private static void callKeepsDiwanExceptionSame(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        DiwanException fault = new KernelFaults.DiwanFault(KernelNames.secretMarker());
        ConsoleKernel kernel = sceneWith(new Exception[] {fault}).start(factory);
        Verify.expectSame(fault, () -> runCall(kernel, 0));
    }

    private static void callWrapsOtherAsUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        Exception[] faults = {new KernelFaults.PlainFault(marker), new CheckedFault(marker)};
        ConsoleKernel kernel = sceneWith(faults).start(factory);
        for (int index = 0; index < faults.length; index++) {
            int position = index;
            DiwanException wrapped = Verify.expectCoded(DiwanException.class,
                    DiwanCoreErrorCode.UNKNOWN, () -> runCall(kernel, position));
            Verify.isTrue(faults[index].getClass().getName()
                            .equals(wrapped.context().get(CAUSE_TYPE_KEY)),
                    "the causeType of the wrapper is not the class name of the thrown Exception");
            Verify.isTrue(wrapped.getCause() == faults[index],
                    "the wrapper did not keep the thrown Exception as its cause");
            expectContextFree(wrapped, marker);
        }
    }

    private static void errorPropagates(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        Error fault = new KernelFaults.KitError(KernelNames.secretMarker());
        KernelScene scene = new KernelScene();
        scene.command(KernelExpect.commandName(0), KernelCommands.throwingError(fault));
        ConsoleKernel kernel = scene.defaultTo(KernelExpect.commandName(0)).start(factory);
        Verify.expectSame(fault, () -> runCall(kernel, 0));
        Verify.expectSame(fault, () -> runHandle(kernel, 0));
    }

    private static void interruptFlagIsKept(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String marker = KernelNames.secretMarker();
        Exception[] faults = {new InterruptedException(marker)};
        ConsoleKernel kernel = sceneWith(faults).start(factory);
        try {
            Thread.interrupted();
            int status = runHandle(kernel, 0).status();
            Verify.isTrue(status == KernelExpect.FAILURE_STATUS,
                    "handle did not return status 1 for an InterruptedException");
            expectFlagSet("handle");
            DiwanException wrapped = Verify.expectCoded(DiwanException.class,
                    DiwanCoreErrorCode.UNKNOWN, () -> runCall(kernel, 0));
            Verify.isTrue(wrapped.getCause() == faults[0],
                    "call did not keep the InterruptedException as the cause");
            expectFlagSet("call");
        } finally {
            Thread.interrupted();
        }
    }

    /** Reads and clears the flag, so a run that did not set it fails and none leaks on. */
    private static void expectFlagSet(String entry) {
        Verify.isTrue(Thread.interrupted(),
                entry + " did not set the interrupt flag after an InterruptedException");
    }

    /** The wrapper may carry the cause, but its message and context never repeat the value. */
    private static void expectContextFree(DiwanException wrapped, String marker) {
        String message = wrapped.getMessage();
        Verify.isTrue(message != null && !message.contains(marker),
                "the message of the wrapper carries a value it must not");
        for (Object value : wrapped.context().values()) {
            Verify.isTrue(!String.valueOf(value).contains(marker),
                    "a context value of the wrapper carries a value it must not");
        }
    }

    /** Registers one throwing command per fault, named by its position, first as the default. */
    private static KernelScene sceneWith(Exception[] faults) {
        KernelScene scene = new KernelScene();
        for (int index = 0; index < faults.length; index++) {
            scene.command(KernelExpect.commandName(index), KernelCommands.throwing(faults[index]));
        }
        return scene.defaultTo(KernelExpect.commandName(0));
    }

    /** Runs handle for the command at the index; an Exception escaping handle fails the check. */
    private static KernelExpect.Run runHandle(ConsoleKernel kernel, int index) {
        List<String> tokens = new ArrayList<>();
        tokens.add(KernelNames.fresh(KernelExpect.commandName(index)));
        try {
            return KernelExpect.handle(kernel, tokens);
        } catch (RuntimeException escaped) {
            throw new AssertionError(
                    "handle threw instead of returning a status", Verify.valueFree(escaped));
        } catch (KernelFaults.KitError | AssertionError expected) {
            // The kit's own Error is the one errorPropagates waits for.
            throw expected;
        } catch (Error escaped) {
            throw Verify.failure(
                    "handle let an Error escape: " + escaped.getClass().getName());
        }
    }

    private static void runCall(ConsoleKernel kernel, int index) {
        PrintWriter output = new PrintWriter(new StringWriter());
        kernel.call(KernelNames.fresh(KernelExpect.commandName(index)),
                Collections.<String>emptyList(), output, output);
    }
}

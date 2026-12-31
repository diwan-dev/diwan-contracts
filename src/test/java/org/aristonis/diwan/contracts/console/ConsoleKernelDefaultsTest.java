// --- about start ---
// desc: Tests the ConsoleKernel depth constant and its default methods: maxCallDepth and the
// one-writer forms of handle and call.
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConsoleKernelDefaultsTest {

    private static final int EXPECTED_DEFAULT_DEPTH = 16;
    private static final int OVERRIDDEN_DEPTH = 3;
    private static final int RUN_STATUS = 7;

    private static class StubKernel implements ConsoleKernel {

        private int abstractCalls;

        int abstractCalls() {
            return abstractCalls;
        }

        @Override
        public void bootstrap() {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }

        @Override
        public int handle(List<String> arguments, PrintWriter output, PrintWriter errors) {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }

        @Override
        public int call(
                String command, List<String> arguments, PrintWriter output, PrintWriter errors) {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }

        @Override
        public List<String> commandNames() {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }

        @Override
        public void terminate(List<String> arguments, int status) {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }
    }

    private static class DepthThreeKernel extends StubKernel {

        @Override
        public int maxCallDepth() {
            return OVERRIDDEN_DEPTH;
        }
    }

    /** Records what the two-writer forms receive and returns a fixed status. */
    private static final class RecordingKernel extends StubKernel {

        private String command;
        private List<String> arguments;
        private PrintWriter output;
        private PrintWriter errors;

        @Override
        public int handle(List<String> given, PrintWriter out, PrintWriter err) {
            arguments = given;
            output = out;
            errors = err;
            return RUN_STATUS;
        }

        @Override
        public int call(String name, List<String> given, PrintWriter out, PrintWriter err) {
            command = name;
            return handle(given, out, err);
        }
    }

    @Test
    void oneWriterHandlePassesItsWriterAsBothAndReturnsTheStatus() {
        // Arrange
        RecordingKernel kernel = new RecordingKernel();
        List<String> arguments = List.of("name", "argument");
        PrintWriter writer = new PrintWriter(new StringWriter());

        // Act
        int status = kernel.handle(arguments, writer);

        // Assert
        assertSame(arguments, kernel.arguments);
        assertSame(writer, kernel.output);
        assertSame(writer, kernel.errors);
        assertEquals(RUN_STATUS, status);
    }

    @Test
    void oneWriterCallPassesItsWriterAsBothAndReturnsTheStatus() {
        // Arrange
        RecordingKernel kernel = new RecordingKernel();
        String command = "name";
        List<String> arguments = List.of("argument");
        PrintWriter writer = new PrintWriter(new StringWriter());

        // Act
        int status = kernel.call(command, arguments, writer);

        // Assert
        assertSame(command, kernel.command);
        assertSame(arguments, kernel.arguments);
        assertSame(writer, kernel.output);
        assertSame(writer, kernel.errors);
        assertEquals(RUN_STATUS, status);
    }

    @Test
    void defaultMaxCallDepthIsSixteen() {
        // Arrange
        int expected = EXPECTED_DEFAULT_DEPTH;

        // Act
        int actual = ConsoleKernel.DEFAULT_MAX_CALL_DEPTH;

        // Assert
        assertEquals(expected, actual);
    }

    @Test
    void maxCallDepthReturnsTheDefaultConstantWhenNotOverridden() {
        // Arrange
        ConsoleKernel kernel = new StubKernel();

        // Act
        int depth = kernel.maxCallDepth();

        // Assert
        assertEquals(ConsoleKernel.DEFAULT_MAX_CALL_DEPTH, depth);
    }

    @Test
    void anImplementationMayOverrideMaxCallDepth() {
        // Arrange
        ConsoleKernel kernel = new DepthThreeKernel();

        // Act
        int depth = kernel.maxCallDepth();

        // Assert
        assertEquals(OVERRIDDEN_DEPTH, depth);
    }

    @Test
    void maxCallDepthCallsNoOtherKernelMethod() {
        // Arrange
        StubKernel kernel = new StubKernel();

        // Act
        int depth = kernel.maxCallDepth();

        // Assert
        assertEquals(ConsoleKernel.DEFAULT_MAX_CALL_DEPTH, depth);
        assertEquals(0, kernel.abstractCalls());
    }
}

// --- about start ---
// desc: Tests the ConsoleKernel depth constant and the default maxCallDepth method.
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.PrintWriter;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConsoleKernelDefaultsTest {

    private static final int EXPECTED_DEFAULT_DEPTH = 16;
    private static final int OVERRIDDEN_DEPTH = 3;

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
        public int handle(List<String> arguments, PrintWriter output) {
            abstractCalls++;
            throw new UnsupportedOperationException();
        }

        @Override
        public int call(String command, List<String> arguments, PrintWriter output) {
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

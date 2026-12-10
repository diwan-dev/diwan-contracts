// --- about start ---
// desc: Tests rootCause and originalMessage, including cause chains with cycles.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DiwanExceptionCauseTest {

    private static final Duration CYCLE_TIMEOUT = Duration.ofSeconds(1);

    private static TestPackageException exceptionWith(Throwable cause) {
        return new TestPackageException(TestErrorCode.PLAIN, "msg", new HashMap<>(), cause);
    }

    @Test
    void exceptionWithoutCauseHasNoRootCauseOrOriginalMessage() {
        // Arrange
        TestPackageException exception = new TestPackageException(TestErrorCode.PLAIN, "msg", new HashMap<>());

        // Act
        Optional<Throwable> root = exception.rootCause();
        Optional<String> original = exception.originalMessage();

        // Assert
        assertTrue(root.isEmpty());
        assertTrue(original.isEmpty());
    }

    @Test
    void rootCauseIsTheEndOfTheCauseChain() {
        // Arrange
        RuntimeException last = new RuntimeException("deepest");
        RuntimeException middle = new RuntimeException("middle", last);
        TestPackageException exception = exceptionWith(middle);

        // Act
        Optional<Throwable> root = exception.rootCause();
        Optional<String> original = exception.originalMessage();

        // Assert
        assertTrue(root.isPresent());
        assertSame(last, root.get());
        assertEquals(Optional.of("deepest"), original);
    }

    @Test
    void rootCauseWithNullMessageGivesEmptyOriginalMessage() {
        // Arrange
        RuntimeException last = new RuntimeException((String) null);
        TestPackageException exception = exceptionWith(last);

        // Act
        Optional<Throwable> root = exception.rootCause();
        Optional<String> original = exception.originalMessage();

        // Assert
        assertSame(last, root.get());
        assertTrue(original.isEmpty());
    }

    @Test
    void cycleBetweenCausesStopsAtTheLastNewThrowable() {
        // Arrange
        RuntimeException b = new RuntimeException("b");
        RuntimeException c = new RuntimeException("c");
        b.initCause(c);
        c.initCause(b);
        TestPackageException exception = exceptionWith(b);

        // Act
        Optional<Throwable> root =
                assertTimeoutPreemptively(CYCLE_TIMEOUT, exception::rootCause);

        // Assert
        assertSame(c, root.get());
    }

    @Test
    void cycleBackToTheExceptionItselfStopsAtTheCauseBeforeIt() {
        // Arrange
        RuntimeException b = new RuntimeException("b");
        TestPackageException exception = exceptionWith(b);
        b.initCause(exception);

        // Act
        Optional<Throwable> root =
                assertTimeoutPreemptively(CYCLE_TIMEOUT, exception::rootCause);

        // Assert
        assertSame(b, root.get());
    }
}

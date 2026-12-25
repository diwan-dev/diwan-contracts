// --- about start ---
// desc: Tests ConcurrentRun.onLargeStack: the body runs on its own named thread, what it throws
// arrives as the same object, and the JSON depth checks do not depend on the caller's stack.
// outline: LargeStackTest, runWithSmallStack
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.support.JsonEncoderContract;
import org.aristonis.diwan.contracts.testing.support.ReferenceJsonEncoder;
import org.junit.jupiter.api.Test;

class LargeStackTest {

    private static final String THREAD_NAME = "large-stack-test";

    /** Far too small for the re-entrant depth checks, enough to start and join a thread. */
    private static final long SMALL_STACK_BYTES = 256L * 1024;

    private static Throwable runWithSmallStack(Runnable body) throws InterruptedException {
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread runner = new Thread(null, () -> {
            try {
                body.run();
            } catch (Throwable failure) {
                thrown.set(failure);
            }
        }, "small-stack", SMALL_STACK_BYTES);
        runner.start();
        runner.join();
        return thrown.get();
    }

    @Test
    void theBodyRunsOnItsOwnNamedThread() {
        // Arrange
        AtomicReference<String> ranOn = new AtomicReference<>();

        // Act
        ConcurrentRun.onLargeStack(
                () -> ranOn.set(Thread.currentThread().getName()), THREAD_NAME);

        // Assert
        assertEquals(THREAD_NAME, ranOn.get());
    }

    @Test
    void anErrorOfTheBodyArrivesAsTheSameObject() {
        // Arrange
        AssertionError failure = new AssertionError("the rule is broken");

        // Act
        AssertionError caught = assertThrows(AssertionError.class,
                () -> ConcurrentRun.onLargeStack(() -> {
                    throw failure;
                }, THREAD_NAME));

        // Assert
        assertSame(failure, caught);
    }

    @Test
    void aRuntimeExceptionOfTheBodyArrivesAsTheSameObject() {
        // Arrange
        IllegalStateException failure = new IllegalStateException("the body failed");

        // Act
        IllegalStateException caught = assertThrows(IllegalStateException.class,
                () -> ConcurrentRun.onLargeStack(() -> {
                    throw failure;
                }, THREAD_NAME));

        // Assert
        assertSame(failure, caught);
    }

    @Test
    void jsonDepthChecksDoNotDependOnTheStackOfTheCaller() throws InterruptedException {
        // Arrange
        List<ContractCheck> depth = new JsonEncoderContract(ReferenceJsonEncoder::new)
                .checks().stream()
                .filter(check -> check.name().startsWith("encoder.depth."))
                .collect(Collectors.toList());

        // Act
        Throwable thrown = runWithSmallStack(() -> depth.forEach(ContractCheck::run));

        // Assert
        assertFalse(depth.isEmpty(), "no depth check is listed");
        assertNull(thrown, "a depth check overflowed the stack of the caller");
    }
}

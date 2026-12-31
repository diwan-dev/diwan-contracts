// --- about start ---
// desc: Tests of the thrown-value probe of Verify: it returns what an action throws, including
// an Error, and null when the action returns.
// outline: VerifyTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tests of {@link Verify#thrownBy(Runnable)}. */
final class VerifyTest {

    @Test
    void thrownByReturnsTheRuntimeExceptionTheActionThrows() {
        IllegalStateException thrown = new IllegalStateException("boom");

        Throwable result = Verify.thrownBy(() -> {
            throw thrown;
        });

        assertSame(thrown, result);
    }

    @Test
    void thrownByReturnsAnErrorInsteadOfLettingItEscape() {
        AssertionError thrown = new AssertionError("broken");

        Throwable result = Verify.thrownBy(() -> {
            throw thrown;
        });

        assertSame(thrown, result);
    }

    @Test
    void thrownByReturnsNullWhenTheActionReturnsNormally() {
        Throwable result = Verify.thrownBy(() -> { });

        assertNull(result);
    }

    @Test
    void thrownByRefusesNullAction() {
        assertThrows(NullPointerException.class, () -> Verify.thrownBy(null));
    }
}

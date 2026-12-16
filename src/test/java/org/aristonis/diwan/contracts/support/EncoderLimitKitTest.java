// --- about start ---
// desc: Proves the encoder kit follows the limit an encoder reports: an encoder with a raised
// limit, a lowered limit and the default limit each pass every check except the locale check.
// outline: EncoderLimitKitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.JsonEncoderContract;
import org.junit.jupiter.api.Test;

/**
 * Runs the encoder kit against reference encoders with different depth limits.
 */
class EncoderLimitKitTest {

    private static final int RAISED_LIMIT = 600;
    private static final int LOWERED_LIMIT = 8;

    private static void runKit(Supplier<ReferenceJsonEncoder> factory) {
        new JsonEncoderContract(factory).verifyAll();
    }

    @Test
    void encoderWithTheDefaultLimitPassesTheKit() {
        // Arrange
        Supplier<ReferenceJsonEncoder> factory = ReferenceJsonEncoder::new;

        // Act and Assert
        assertEquals(JsonEncoder.DEFAULT_MAX_DEPTH, factory.get().maxDepth());
        assertDoesNotThrow(() -> runKit(factory));
    }

    @Test
    void encoderWithARaisedLimitPassesTheKit() {
        // Arrange
        Supplier<ReferenceJsonEncoder> factory = () -> new ReferenceJsonEncoder(RAISED_LIMIT);

        // Act and Assert
        assertEquals(RAISED_LIMIT, factory.get().maxDepth());
        assertDoesNotThrow(() -> runKit(factory));
    }

    @Test
    void encoderWithALoweredLimitPassesTheKit() {
        // Arrange
        Supplier<ReferenceJsonEncoder> factory = () -> new ReferenceJsonEncoder(LOWERED_LIMIT);

        // Act and Assert
        assertEquals(LOWERED_LIMIT, factory.get().maxDepth());
        assertDoesNotThrow(() -> runKit(factory));
    }
}

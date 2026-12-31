// --- about start ---
// desc: Tests that the core and contracts error codes match the shipped code file through the pin
// kit.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import org.aristonis.diwan.contracts.testing.error.ErrorCodePin;
import org.junit.jupiter.api.Test;

class ShippedCodesPinTest {

    @Test
    void enumsMatchTheShippedFile() {
        new ErrorCodePin(
                () -> ShippedCodesPinTest.class.getResourceAsStream("shipped-codes.txt"),
                "shipped-codes.txt",
                DiwanCoreErrorCode.class,
                DiwanContractsErrorCode.class)
                .verifyAll();
    }
}

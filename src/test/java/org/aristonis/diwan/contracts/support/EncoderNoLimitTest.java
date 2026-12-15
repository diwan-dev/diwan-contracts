// --- about start ---
// desc: Proves the encoder kit reports an encoder with no depth limit as a named failure: the
// stack overflow on a map that holds itself becomes an AssertionError that says no depth limit.
// outline: EncoderNoLimitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.JsonEncoderContract;
import org.junit.jupiter.api.Test;

/**
 * Runs the depth checks against an encoder that never refuses a level.
 */
class EncoderNoLimitTest {

    private static final String SELF_MAP_CHECK = "encoder.depth.selfMap";
    private static final String SELF_ARRAYABLE_CHECK = "encoder.depth.selfArrayable";

    private static AssertionError failureOf(String checkName) {
        ContractCheck check = new JsonEncoderContract(NoDepthLimit::new).checks().stream()
                .filter(candidate -> checkName.equals(candidate.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check named " + checkName));
        return assertThrows(AssertionError.class, check::run);
    }

    @Test
    void encoderWithoutDepthLimitFailsTheSelfMapCheckWithANamedFailure() {
        // Act
        AssertionError failure = failureOf(SELF_MAP_CHECK);

        // Assert
        assertTrue(failure.getMessage().contains("no depth limit"), failure.getMessage());
    }

    @Test
    void encoderWithoutDepthLimitFailsTheSelfArrayableCheckWithANamedFailure() {
        // Act
        AssertionError failure = failureOf(SELF_ARRAYABLE_CHECK);

        // Assert
        assertTrue(failure.getMessage().contains("no depth limit"), failure.getMessage());
    }

    /** Never refuses a level, so a value that holds itself recurses until the stack is gone. */
    private static class NoDepthLimit extends ReferenceJsonEncoder {

        @Override
        protected void depthEnter() {
            // no limit: every level is accepted and nothing is counted
        }
    }
}

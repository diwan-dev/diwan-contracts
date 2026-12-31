// --- about start ---
// desc: Tests the failure, depth, safety, thread and null-result rules of the JSON encoder kit
// that are not one-broken-encoder rows: the reference encoder passes every check, a shared depth
// counter fails the per-thread check, and the safety failures never print the value.
// outline: EncoderBrokenFailureKitTest, referenceEncoderPassesEveryCheck,
// sharedDepthCounterFailsTheDepthIsPerThreadCheck, safetyFailureTextNeverPrintsTheMarker
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

/**
 * Runs the whole encoder kit, locale check included, so the class holds the locale lock.
 */
@ResourceLock(Resources.LOCALE)
class EncoderBrokenFailureKitTest {

    private static final String MARKER = "secret-value-42";
    private static final String SAFETY_PREFIX = "encoder.safety.";
    private static final int SAFETY_CHECK_COUNT = 5;
    private static final Set<String> SHARED_DEPTH_MAY_FAIL = Set.of(
            BrokenEncoderFailure.DEPTH_IS_PER_THREAD, "encoder.thread.failuresAcrossThreads");

    @Test
    void referenceEncoderPassesEveryCheck() {
        // Arrange
        List<ContractCheck> checks = new JsonEncoderContract(ReferenceJsonEncoder::new).checks();

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    /**
     * The counter shared by every thread is refused by the depth-per-thread check. Other threads
     * writing a too deep list at the same moment can also make the failures check fail, which
     * depends on timing, so that one name is allowed but not required.
     */
    @Test
    void sharedDepthCounterFailsTheDepthIsPerThreadCheck() {
        // Arrange
        List<ContractCheck> checks = new JsonEncoderContract(
                BrokenEncoderFailure.SharesDepthAcrossThreads::new).checks();

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(BrokenEncoderFailure.DEPTH_IS_PER_THREAD), failed.toString());
        assertTrue(failed.size() <= 1 || failed.equals(SHARED_DEPTH_MAY_FAIL), failed.toString());
    }

    @Test
    void safetyFailureTextNeverPrintsTheMarker() {
        // Arrange
        List<ContractCheck> checks = new JsonEncoderContract(
                BrokenEncoderFailure.CopiesCauseMessage::new).checks();
        int seen = 0;

        // Act and Assert
        for (ContractCheck check : checks) {
            if (!check.name().startsWith(SAFETY_PREFIX)) {
                continue;
            }
            seen++;
            AssertionError failure = assertThrows(AssertionError.class, check::run);
            KitFailureTrace.assertNoValue(failure, MARKER);
        }
        assertEquals(SAFETY_CHECK_COUNT, seen);
    }
}

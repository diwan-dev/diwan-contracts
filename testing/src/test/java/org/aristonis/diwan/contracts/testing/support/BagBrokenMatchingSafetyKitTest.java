// --- about start ---
// desc: Tests that the matching, read, copy, null and safety checks of the message bag kit keep
// their shipped count, that a correct bag passes them, and that a throwing bag leaks no value.
// outline: BagBrokenMatchingSafetyKitTest, ownGroupsHoldTheShippedCheckCount,
// correctBagPassesEveryOwnCheck, throwingBagLeavesNoMarkerValueInTheTrace
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;

class BagBrokenMatchingSafetyKitTest {

    private static final int OWN_CHECK_COUNT = 26;

    private static List<ContractCheck> ownChecks(Supplier<? extends MessageBag> factory) {
        return new MessageBagContract(factory).checks().stream()
                .filter(check -> BrokenBagMatchingSafety.PREFIXES.stream()
                        .anyMatch(check.name()::startsWith))
                .collect(Collectors.toList());
    }

    private static Set<String> failedOwn(Supplier<? extends MessageBag> factory) {
        return KitCheckNames.failedNames(ownChecks(factory));
    }

    @Test
    void ownGroupsHoldTheShippedCheckCount() {
        // Act
        List<ContractCheck> checks = ownChecks(InMemoryMessageBag::new);

        // Assert
        assertEquals(OWN_CHECK_COUNT, checks.size());
    }

    @Test
    void correctBagPassesEveryOwnCheck() {
        // Act
        Set<String> failed = failedOwn(InMemoryMessageBag::new);

        // Assert
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    @Test
    void throwingBagLeavesNoMarkerValueInTheTrace() {
        // Arrange
        MessageBagContract kit =
                new MessageBagContract(BrokenBagMatchingSafety.ThrowsWithMarker::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        KitFailureTrace.assertNoValue(failure, BrokenBagMatchingSafety.SECRET);
    }
}

// --- about start ---
// desc: Tests the message bag kit: a correct bag passes, and the check names, order and failure
// text are fixed.
// outline: MessageBagKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;

class MessageBagKitTest {

    private static final String SECRET = "secret-value-42";
    private static final int CHECK_COUNT = 52;

    private static List<ContractCheck> checksWithPrefix(String prefix) {
        return new MessageBagContract(InMemoryMessageBag::new).checks().stream()
                .filter(check -> check.name().startsWith(prefix))
                .collect(Collectors.toList());
    }

    private static void assertPrefixPasses(String prefix) {
        // Arrange
        List<ContractCheck> checks = checksWithPrefix(prefix);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertFalse(checks.isEmpty());
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    @Test
    void correctBagPassesVerifyAll() {
        // Arrange
        MessageBagContract kit = new MessageBagContract(InMemoryMessageBag::new);

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void checksAreUnmodifiable() {
        // Arrange
        List<ContractCheck> checks = new MessageBagContract(InMemoryMessageBag::new).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void checksHaveTheShippedCount() {
        // Act
        List<ContractCheck> checks = new MessageBagContract(InMemoryMessageBag::new).checks();

        // Assert
        assertEquals(CHECK_COUNT, checks.size());
    }

    @Test
    void checkNamesAreUniqueAndStartWithBag() {
        // Act
        List<String> names = checksWithPrefix("").stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(names.size(), new HashSet<>(names).size());
        assertTrue(names.stream().allMatch(name -> name.startsWith("bag.")));
    }

    @Test
    void checkGroupsComeInTheFixedOrder() {
        // Arrange
        List<String> expected = Arrays.asList("add", "merge", "has", "first", "get", "read",
                "matching", "copy", "null", "safety");

        // Act
        List<String> groups = new ArrayList<>();
        for (ContractCheck check : checksWithPrefix("")) {
            String group = check.name().split("\\.")[1];
            if (groups.isEmpty() || !groups.get(groups.size() - 1).equals(group)) {
                groups.add(group);
            }
        }

        // Assert
        assertEquals(expected, groups);
    }

    @Test
    void addChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.add.");
    }

    @Test
    void mergeChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.merge.");
    }

    @Test
    void hasChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.has.");
    }

    @Test
    void firstChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.first.");
    }

    @Test
    void getChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.get.");
    }

    @Test
    void matchingChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.matching.");
    }

    @Test
    void readChecksPassOnCorrectBag() {
        assertPrefixPasses("bag.read.");
    }

    @Test
    void bagKeepingDuplicatesFailsTheAddRuleByName() {
        // Arrange
        MessageBagContract kit = new MessageBagContract(KeepsDuplicates::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains("bag.add.skipsSameMessageUnderKey"));
    }

    @Test
    void failureOfBrokenBagCarriesNoMarkerValue() {
        // Arrange
        MessageBagContract kit = new MessageBagContract(ThrowsWithMarker::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    @Test
    void factoryReturningNullFailsEveryCheckWithoutNullPointer() {
        // Arrange
        MessageBagContract kit = new MessageBagContract(() -> null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        assertEquals(CHECK_COUNT, failed.size());
    }

    private static class KeepsDuplicates extends InMemoryMessageBag {
        private final Map<String, List<String>> all = new LinkedHashMap<>();

        @Override
        public MessageBag add(String key, String message) {
            super.add(key, message);
            all.computeIfAbsent(key, k -> new ArrayList<>()).add(message);
            return this;
        }

        @Override
        public List<String> get(String key) {
            List<String> list = all.get(key);
            return list == null ? super.get(key) : Collections.unmodifiableList(list);
        }
    }

    private static class ThrowsWithMarker extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            throw new IllegalStateException(SECRET);
        }
    }
}

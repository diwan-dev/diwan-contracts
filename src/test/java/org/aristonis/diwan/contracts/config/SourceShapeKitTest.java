// --- about start ---
// desc: Tests the shape check of the source kit against a correct source and one that hides a
// value.
// outline: SourceShapeKitTest, DropsValueOfBranch
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class SourceShapeKitTest {

    private static final String PREFIX = "source.shape.";
    private static final String VALUE_AND_CHILDREN = PREFIX + "valueAndChildren";

    /** A source whose read returns empty for a key that has keys below it. */
    private static final class DropsValueOfBranch extends InMemoryConfigSource {
        DropsValueOfBranch(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return keys(key).isEmpty() ? super.get(key) : Optional.empty();
        }
    }

    private static List<ContractCheck> shapeChecks(List<ContractCheck> all) {
        return all.stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    private static List<ContractCheck> sourceChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return shapeChecks(new ConfigSourceContract(factory).checks());
    }

    @Test
    void correctSourcePassesTheShapeCheck() {
        // Arrange
        List<ContractCheck> checks = sourceChecks(InMemoryConfigSource::new);

        // Act and Assert
        assertEquals(1, checks.size());
        assertEquals(VALUE_AND_CHILDREN, checks.get(0).name());
        checks.forEach(ContractCheck::run);
    }

    @Test
    void sourceThatDropsTheValueOfAKeyWithChildrenFailsTheShapeCheck() {
        // Arrange
        List<ContractCheck> checks = sourceChecks(DropsValueOfBranch::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(Collections.singleton(VALUE_AND_CHILDREN), failed);
        assertTrue(checks.stream().anyMatch(check -> failed.contains(check.name())));
    }

    @Test
    void repositoryKitHasNoShapeCheck() {
        // Act
        List<ContractCheck> checks = shapeChecks(
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks());

        // Assert
        assertTrue(checks.isEmpty());
    }
}

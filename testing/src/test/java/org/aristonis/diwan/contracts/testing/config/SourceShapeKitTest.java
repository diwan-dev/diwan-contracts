// --- about start ---
// desc: Tests the shape checks of the source kit against a correct source and its absence from
// the repository kit; the broken source is a row in BrokenSourceShape.
// outline: SourceShapeKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class SourceShapeKitTest {

    private static final String PREFIX = "source.shape.";
    private static final String VALUE_AND_CHILDREN = PREFIX + "valueAndChildren";
    private static final String SNAPSHOT_KEEPS_PARENT_VALUE = PREFIX + "snapshotKeepsParentValue";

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
    void correctSourcePassesBothShapeChecks() {
        // Arrange
        List<ContractCheck> checks = sourceChecks(InMemoryConfigSource::new);

        // Act and Assert
        assertEquals(2, checks.size());
        assertEquals(VALUE_AND_CHILDREN, checks.get(0).name());
        assertEquals(SNAPSHOT_KEEPS_PARENT_VALUE, checks.get(1).name());
        checks.forEach(ContractCheck::run);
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

// --- about start ---
// desc: Tests the kit core through ConfigRepositoryContract: factory, check list and the source
// adapter.
// outline: ConfigRepositoryKitCoreTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeysClashException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;

class ConfigRepositoryKitCoreTest {

    private static final String SOURCE_PREFIX = "source.";

    /** A repository that records how the kit fills and uses it. */
    private static final class RecordingRepository extends InMemoryConfigRepository {

        private final List<Map<String, ?>> setAllCalls = new ArrayList<>();
        private int otherWrites;

        @Override
        public void setAll(Map<String, ?> values) {
            setAllCalls.add(new LinkedHashMap<>(values));
            super.setAll(values);
        }

        @Override
        public void set(String key, Object value) {
            otherWrites++;
            super.set(key, value);
        }

        @Override
        public void prepend(String key, Object value) {
            otherWrites++;
            super.prepend(key, value);
        }

        @Override
        public void push(String key, Object value) {
            otherWrites++;
            super.push(key, value);
        }
    }

    @Test
    void nullFactoryIsRefused() {
        // Arrange
        Supplier<ConfigRepository> factory = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> new ConfigRepositoryContract(factory));
    }

    @Test
    void checksListIsUnmodifiable() {
        // Arrange
        List<ContractCheck> checks =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.add(null));
        assertThrows(UnsupportedOperationException.class, checks::clear);
    }

    @Test
    void sourceChecksRunThroughTheAdapterAndPassForACorrectRepository() {
        // Arrange
        List<ContractCheck> sourceChecks =
                new ConfigRepositoryContract(InMemoryConfigRepository::new).checks().stream()
                        .filter(check -> check.name().startsWith(SOURCE_PREFIX))
                        .toList();

        // Act and Assert
        assertFalse(sourceChecks.isEmpty());
        for (ContractCheck check : sourceChecks) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void adapterFillsEveryRepositoryBySetAllFromTheStringMap() {
        // Arrange
        List<RecordingRepository> built = new ArrayList<>();
        Supplier<ConfigRepository> factory = () -> {
            RecordingRepository repository = new RecordingRepository();
            built.add(repository);
            return repository;
        };
        List<ContractCheck> sourceChecks = new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(SOURCE_PREFIX))
                .toList();

        // Act
        sourceChecks.forEach(ContractCheck::run);

        // Assert
        assertFalse(built.isEmpty());
        for (RecordingRepository repository : built) {
            assertEquals(1, repository.setAllCalls.size());
            assertEquals(0, repository.otherWrites);
        }
    }

    @Test
    void setAllRefusesAMapWithAKeyAndItsOwnChildAsUsage() {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository();
        Map<String, String> entries = Map.of("a", "1", "a.b", "2");

        // Act
        DiwanContractsConfigKeysClashException error =
                assertThrows(
                        DiwanContractsConfigKeysClashException.class,
                        () -> repository.setAll(entries));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEYS_CLASH, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertTrue(repository.toMap().isEmpty());
    }
}

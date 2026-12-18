// --- about start ---
// desc: Tests the config file kit against a good file and one broken file per rule branch.
// outline: ConfigFileKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigFile;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;

/** Tests the config file kit as a client uses it: a correct file passes, broken ones are named. */
class ConfigFileKitTest {

    private static final String KEY_RULE = "configFile.key.oneSegment";
    private static final String NEVER_NULL = "configFile.values.neverNull";
    private static final String PASSES_COPY_TREE = "configFile.values.passesCopyTree";
    private static final String SAME_ON_TWO_CALLS = "configFile.values.sameOnTwoCalls";
    private static final List<String> ALL_NAMES =
            List.of(KEY_RULE, NEVER_NULL, PASSES_COPY_TREE, SAME_ON_TWO_CALLS);
    private static final Set<String> NO_FAILURE = Set.of();
    private static final Set<String> ALL_VALUES_CHECKS =
            Set.of(NEVER_NULL, PASSES_COPY_TREE, SAME_ON_TWO_CALLS);
    private static final String BAD_PORT_TEXT = "abc";
    // The same texts the fixtures write as literals in their maps.
    private static final String TOP_KEY = "database";
    private static final String CHANGING_PATH = "server.token";
    private static final String SECRET_MARKER = "SECRET-MARKER-7f3a";
    private static final String OTHER_SECRET_MARKER = "SECRET-MARKER-91bc";

    private static Set<String> failedBy(Supplier<? extends ConfigFile> factory) {
        return KitCheckNames.failedNames(new ConfigFileContract(factory).checks());
    }

    private static Set<String> setOf(String... names) {
        return new LinkedHashSet<>(Arrays.asList(names));
    }

    private static AssertionError failureOf(
            Supplier<? extends ConfigFile> factory, String checkName) {
        for (ContractCheck check : new ConfigFileContract(factory).checks()) {
            if (check.name().equals(checkName)) {
                return assertThrows(AssertionError.class, check::run);
            }
        }
        throw new IllegalStateException("no check named " + checkName);
    }

    @Test
    void goodFilePassesEveryCheck() {
        // Arrange
        ConfigFileContract contract = new ConfigFileContract(ConfigFileFixtures::good);

        // Act and Assert
        assertDoesNotThrow(contract::verifyAll);
        assertEquals(NO_FAILURE, failedBy(ConfigFileFixtures::good));
    }

    @Test
    void checksHoldTheFourNamesInOrder() {
        // Act
        List<ContractCheck> checks = new ConfigFileContract(ConfigFileFixtures::good).checks();

        // Assert
        List<String> names = new ArrayList<>();
        checks.forEach(check -> names.add(check.name()));
        assertEquals(ALL_NAMES, names);
    }

    @Test
    void checksListCannotBeChanged() {
        // Arrange
        List<ContractCheck> checks = new ConfigFileContract(ConfigFileFixtures::good).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void nullFactoryIsRefused() {
        // Act and Assert
        assertThrows(NullPointerException.class, () -> new ConfigFileContract(null));
    }

    @Test
    void goodFileGivesTwoDifferentEqualMaps() {
        // Arrange
        ConfigFile file = ConfigFileFixtures.good();
        ConfigSource env = new InMemoryConfigSource(Map.of());

        // Act
        Map<String, Object> first = file.values(env);
        Map<String, Object> second = file.values(env);

        // Assert
        assertNotNull(first);
        assertNotSame(first, second);
        assertEquals(first, second);
    }

    @Test
    void nullKeyFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(setOf(KEY_RULE), failedBy(ConfigFileFixtures::nullKey));
    }

    @Test
    void emptyKeyFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(setOf(KEY_RULE), failedBy(() -> ConfigFileFixtures.withKey("")));
    }

    @Test
    void keyWithADotFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(setOf(KEY_RULE), failedBy(() -> ConfigFileFixtures.withKey("data.base")));
    }

    @Test
    void keyWithATrailingNewlineFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(
                setOf(KEY_RULE),
                failedBy(() -> ConfigFileFixtures.withKey(TOP_KEY + "\n")));
    }

    @Test
    void keyWithASpaceFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(setOf(KEY_RULE), failedBy(() -> ConfigFileFixtures.withKey("data base")));
    }

    @Test
    void keyWithADeleteCharacterFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(
                setOf(KEY_RULE), failedBy(() -> ConfigFileFixtures.withKey("data\u007Fbase")));
    }

    @Test
    void keyThatChangesBetweenCallsFailsOnlyTheKeyCheck() {
        // Act and Assert
        assertEquals(setOf(KEY_RULE), failedBy(ConfigFileFixtures::keyChangesBetweenCalls));
    }

    @Test
    void nullValuesFailOnlyNeverNull() {
        // Act and Assert
        assertEquals(setOf(NEVER_NULL), failedBy(ConfigFileFixtures::nullValues));
    }

    @Test
    void valueThatCopyTreeRefusesFailsOnlyPassesCopyTree() {
        // Act and Assert
        assertEquals(setOf(PASSES_COPY_TREE), failedBy(ConfigFileFixtures::floatValue));
    }

    @Test
    void fileThatRequiresEnvFailsOnlyPassesCopyTree() {
        // Act and Assert
        assertEquals(setOf(PASSES_COPY_TREE), failedBy(ConfigFileFixtures::requiresEnv));
    }

    @Test
    void fileThatThrowsAPlainExceptionFailsEveryValuesCheck() {
        // Act and Assert
        assertEquals(ALL_VALUES_CHECKS, failedBy(ConfigFileFixtures::throwsRuntime));
    }

    @Test
    void sameMapObjectOnTwoCallsFailsOnlySameOnTwoCalls() {
        // Act and Assert
        assertEquals(setOf(SAME_ON_TWO_CALLS), failedBy(ConfigFileFixtures::sameObjectTwice));
    }

    @Test
    void topLevelOrderThatFlipsFailsOnlySameOnTwoCalls() {
        // Act and Assert
        assertEquals(setOf(SAME_ON_TWO_CALLS), failedBy(ConfigFileFixtures::topOrderFlips));
    }

    @Test
    void nestedOrderThatFlipsFailsOnlySameOnTwoCalls() {
        // Act and Assert
        assertEquals(setOf(SAME_ON_TWO_CALLS), failedBy(ConfigFileFixtures::nestedOrderFlips));
    }

    @Test
    void integerThenLongFailsOnlySameOnTwoCalls() {
        // Act and Assert
        assertEquals(setOf(SAME_ON_TWO_CALLS), failedBy(ConfigFileFixtures::integerThenLong));
    }

    @Test
    void changingValueFailsOnlySameOnTwoCalls() {
        // Act and Assert
        assertEquals(setOf(SAME_ON_TWO_CALLS), failedBy(ConfigFileFixtures::valueChanges));
    }

    @Test
    void sameOnTwoCallsFailureNamesThePathAndHoldsNoValue() {
        // Act
        AssertionError failure =
                failureOf(ConfigFileFixtures::valueChanges, SAME_ON_TWO_CALLS);

        // Assert
        assertTrue(failure.getMessage().contains(CHANGING_PATH));
        assertFalse(failure.getMessage().contains(SECRET_MARKER));
        assertFalse(failure.getMessage().contains(OTHER_SECRET_MARKER));
        KitFailureTrace.assertNoValue(failure, SECRET_MARKER);
        KitFailureTrace.assertNoValue(failure, OTHER_SECRET_MARKER);
    }

    @Test
    void verifyAllReportsABrokenFileWithoutAnyValue() {
        // Act
        AssertionError failure =
                assertThrows(
                        AssertionError.class,
                        new ConfigFileContract(ConfigFileFixtures::valueChanges)::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains(SAME_ON_TWO_CALLS));
        KitFailureTrace.assertNoValue(failure, SECRET_MARKER);
        KitFailureTrace.assertNoValue(failure, OTHER_SECRET_MARKER);
    }

    @Test
    void envRequireFailureSaysAFileMustNotRequireEnvNames() {
        // Act
        AssertionError failure = failureOf(ConfigFileFixtures::requiresEnv, PASSES_COPY_TREE);

        // Assert
        assertTrue(failure.getMessage().contains("a ConfigFile must not require env names"));
    }

    @Test
    void badEnvValueKeepsItsTypedErrorWithoutTheValue() {
        // Arrange
        ConfigFile file = ConfigFileFixtures.good();
        ConfigSource env = new InMemoryConfigSource(Map.of("DB_PORT", BAD_PORT_TEXT));

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> file.values(env));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertEquals("DB_PORT", error.context().get("key"));
        assertTrue(error.context().containsKey("type"));
        assertFalse(error.getMessage().contains(BAD_PORT_TEXT));
        assertFalse(error.context().toString().contains(BAD_PORT_TEXT));
    }
}

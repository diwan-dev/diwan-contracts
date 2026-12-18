// --- about start ---
// desc: Tests that the typed ConfigSource reads are wired to the conversions and fail value-free.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Period;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumAmbiguousException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedTypeException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;

class ConfigSourceTypedReadTest {

    private enum Speed {
        FAST
    }

    private enum Letters {
        A,
        a
    }

    private static final class Money {}

    /** Counts the reads of the text view, so a test can see that a key was never read. */
    private static final class ReadCountingSource extends InMemoryConfigSource {
        private int reads;

        ReadCountingSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            reads++;
            return super.get(key);
        }
    }

    private static InMemoryConfigSource source(String... keysAndValues) {
        Map<String, String> entries = new HashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            entries.put(keysAndValues[index], keysAndValues[index + 1]);
        }
        return new InMemoryConfigSource(entries);
    }

    private static void assertInvalid(
            DiwanContractsConfigValueInvalidException error, String key, String typeName) {
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(key, error.context().get("key"));
        assertEquals(typeName, error.context().get("type"));
    }

    @Test
    void namedReadsGiveTheStoredValues() {
        // Arrange
        ConfigSource config =
                source(
                        "s", "text",
                        "i", "42",
                        "l", "9000000000",
                        "d", "2.5",
                        "b", "TRUE",
                        "e", "fast",
                        "t", "PT5S");

        // Act and Assert
        assertEquals(Optional.of("text"), config.getString("s"));
        assertEquals(Optional.of(42), config.getInt("i"));
        assertEquals(Optional.of(9000000000L), config.getLong("l"));
        assertEquals(Optional.of(2.5), config.getDouble("d"));
        assertEquals(Optional.of(true), config.getBoolean("b"));
        assertEquals(Optional.of(Speed.FAST), config.getEnum("e", Speed.class));
        assertEquals(Optional.of(Duration.ofSeconds(5)), config.getDuration("t"));
    }

    @Test
    void namedReadsGiveEmptyForAMissingKey() {
        // Arrange
        ConfigSource config = source();

        // Act and Assert
        assertEquals(Optional.empty(), config.getString("x"));
        assertEquals(Optional.empty(), config.getInt("x"));
        assertEquals(Optional.empty(), config.getLong("x"));
        assertEquals(Optional.empty(), config.getDouble("x"));
        assertEquals(Optional.empty(), config.getBoolean("x"));
        assertEquals(Optional.empty(), config.getEnum("x", Speed.class));
        assertEquals(Optional.empty(), config.getDuration("x"));
    }

    @Test
    void namedReadsGiveEmptyForAStoredNull() {
        // Arrange
        Map<String, String> entries = new HashMap<>();
        entries.put("n", null);
        ConfigSource config = new InMemoryConfigSource(entries);

        // Act and Assert
        assertEquals(Optional.empty(), config.getInt("n"));
        assertEquals(Optional.empty(), config.getString("n"));
    }

    @Test
    void invalidIntNamesTheKeyAndTheTypeButNeverTheValue() {
        // Arrange
        ConfigSource config = source("password.ttl", "secret99");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getInt("password.ttl"));

        // Assert
        assertInvalid(error, "password.ttl", "int");
        assertFalse(error.getMessage().contains("secret99"));
        assertFalse(error.context().toString().contains("secret99"));
    }

    @Test
    void invalidIntWithAShortTokenDoesNotQuoteIt() {
        // Arrange
        ConfigSource config = source("token", "abc");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getInt("token"));

        // Assert
        assertInvalid(error, "token", "int");
        assertFalse(error.getMessage().contains("abc"));
        assertFalse(error.context().toString().contains("abc"));
    }

    @Test
    void intOutOfRangeNamesTheKey() {
        // Arrange
        ConfigSource config = source("n", "3000000000");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getInt("n"));

        // Assert
        assertInvalid(error, "n", "int");
        assertEquals(Optional.of(3000000000L), config.getLong("n"));
    }

    @Test
    void unknownBooleanWordIsAConfigError() {
        // Arrange
        ConfigSource config = source("flag", "yes");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getBoolean("flag"));

        // Assert
        assertInvalid(error, "flag", "boolean");
    }

    @Test
    void unknownEnumNameIsAConfigError() {
        // Arrange
        ConfigSource config = source("speed", "slow");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getEnum("speed", Speed.class));

        // Assert
        assertInvalid(error, "speed", Speed.class.getName());
    }

    @Test
    void shortDurationFormIsRejectedAndIsoFormIsAccepted() {
        // Arrange
        ConfigSource config = source("short", "5s", "iso", "PT5S");

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> config.getDuration("short"));

        // Assert
        assertInvalid(error, "short", Duration.class.getName());
        assertEquals(Optional.of(Duration.ofSeconds(5)), config.getDuration("iso"));
    }

    @Test
    void genericReadOfAnUnsupportedClassFailsBeforeTheKeyIsRead() {
        // Arrange
        Map<String, String> entries = new HashMap<>();
        entries.put("servers.0", "a");
        entries.put("servers.1", "b");
        ReadCountingSource config = new ReadCountingSource(entries);

        for (Class<?> type : List.of(Money.class, List.class, Period.class)) {
            for (String key : List.of("missing", "servers")) {
                // Act
                DiwanContractsConfigUnsupportedTypeException error =
                        assertThrows(
                                DiwanContractsConfigUnsupportedTypeException.class,
                                () -> config.get(key, type));

                // Assert
                assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE, error.errorCode());
                assertSame(ErrorKind.USAGE, error.errorCode().kind());
                assertEquals(type.getName(), error.context().get("type"));
            }
        }
        assertEquals(0, config.reads);
    }

    @Test
    void enumWithConstantsDifferingOnlyByCaseIsAmbiguous() {
        // Arrange
        ConfigSource config = source("k", "a");

        // Act
        DiwanContractsConfigEnumAmbiguousException error =
                assertThrows(
                        DiwanContractsConfigEnumAmbiguousException.class,
                        () -> config.getEnum("k", Letters.class));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS, error.errorCode());
    }

    @Test
    void nullKeyOrTypeIsANullPointerException() {
        // Arrange
        ConfigSource config = source("k", "1");

        // Act and Assert
        assertThrows(NullPointerException.class, () -> config.get(null, String.class));
        assertThrows(NullPointerException.class, () -> config.get("k", null));
        assertThrows(NullPointerException.class, () -> config.getInt(null));
        assertThrows(NullPointerException.class, () -> config.getEnum("k", null));
    }

    @Test
    void numberAndQuotedNumberReadTheSameAsTextIntAndLong() {
        // Arrange
        ConfigSource config = source("n", "30", "m", "30");

        // Act and Assert
        assertEquals(config.getString("n"), config.getString("m"));
        assertEquals(Optional.of("30"), config.getString("n"));
        assertEquals(Optional.of(30), config.getInt("n"));
        assertEquals(Optional.of(30), config.getInt("m"));
        assertEquals(Optional.of(30L), config.getLong("n"));
        assertEquals(Optional.of(30L), config.getLong("m"));
    }

    @Test
    void sourceWithOnlyGetKeysAndSnapshotReadsEveryType() {
        // Arrange
        ConfigSource config =
                new ConfigSource() {
                    @Override
                    public Optional<String> get(String key) {
                        ConfigKeys.requireKey(ConfigKeys.join(prefix(), key), maxKeyDepth());
                        return key.equals("v") ? Optional.of("1") : Optional.empty();
                    }

                    @Override
                    public Set<String> keys(String prefix) {
                        Objects.requireNonNull(prefix, "prefix");
                        ConfigKeys.requirePrefix(
                                ConfigKeys.joinPrefix(prefix(), prefix), maxKeyDepth());
                        return Set.of();
                    }

                    @Override
                    public ConfigSource snapshot(String prefix) {
                        Objects.requireNonNull(prefix, "prefix");
                        ConfigKeys.requirePrefix(
                                ConfigKeys.joinPrefix(prefix(), prefix), maxKeyDepth());
                        if (prefix.isEmpty()) {
                            return this;
                        }
                        ConfigSource self = this;
                        return new ConfigSource() {
                            @Override
                            public Optional<String> get(String key) {
                                ConfigKeys.requireKey(
                                        ConfigKeys.join(prefix(), key), maxKeyDepth());
                                return Optional.empty();
                            }

                            @Override
                            public Set<String> keys(String childPrefix) {
                                Objects.requireNonNull(childPrefix, "prefix");
                                ConfigKeys.requirePrefix(
                                        ConfigKeys.joinPrefix(prefix(), childPrefix),
                                        maxKeyDepth());
                                return Set.of();
                            }

                            @Override
                            public String prefix() {
                                return ConfigKeys.joinPrefix(self.prefix(), prefix);
                            }

                            @Override
                            public ConfigSource snapshot(String childPrefix) {
                                Objects.requireNonNull(childPrefix, "prefix");
                                ConfigKeys.requirePrefix(
                                        ConfigKeys.joinPrefix(prefix(), childPrefix),
                                        maxKeyDepth());
                                return self.snapshot(
                                        ConfigKeys.joinPrefix(prefix(), childPrefix));
                            }
                        };
                    }
                };

        // Act and Assert
        assertEquals(Optional.of("1"), config.getString("v"));
        assertEquals(Optional.of(1), config.getInt("v"));
        assertEquals(Optional.of(1L), config.getLong("v"));
        assertEquals(Optional.of(1.0), config.getDouble("v"));
        assertEquals(Optional.empty(), config.getBoolean("missing"));
        assertEquals(Optional.empty(), config.getDuration("missing"));
        assertEquals(Optional.empty(), config.getEnum("missing", Speed.class));
    }
}

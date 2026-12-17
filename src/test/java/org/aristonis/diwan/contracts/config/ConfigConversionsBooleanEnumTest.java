// --- about start ---
// desc: Tests ConfigConversions text, boolean and enum conversion, the ASCII-only case fold and
// that no error carries the input text.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;
import org.aristonis.diwan.contracts.config.ConfigConversions.Target;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumUnavailableException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ResourceLock(Resources.LOCALE)
class ConfigConversionsBooleanEnumTest {

    private static final String KEY = "app.flag";

    private enum Speed {
        FAST
    }

    private enum Level {
        INFO
    }

    @Test
    void textConversionReturnsTheTextUnchanged() {
        // Arrange
        String text = " a B ";

        // Act
        String result = ConfigConversions.convert(KEY, String.class, Target.TEXT, text);

        // Assert
        assertEquals(" a B ", result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"true", "TRUE", "True", "tRuE"})
    void booleanConversionGivesTrueInAnyAsciiCase(String text) {
        // Arrange
        Class<Boolean> type = Boolean.class;

        // Act
        Boolean result = ConfigConversions.convert(KEY, type, Target.BOOLEAN, text);

        // Assert
        assertEquals(Boolean.TRUE, result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"false", "FALSE", "False", "fAlSe"})
    void booleanConversionGivesFalseInAnyAsciiCase(String text) {
        // Arrange
        Class<Boolean> type = Boolean.class;

        // Act
        Boolean result = ConfigConversions.convert(KEY, type, Target.BOOLEAN, text);

        // Assert
        assertEquals(Boolean.FALSE, result);
    }

    @Test
    void booleanConversionAcceptsThePrimitiveClass() {
        // Arrange
        Class<Boolean> type = boolean.class;

        // Act
        Boolean result = ConfigConversions.convert(KEY, type, Target.BOOLEAN, "true");

        // Assert
        assertEquals(Boolean.TRUE, result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"yes", "no", "1", "0", "on", "off", "", " true", "true "})
    void booleanConversionRefusesAnyOtherTextWithoutQuotingIt(String text) {
        // Arrange
        Class<Boolean> type = boolean.class;

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> ConfigConversions.convert(KEY, type, Target.BOOLEAN, text));

        // Assert
        assertValueInvalidNamingKeyAndType(error, "boolean");
        assertNoInputText(error, text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"fast", "Fast", "FAST"})
    void enumConversionMatchesTheNameInAnyAsciiCase(String text) {
        // Arrange
        Class<Speed> type = Speed.class;

        // Act
        Speed result = ConfigConversions.convert("job.speed", type, Target.ENUM, text);

        // Assert
        assertSame(Speed.FAST, result);
    }

    @Test
    void enumConversionRefusesAnUnknownNameNamingKeyAndTypeButNotTheText() {
        // Arrange
        String text = "slow";

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () ->
                                ConfigConversions.convert(
                                        "job.speed", Speed.class, Target.ENUM, text));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals("job.speed", error.context().get("key"));
        assertEquals(Speed.class.getName(), error.context().get("type"));
        assertNoInputText(error, text);
    }

    @Test
    void enumConversionRefusesAnEmptyText() {
        // Arrange
        String text = "";

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () ->
                                ConfigConversions.convert(
                                        "job.speed", Speed.class, Target.ENUM, text));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
    }

    @Test
    void enumConversionIgnoresATurkishDefaultLocale() {
        // Arrange
        Locale saved = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            // Act
            Level lower = ConfigConversions.convert("log.level", Level.class, Target.ENUM, "info");
            Level upper = ConfigConversions.convert("log.level", Level.class, Target.ENUM, "INFO");
            DiwanContractsConfigValueInvalidException dotless =
                    assertThrows(
                            DiwanContractsConfigValueInvalidException.class,
                            () ->
                                    ConfigConversions.convert(
                                            "log.level", Level.class, Target.ENUM, "ınfo"));
            DiwanContractsConfigValueInvalidException dotted =
                    assertThrows(
                            DiwanContractsConfigValueInvalidException.class,
                            () ->
                                    ConfigConversions.convert(
                                            "log.level", Level.class, Target.ENUM, "İNFO"));

            // Assert
            assertSame(Level.INFO, lower);
            assertSame(Level.INFO, upper);
            assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, dotless.errorCode());
            assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, dotted.errorCode());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void booleanConversionIgnoresATurkishDefaultLocale() {
        // Arrange
        Locale saved = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            // Act
            Boolean result =
                    ConfigConversions.convert(KEY, Boolean.class, Target.BOOLEAN, "TRUE");

            // Assert
            assertEquals(Boolean.TRUE, result);
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void toEnumWithNoConstantsGivesEnumUnavailableAndNamesNoText() {
        // Arrange
        String text = "secret-value";

        // Act
        DiwanContractsConfigEnumUnavailableException error =
                assertThrows(
                        DiwanContractsConfigEnumUnavailableException.class,
                        () ->
                                ConfigConversions.convert(
                                        "job.speed", Speed.class, Target.ENUM, text, c -> null));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE, error.errorCode());
        assertEquals(Speed.class.getName(), error.context().get("type"));
        assertNoInputText(error, text);
    }

    private static void assertValueInvalidNamingKeyAndType(
            DiwanContractsConfigValueInvalidException error, String typeName) {
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(KEY, error.context().get("key"));
        assertEquals(typeName, error.context().get("type"));
    }

    private static void assertNoInputText(DiwanContractsConfigException error, String text) {
        assertNull(error.getCause());
        if (!text.isEmpty()) {
            // Short texts such as "no" or "on" occur inside the fixed message words, so only the
            // quoted forms are checked in the message; the context values are checked as a whole.
            assertFalse(error.getMessage().contains("\"" + text + "\""), error.getMessage());
            assertFalse(error.getMessage().contains("'" + text + "'"), error.getMessage());
            assertFalse(error.context().values().toString().contains(text));
        }
    }
}

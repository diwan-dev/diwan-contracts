// --- about start ---
// desc: Tests ConfigConversions int, long and double conversion, the ASCII-only grammar, range and
// finiteness checks, and that no error carries the input text.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.aristonis.diwan.contracts.config.ConfigConversions.Target;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigConversionsNumberTest {

    private static final String KEY = "app.limit";

    @ParameterizedTest
    @CsvSource({
        "30, 30",
        "-30, -30",
        "0, 0",
        "-0, 0",
        "007, 7",
        "2147483647, 2147483647",
        "-2147483648, -2147483648"
    })
    void intConversionReadsAnAsciiInteger(String text, int expected) {
        // Arrange
        Class<Integer> type = int.class;

        // Act
        Integer result = ConfigConversions.convert(KEY, type, Target.INT, text);

        // Assert
        assertEquals(expected, result);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                " 30",
                "30 ",
                "+30",
                "٣٠",
                "1e3",
                "0x10",
                "30d",
                "3.5",
                "",
                "-",
                "--1",
                "1_000",
                "2147483648",
                "3000000000",
                "secret99"
            })
    void intConversionRefusesAnythingElseWithoutQuotingIt(String text) {
        // Arrange
        Class<Integer> type = int.class;

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> ConfigConversions.convert(KEY, type, Target.INT, text));

        // Assert
        assertValueInvalid(error, "int", text);
    }

    @ParameterizedTest
    @CsvSource({
        "3000000000, 3000000000",
        "-3000000000, -3000000000",
        "9223372036854775807, 9223372036854775807"
    })
    void longConversionReadsAnAsciiInteger(String text, long expected) {
        // Arrange
        Class<Long> type = long.class;

        // Act
        Long result = ConfigConversions.convert(KEY, type, Target.LONG, text);

        // Assert
        assertEquals(expected, result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"9223372036854775808", " 5", "+5", "0x10", "٥", "secret99"})
    void longConversionRefusesAnythingElseWithoutQuotingIt(String text) {
        // Arrange
        Class<Long> type = Long.class;

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> ConfigConversions.convert(KEY, type, Target.LONG, text));

        // Assert
        assertValueInvalid(error, Long.class.getName(), text);
    }

    @ParameterizedTest
    @CsvSource({
        "2.5, 2.5",
        "-2.5, -2.5",
        "3, 3.0",
        "1e3, 1000.0",
        "1.5E-2, 0.015",
        "0, 0.0",
        "0.0, 0.0",
        "0e5, 0.0"
    })
    void doubleConversionReadsAnAsciiDecimal(String text, double expected) {
        // Arrange
        Class<Double> type = double.class;

        // Act
        Double result = ConfigConversions.convert(KEY, type, Target.DOUBLE, text);

        // Assert
        assertEquals(expected, result);
    }

    @Test
    void doubleConversionKeepsTheSignOfNegativeZero() {
        // Arrange
        Class<Double> type = double.class;

        // Act
        Double result = ConfigConversions.convert(KEY, type, Target.DOUBLE, "-0.0");

        // Assert
        assertEquals(Double.valueOf(-0.0), result);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                " 2.5",
                "+2.5",
                "2.5d",
                "2.5f",
                "0x1p3",
                "NaN",
                "Infinity",
                "-Infinity",
                "1e999",
                "1e-999",
                "2.5\n",
                ".",
                "1.",
                "e5",
                "٢.٥",
                "",
                "secret99"
            })
    void doubleConversionRefusesAnythingElseWithoutQuotingIt(String text) {
        // Arrange
        Class<Double> type = double.class;

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> ConfigConversions.convert(KEY, type, Target.DOUBLE, text));

        // Assert
        assertValueInvalid(error, "double", text);
    }

    private static void assertValueInvalid(
            DiwanContractsConfigValueInvalidException error, String typeName, String text) {
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(KEY, error.context().get("key"));
        assertEquals(typeName, error.context().get("type"));
        assertNull(error.getCause());
        if (!text.isEmpty() && !text.equals("-") && !text.equals(".")) {
            assertFalse(error.getMessage().contains(text), error.getMessage());
            assertFalse(error.context().values().toString().contains(text));
        }
    }
}

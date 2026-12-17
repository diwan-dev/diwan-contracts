// --- about start ---
// desc: Tests ConfigConversions Duration conversion, the strict ISO-8601 form and that no error
// carries the input text.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigConversions.Target;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigConversionsDurationTest {

    private static final String KEY = "http.timeout";

    static Stream<Arguments> validDurations() {
        return Stream.of(
                Arguments.of("PT30S", Duration.ofSeconds(30)),
                Arguments.of("PT1H", Duration.ofHours(1)),
                Arguments.of("P1D", Duration.ofHours(24)),
                Arguments.of("PT0.5S", Duration.ofMillis(500)),
                Arguments.of("PT0S", Duration.ZERO));
    }

    @ParameterizedTest
    @MethodSource("validDurations")
    void durationConversionReadsAStrictIsoDuration(String text, Duration expected) {
        // Arrange
        Class<Duration> type = Duration.class;

        // Act
        Duration result = ConfigConversions.convert(KEY, type, Target.DURATION, text);

        // Assert
        assertEquals(expected, result);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "5s",
                "5m",
                "30",
                "",
                "pt5s",
                "PT5s",
                "-PT5S",
                "PT-5S",
                "+PT5S",
                "PT1,5S",
                " PT5S",
                "PT5S ",
                "P",
                "PT",
                "P1Y",
                "PT٥S",
                "secret99"
            })
    void durationConversionRefusesAnythingElseWithoutQuotingIt(String text) {
        // Arrange
        Class<Duration> type = Duration.class;

        // Act
        DiwanContractsConfigValueInvalidException error =
                assertThrows(
                        DiwanContractsConfigValueInvalidException.class,
                        () -> ConfigConversions.convert(KEY, type, Target.DURATION, text));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_VALUE_INVALID, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(KEY, error.context().get("key"));
        assertEquals(Duration.class.getName(), error.context().get("type"));
        assertNull(error.getCause());
        if (!text.isEmpty()) {
            assertFalse(error.getMessage().contains(text), error.getMessage());
            assertFalse(error.context().values().toString().contains(text));
        }
    }
}

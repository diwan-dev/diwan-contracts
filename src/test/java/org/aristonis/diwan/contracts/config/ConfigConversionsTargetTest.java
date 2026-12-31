// --- about start ---
// desc: Tests ConfigConversions.targetOf: supported classes, enum resolution and refused classes.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Period;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigConversions.Target;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumAmbiguousException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumUnavailableException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedTypeException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigConversionsTargetTest {

    private enum Plain {
        ONE,
        TWO
    }

    private enum WithBody {
        FIRST {
            @Override
            int weight() {
                return 1;
            }
        };

        abstract int weight();
    }

    private enum SeamOnly {
        ONE,
        TWO
    }

    private enum CaseOnly {
        A,
        a
    }

    static Stream<Arguments> supported() {
        return Stream.of(
                Arguments.of(String.class, Target.TEXT),
                Arguments.of(int.class, Target.INT),
                Arguments.of(Integer.class, Target.INT),
                Arguments.of(long.class, Target.LONG),
                Arguments.of(Long.class, Target.LONG),
                Arguments.of(double.class, Target.DOUBLE),
                Arguments.of(Double.class, Target.DOUBLE),
                Arguments.of(boolean.class, Target.BOOLEAN),
                Arguments.of(Boolean.class, Target.BOOLEAN),
                Arguments.of(Duration.class, Target.DURATION),
                Arguments.of(Plain.class, Target.ENUM));
    }

    @ParameterizedTest
    @MethodSource("supported")
    void targetOfMapsASupportedClassToItsTarget(Class<?> type, Target expected) {
        // Arrange
        Class<?> asked = type;

        // Act
        Target target = ConfigConversions.targetOf(asked);

        // Assert
        assertSame(expected, target);
    }

    @Test
    void targetOfResolvesAConstantWithBodyToTheDeclaredEnum() {
        // Arrange
        Class<?> bodyClass = WithBody.FIRST.getClass();

        // Act
        Target ofBodyClass = ConfigConversions.targetOf(bodyClass);
        Target ofDeclared = ConfigConversions.targetOf(WithBody.class);

        // Assert
        assertSame(Target.ENUM, ofBodyClass);
        assertSame(Target.ENUM, ofDeclared);
        assertEquals(
                WithBody.FIRST,
                ConfigConversions.convert("mode", bodyClass, Target.ENUM, "first"));
    }

    @ParameterizedTest
    @ValueSource(
            classes = {
                Object.class,
                List.class,
                Period.class,
                char.class,
                short.class,
                float.class,
                byte.class,
                UUID.class,
                BigDecimal.class,
                Enum.class
            })
    void targetOfRefusesAnUnsupportedClassAsAUsageError(Class<?> type) {
        // Arrange
        Class<?> asked = type;

        // Act
        DiwanContractsConfigUnsupportedTypeException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedTypeException.class,
                        () -> ConfigConversions.targetOf(asked));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(type.getName(), error.context().get("type"));
    }

    @Test
    void targetOfRefusesAnEnumWithConstantsThatDifferOnlyByCase() {
        // Arrange
        Class<?> ambiguous = CaseOnly.class;

        // Act
        DiwanContractsConfigEnumAmbiguousException error =
                assertThrows(
                        DiwanContractsConfigEnumAmbiguousException.class,
                        () -> ConfigConversions.targetOf(ambiguous));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS, error.errorCode());
        assertSame(ErrorKind.USAGE, error.errorCode().kind());
        assertEquals(CaseOnly.class.getName(), error.context().get("type"));
    }

    @Test
    void targetOfRefusesACaseClashEnumWithTheSameErrorOnEveryCall() {
        // Arrange
        Class<?> ambiguous = CaseOnly.class;

        // Act
        DiwanContractsConfigEnumAmbiguousException first =
                assertThrows(
                        DiwanContractsConfigEnumAmbiguousException.class,
                        () -> ConfigConversions.targetOf(ambiguous));
        DiwanContractsConfigEnumAmbiguousException second =
                assertThrows(
                        DiwanContractsConfigEnumAmbiguousException.class,
                        () -> ConfigConversions.targetOf(ambiguous));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS, first.errorCode());
        assertSame(first.errorCode(), second.errorCode());
        assertEquals(first.context(), second.context());
        assertEquals(first.getMessage(), second.getMessage());
    }

    @Test
    void targetOfRejectsANullType() {
        // Arrange
        Class<?> type = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigConversions.targetOf(type));
    }

    @Test
    void enumWithNoConstantsGivesEnumUnavailable() {
        // Arrange
        Class<?> type = Plain.class;

        // Act
        DiwanContractsConfigEnumUnavailableException error =
                assertThrows(
                        DiwanContractsConfigEnumUnavailableException.class,
                        () -> ConfigConversions.targetOf(type, c -> null));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE, error.errorCode());
        assertSame(ErrorKind.CONFIG, error.errorCode().kind());
        assertEquals(Plain.class.getName(), error.context().get("type"));
    }

    @Test
    void nonEnumClassKeepsUnsupportedTypeWithTheSeam() {
        // Arrange
        Class<?> type = UUID.class;

        // Act
        DiwanContractsConfigUnsupportedTypeException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedTypeException.class,
                        () -> ConfigConversions.targetOf(type, c -> null));

        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE, error.errorCode());
    }

    @Test
    void enumWithConstantsGivesEnumWithTheSeam() {
        // Arrange
        Class<?> type = Plain.class;

        // Act
        Target target = ConfigConversions.targetOf(type, Class::getEnumConstants);

        // Assert
        assertSame(Target.ENUM, target);
    }

    @Test
    void seamResultDoesNotChangeALaterDefaultTargetOf() {
        // Arrange
        Class<?> type = SeamOnly.class;
        assertThrows(
                DiwanContractsConfigEnumAmbiguousException.class,
                () -> ConfigConversions.targetOf(type, c -> CaseOnly.class.getEnumConstants()));

        // Act
        Target target = ConfigConversions.targetOf(type);

        // Assert
        assertSame(Target.ENUM, target);
    }
}

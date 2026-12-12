// --- about start ---
// desc: Tests how ErrorCodePin is built: refused input, copied array, new kit per column, no IO.
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ErrorCodePinConstructionTest {

    private static final String PIN_A = "pin-a.txt";
    private static final String TWO_COLUMN_PIN =
            "pin.alpha CONFIG key x y\n"
                    + "pin.beta USAGE key,type x y\n"
                    + "pin.gamma INTERNAL - x y\n";

    private static Supplier<InputStream> pinA() {
        return () -> ErrorCodePinConstructionTest.class.getResourceAsStream(PIN_A);
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends ErrorCode>[] classes(Class<?>... enumClasses) {
        return (Class<? extends ErrorCode>[]) enumClasses.clone();
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends ErrorCode>[] nullElement() {
        return (Class<? extends ErrorCode>[]) new Class<?>[] {null};
    }

    private static Arguments refused(
            String label, Class<? extends Throwable> type, Executable build) {
        return Arguments.of(label, type, build);
    }

    static Stream<Arguments> refusedInput() {
        Class<? extends ErrorCode> good = PinFixtures.GoodCode.class;
        return Stream.of(
                refused("null supplier", NullPointerException.class,
                        () -> new ErrorCodePin(null, PIN_A, good)),
                refused("null resource name", NullPointerException.class,
                        () -> new ErrorCodePin(pinA(), null, good)),
                refused("empty resource name", IllegalArgumentException.class,
                        () -> new ErrorCodePin(pinA(), "", good)),
                refused("blank resource name", IllegalArgumentException.class,
                        () -> new ErrorCodePin(pinA(), "  \t", good)),
                refused("null array", NullPointerException.class,
                        () -> new ErrorCodePin(pinA(), PIN_A, (Class<? extends ErrorCode>[]) null)),
                refused("null element", NullPointerException.class,
                        () -> new ErrorCodePin(pinA(), PIN_A, nullElement())),
                refused("no class", IllegalArgumentException.class,
                        () -> new ErrorCodePin(pinA(), PIN_A, classes())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedInput")
    void nullOrBlankInputIsRefusedWithoutAValue(
            String label, Class<? extends Throwable> type, Executable build) {
        // Arrange: the refused input comes from the source.

        // Act
        Throwable thrown = assertThrows(type, build);

        // Assert
        String message = String.valueOf(thrown.getMessage());
        assertFalse(message.contains(PIN_A), label);
        assertFalse(message.contains(ServedPin.SECRET), label);
    }

    @Test
    void nonEnumClassIsRefusedByName() {
        // Arrange
        Class<? extends ErrorCode>[] classes = classes(NotAnEnum.class);

        // Act
        IllegalArgumentException thrown = assertThrows(
                IllegalArgumentException.class,
                () -> new ErrorCodePin(pinA(), PIN_A, classes));

        // Assert
        assertTrue(thrown.getMessage().contains(NotAnEnum.class.getName()));
        assertFalse(thrown.getMessage().contains(PIN_A));
    }

    @Test
    void constantBodyClassIsRefusedByName() {
        // Arrange
        Class<?> bodyClass = PinFixtures.BodyCode.LEFT.getClass();
        Class<? extends ErrorCode>[] classes = classes(bodyClass);

        // Act
        IllegalArgumentException thrown = assertThrows(
                IllegalArgumentException.class,
                () -> new ErrorCodePin(pinA(), PIN_A, classes));

        // Assert
        assertTrue(thrown.getMessage().contains(bodyClass.getName()));
        assertFalse(thrown.getMessage().contains(PIN_A));
    }

    @Test
    void arrayChangedAfterConstructionDoesNotChangeTheKit() {
        // Arrange
        Class<? extends ErrorCode>[] classes = classes(PinFixtures.GoodCode.class);
        ErrorCodePin kit = new ErrorCodePin(pinA(), PIN_A, classes);

        // Act
        classes[0] = PinFixtures.SecondCode.class;

        // Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void withColumnReturnsANewKitAndLeavesTheOldOne() {
        // Arrange
        ErrorCodePin kit = new ErrorCodePin(pinA(), PIN_A, PinFixtures.GoodCode.class);
        int before = kit.checks().size();

        // Act
        ErrorCodePin wider = kit.withColumn("first", code -> "x");

        // Assert
        assertNotSame(kit, wider);
        assertEquals(before, kit.checks().size());
        assertEquals(before + 1, wider.checks().size());
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void columnsFollowInCallOrder() {
        // Arrange
        Supplier<InputStream> pin =
                ServedPin.bytes(TWO_COLUMN_PIN.getBytes(StandardCharsets.UTF_8));
        ErrorCodePin inOrder = new ErrorCodePin(pin, PIN_A, PinFixtures.GoodCode.class)
                .withColumn("first", code -> "x")
                .withColumn("second", code -> "y");
        ErrorCodePin swapped = new ErrorCodePin(pin, PIN_A, PinFixtures.GoodCode.class)
                .withColumn("second", code -> "y")
                .withColumn("first", code -> "x");

        // Act & Assert
        assertDoesNotThrow(inOrder::verifyAll);
        assertThrows(AssertionError.class, swapped::verifyAll);
    }

    static Stream<Arguments> refusedColumns() {
        Function<ErrorCode, String> function = code -> "x";
        return Stream.of(
                Arguments.of("null name", NullPointerException.class, null, function),
                Arguments.of("empty name", IllegalArgumentException.class, "", function),
                Arguments.of("blank name", IllegalArgumentException.class, " \t", function),
                Arguments.of("null function", NullPointerException.class, "first", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedColumns")
    void blankColumnNameAndNullFunctionAreRefused(
            String label,
            Class<? extends Throwable> type,
            String name,
            Function<ErrorCode, String> function) {
        // Arrange
        ErrorCodePin kit = new ErrorCodePin(pinA(), PIN_A, PinFixtures.GoodCode.class);

        // Act
        Throwable thrown = assertThrows(type, () -> kit.withColumn(name, function));

        // Assert
        assertFalse(String.valueOf(thrown.getMessage()).contains(ServedPin.SECRET), label);
    }

    @Test
    void constructionAndChecksListCallNoSupplier() {
        // Arrange
        ServedPin.Counting counting = ServedPin.counting(new byte[0]);

        // Act
        ErrorCodePin kit = new ErrorCodePin(counting, PIN_A, PinFixtures.GoodCode.class)
                .withColumn("first", code -> "x");
        int listed = kit.checks().size();

        // Assert
        assertNotNull(kit);
        assertTrue(listed > 0);
        assertEquals(0, counting.gets());
        assertEquals(0, counting.closes());
    }

    private static final class NotAnEnum implements ErrorCode {
        private static final long serialVersionUID = 1L;

        @Override
        public String namespace() {
            return "pin";
        }

        @Override
        public String caseName() {
            return "X";
        }

        @Override
        public org.aristonis.diwan.contracts.error.ErrorKind kind() {
            return org.aristonis.diwan.contracts.error.ErrorKind.INTERNAL;
        }

        @Override
        public java.util.Set<String> contextKeys() {
            return java.util.Collections.emptySet();
        }
    }
}

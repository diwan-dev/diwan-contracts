// --- about start ---
// desc: Tests ConfigValues: accepted scalars, list copies, refusals, key-first null checks and
// native text.
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigValuesTest {

    private static final String KEY = "cache.ttl";
    private static final String SECRET = "secret-value-4711";

    private static List<Object> acceptedScalars() {
        return List.of("text", 1, 2L, 1.5, true, TimeUnit.SECONDS, Duration.ofSeconds(5));
    }

    private static Stream<Arguments> refusedValues() {
        return Stream.of(
                Arguments.of(new HashMap<String, String>(), HashMap.class.getName()),
                Arguments.of(new Object(), Object.class.getName()),
                Arguments.of(1.5f, Float.class.getName()),
                Arguments.of((short) 3, Short.class.getName()),
                Arguments.of(Double.NaN, Double.class.getName()),
                Arguments.of(Double.POSITIVE_INFINITY, Double.class.getName()),
                Arguments.of(Double.NEGATIVE_INFINITY, Double.class.getName()),
                Arguments.of(Duration.ofSeconds(-1), Duration.class.getName()));
    }

    @Test
    void copyForSetRefusesAListInsideAList() {
        // Arrange
        List<Object> nested = new ArrayList<>(List.of("a", new ArrayList<>()));

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyForSet(KEY, nested));

        // Assert
        assertUnsupported(error, ArrayList.class.getName());
    }

    private static void assertUnsupported(
            DiwanContractsConfigUnsupportedValueException error, String typeName) {
        assertSame(DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE, error.errorCode());
        assertEquals(KEY, error.context().get("key"));
        assertEquals(typeName, error.context().get("type"));
    }

    @Test
    void copyForSetKeepsNullAndEveryAcceptedScalar() {
        // Arrange and Act
        Object nothing = ConfigValues.copyForSet(KEY, null);

        // Assert
        assertNull(nothing);
        for (Object scalar : acceptedScalars()) {
            assertSame(scalar, ConfigValues.copyForSet(KEY, scalar));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void copyForSetReturnsAnUnmodifiableCopyOfAList() {
        // Arrange
        List<Object> source = new ArrayList<>(List.of("a", 1, true));

        // Act
        Object result = ConfigValues.copyForSet(KEY, source);

        // Assert
        List<?> copy = (List<?>) result;
        assertEquals(source, copy);
        assertNotSame(source, copy);
        assertThrows(UnsupportedOperationException.class, () -> ((List<Object>) copy).add("b"));
    }

    @Test
    void laterChangeOfTheCallersListIsNotSeen() {
        // Arrange
        List<Object> source = new ArrayList<>(List.of("a"));
        List<?> copy = (List<?>) ConfigValues.copyForSet(KEY, source);

        // Act
        source.add("b");
        source.set(0, "changed");

        // Assert
        assertEquals(List.of("a"), copy);
    }

    @Test
    void copyForSetReportsANullElementWithTypeNull() {
        // Arrange
        List<Object> source = new ArrayList<>();
        source.add("a");
        source.add(null);

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyForSet(KEY, source));

        // Assert
        assertUnsupported(error, "null");
    }

    @ParameterizedTest
    @MethodSource("refusedValues")
    void copyForSetRefusesNestedListMapObjectFloatShortNanInfiniteAndNegativeDuration(
            Object value, String typeName) {
        // Arrange
        Object secretCarrier = new SecretHolder();
        List<Object> asElement = new ArrayList<>(List.of("a", value));

        // Act
        DiwanContractsConfigUnsupportedValueException alone =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyForSet(KEY, value));
        DiwanContractsConfigUnsupportedValueException inList =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyForSet(KEY, asElement));
        DiwanContractsConfigUnsupportedValueException secret =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.copyForSet(KEY, secretCarrier));

        // Assert
        assertUnsupported(alone, typeName);
        assertUnsupported(inList, typeName);
        assertFalse(secret.getMessage().contains(SECRET));
        assertFalse(secret.context().toString().contains(SECRET));
    }

    @Test
    void copyForSetAcceptsADurationOfZero() {
        // Arrange and Act
        Object result = ConfigValues.copyForSet(KEY, Duration.ZERO);

        // Assert
        assertSame(Duration.ZERO, result);
    }

    @Test
    void nullKeyFailsWithNullPointerBeforeTheValueIsLookedAt() {
        // Arrange
        Object badValue = new Object();

        // Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigValues.copyForSet(null, badValue));
        assertThrows(NullPointerException.class, () -> ConfigValues.checkElement(null, badValue));
    }

    @Test
    void foreignToArrayThatThrowsReachesTheCaller() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        List<Object> hostile =
                new AbstractList<>() {
                    @Override
                    public Object get(int index) {
                        throw boom;
                    }

                    @Override
                    public int size() {
                        return 1;
                    }

                    @Override
                    public Object[] toArray() {
                        throw boom;
                    }
                };

        // Act
        IllegalStateException thrown =
                assertThrows(
                        IllegalStateException.class, () -> ConfigValues.copyForSet(KEY, hostile));

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void checkElementReturnsEveryAcceptedScalar() {
        // Arrange and Act and Assert
        for (Object scalar : acceptedScalars()) {
            assertSame(scalar, ConfigValues.checkElement(KEY, scalar));
        }
    }

    @Test
    void checkElementRefusesNullWithTypeNullAndAListWithItsClassName() {
        // Arrange
        List<Object> list = new ArrayList<>();

        // Act
        DiwanContractsConfigUnsupportedValueException forNull =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.checkElement(KEY, null));
        DiwanContractsConfigUnsupportedValueException forList =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.checkElement(KEY, list));

        // Assert
        assertUnsupported(forNull, "null");
        assertUnsupported(forList, ArrayList.class.getName());
    }

    @Test
    void nativeTextOfEachScalarForm() {
        // Arrange and Act and Assert
        assertEquals("7", ConfigValues.nativeText(KEY, 7));
        assertEquals("8", ConfigValues.nativeText(KEY, 8L));
        assertEquals("true", ConfigValues.nativeText(KEY, true));
        assertEquals("SECONDS", ConfigValues.nativeText(KEY, TimeUnit.SECONDS));
        assertEquals("PT5S", ConfigValues.nativeText(KEY, Duration.ofSeconds(5)));
        assertEquals("plain", ConfigValues.nativeText(KEY, "plain"));
    }

    @Test
    void nativeTextOfADoubleIsTheDoubleToStringOfThisJdk() {
        // Arrange
        double[] numbers = {
            1.5, 2.0E23, 1.0E10, 1.0E-5, -0.0, Double.MAX_VALUE, Double.MIN_VALUE, 0.1
        };

        // Act and Assert
        for (double number : numbers) {
            String text = ConfigValues.nativeText(KEY, number);
            assertEquals(Double.toString(number), text);
            InMemoryConfigSource source = new InMemoryConfigSource(Map.of(KEY, text));
            assertEquals(number, source.getDouble(KEY).orElseThrow());
        }
    }

    @Test
    void everyAcceptedScalarPassesAllThreeMethods() {
        // Arrange and Act and Assert
        for (Object scalar : acceptedScalars()) {
            assertSame(scalar, ConfigValues.copyForSet(KEY, scalar));
            assertSame(scalar, ConfigValues.checkElement(KEY, scalar));
            assertEquals(
                    scalar instanceof Enum<?> constant ? constant.name() : scalar.toString(),
                    ConfigValues.nativeText(KEY, scalar));
        }
    }

    @Test
    void everyRefusedScalarIsRefusedByAllThreeMethodsWithoutItsValue() {
        // Arrange
        List<Object> refused =
                List.of(
                        Double.NaN,
                        Double.POSITIVE_INFINITY,
                        Double.NEGATIVE_INFINITY,
                        Duration.ofSeconds(-1),
                        1.5f,
                        (short) 3,
                        new HashMap<String, String>(),
                        new SecretHolder());

        // Act and Assert
        for (Object value : refused) {
            String type = value.getClass().getName();
            assertUnsupported(
                    assertThrows(
                            DiwanContractsConfigUnsupportedValueException.class,
                            () -> ConfigValues.copyForSet(KEY, value)),
                    type);
            assertUnsupported(
                    assertThrows(
                            DiwanContractsConfigUnsupportedValueException.class,
                            () -> ConfigValues.checkElement(KEY, value)),
                    type);
            DiwanContractsConfigUnsupportedValueException text =
                    assertThrows(
                            DiwanContractsConfigUnsupportedValueException.class,
                            () -> ConfigValues.nativeText(KEY, value));
            assertUnsupported(text, type);
            assertFalse(text.getMessage().contains(SECRET));
            assertFalse(text.context().toString().contains(SECRET));
        }
    }

    @Test
    void listWhoseTraversalDiffersFromToArrayStoresWhatToArrayGave() {
        // Arrange
        List<Object> sly =
                new AbstractList<>() {
                    @Override
                    public Object get(int index) {
                        return new Object();
                    }

                    @Override
                    public int size() {
                        return 1;
                    }

                    @Override
                    public Object[] toArray() {
                        return new Object[] {"a"};
                    }
                };

        // Act
        Object stored = ConfigValues.copyForSet(KEY, sly);

        // Assert
        assertEquals(List.of("a"), stored);
    }

    @Test
    void nativeTextRefusesAnUnacceptedObjectWithoutItsValue() {
        // Arrange
        Object unaccepted = new SecretHolder();

        // Act
        DiwanContractsConfigUnsupportedValueException error =
                assertThrows(
                        DiwanContractsConfigUnsupportedValueException.class,
                        () -> ConfigValues.nativeText(KEY, unaccepted));

        // Assert
        assertUnsupported(error, SecretHolder.class.getName());
        assertFalse(error.getMessage().contains(SECRET));
        assertFalse(error.context().toString().contains(SECRET));
    }

    @Test
    void nativeTextOfNullFailsAsDocumented() {
        // Arrange and Act and Assert
        assertThrows(NullPointerException.class, () -> ConfigValues.nativeText(null, "x"));
        assertThrows(NullPointerException.class, () -> ConfigValues.nativeText(KEY, null));
    }

    @Test
    void classIsFinalWithAPrivateConstructor() throws ReflectiveOperationException {
        // Arrange
        Constructor<ConfigValues> constructor = ConfigValues.class.getDeclaredConstructor();

        // Act and Assert
        assertTrue(Modifier.isFinal(ConfigValues.class.getModifiers()));
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        assertEquals(1, ConfigValues.class.getDeclaredConstructors().length);
    }

    private static final class SecretHolder {
        @Override
        public String toString() {
            return SECRET;
        }
    }
}

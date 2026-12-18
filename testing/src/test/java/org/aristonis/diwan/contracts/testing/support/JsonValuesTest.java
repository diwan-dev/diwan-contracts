// --- about start ---
// desc: Proves the kit value model: expected values normalize exactly, compare by value and
// report a path and kinds without ever naming a data value.
// outline: JsonValuesTest, normalize, firstDifference
// --- about end ---

package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonValuesTest {

    private static final String MARKER = "secret-value-42";

    private static final class Odd {
        @Override
        public String toString() {
            return MARKER;
        }
    }

    private static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            result.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return result;
    }

    private static String difference(Object expected, Object actual, boolean isOrdered) {
        return JsonValues.firstDifference(JsonValues.normalize(expected), actual, isOrdered);
    }

    private static BigDecimal number(String text) {
        return new BigDecimal(text);
    }

    @Test
    void normalizesIntegralTypesToBigDecimalOfTheSameValue() {
        // Arrange
        List<Object> inputs = Arrays.asList((byte) 7, (short) 8, 9, 10L);

        // Act
        Object result = JsonValues.normalize(inputs);

        // Assert
        List<?> list = assertInstanceOf(List.class, result);
        for (int i = 0; i < list.size(); i++) {
            BigDecimal value = assertInstanceOf(BigDecimal.class, list.get(i));
            assertEquals(0, value.compareTo(BigDecimal.valueOf(7 + i)));
        }
    }

    @Test
    void keepsLongMaxValueExact() {
        // Arrange
        long value = Long.MAX_VALUE;

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(new BigDecimal("9223372036854775807"), result);
    }

    @Test
    void keepsTwoToThe53PlusOneExact() {
        // Arrange
        long value = (1L << 53) + 1;

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(new BigDecimal("9007199254740993"), result);
    }

    @Test
    void normalizesBigIntegerBeyondLongRange() {
        // Arrange
        BigInteger value = new BigInteger("123456789012345678901234567890");

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(new BigDecimal("123456789012345678901234567890"), result);
    }

    @Test
    void keepsBigDecimalAsItIs() {
        // Arrange
        BigDecimal value = number("12.500");

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(value, result);
    }

    @Test
    void normalizesDoubleByItsShortestText() {
        // Arrange
        double value = 0.1d;

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(number("0.1"), result);
    }

    @Test
    void normalizesFloatByItsOwnTextNotItsWidenedDouble() {
        // Arrange
        float value = 0.1f;

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        assertEquals(number("0.1"), result);
        assertFalse(number("0.10000000149011612").equals(result));
    }

    @Test
    void normalizesNegativeZeroToAValueEqualToZeroByCompareTo() {
        // Arrange
        double value = -0.0d;

        // Act
        Object result = JsonValues.normalize(value);

        // Assert
        BigDecimal actual = assertInstanceOf(BigDecimal.class, result);
        assertEquals(0, actual.compareTo(BigDecimal.ZERO));
    }

    @Test
    void keepsNullStringAndBooleanUnchanged() {
        // Arrange
        List<Object> inputs = Arrays.asList(null, "text", Boolean.TRUE);

        // Act
        Object result = JsonValues.normalize(inputs);

        // Assert
        assertEquals(inputs, result);
    }

    @Test
    void keepsMapKeyOrderAndNormalizesItsValues() {
        // Arrange
        Map<String, Object> input = map("b", 1, "a", 2L, "c", map("z", 0.5f));

        // Act
        Object result = JsonValues.normalize(input);

        // Assert
        Map<?, ?> normalized = assertInstanceOf(Map.class, result);
        assertEquals(Arrays.asList("b", "a", "c"), new ArrayList<>(normalized.keySet()));
        assertEquals(number("1"), normalized.get("b"));
        assertEquals(number("2"), normalized.get("a"));
        Map<?, ?> inner = assertInstanceOf(Map.class, normalized.get("c"));
        assertEquals(number("0.5"), inner.get("z"));
    }

    @Test
    void normalizesAListElementByElementInOrder() {
        // Arrange
        List<Object> input = Arrays.asList(3, "x", Arrays.asList(1L));

        // Act
        Object result = JsonValues.normalize(input);

        // Assert
        List<?> list = assertInstanceOf(List.class, result);
        assertEquals(3, list.size());
        assertEquals(number("3"), list.get(0));
        assertEquals("x", list.get(1));
        assertEquals(Arrays.asList(number("1")), list.get(2));
    }

    @Test
    void rejectsAnUnsupportedTypeNamingOnlyItsClass() {
        // Arrange
        Object input = new Odd();

        // Act
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JsonValues.normalize(input));

        // Assert
        assertTrue(error.getMessage().contains(Odd.class.getName()));
        assertFalse(error.getMessage().contains(MARKER));
    }

    @Test
    void rejectsAnUnsupportedTypeNestedInsideAContainer() {
        // Arrange
        Object input = map("k", Arrays.asList(1, new Odd()));

        // Act
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JsonValues.normalize(input));

        // Assert
        assertTrue(error.getMessage().contains(Odd.class.getName()));
        assertFalse(error.getMessage().contains(MARKER));
    }

    @Test
    void rejectsANonStringMapKeyNamingOnlyItsClass() {
        // Arrange
        Map<Object, Object> input = new LinkedHashMap<>();
        input.put(new Odd(), "v");

        // Act
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JsonValues.normalize(input));

        // Assert
        assertTrue(error.getMessage().contains(Odd.class.getName()));
        assertFalse(error.getMessage().contains(MARKER));
    }

    @Test
    void rejectsANonFiniteDoubleNamingOnlyItsClass() {
        // Arrange
        Object input = Double.NaN;

        // Act
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JsonValues.normalize(input));

        // Assert
        assertTrue(error.getMessage().contains("java.lang.Double"));
        assertFalse(error.getMessage().contains("NaN"));
    }

    @Test
    void reportsNoDifferenceForEqualNestedValues() {
        // Arrange
        Object expected = map("a", Arrays.asList(1, "x", null), "b", map("c", true));
        Object actual = map("a", Arrays.asList(number("1"), "x", null), "b", map("c", true));

        // Act
        String result = difference(expected, actual, true);

        // Assert
        assertNull(result);
    }

    @Test
    void treatsNegativeZeroAndZeroAsEqualNumbers() {
        // Arrange
        Object expected = -0.0d;

        // Act
        String result = difference(expected, number("0"), true);

        // Assert
        assertNull(result);
    }

    @Test
    void treatsNumbersOfDifferentScaleAsEqual() {
        // Arrange
        Object expected = 1.0d;

        // Act
        String result = difference(expected, number("1"), false);

        // Assert
        assertNull(result);
    }

    @Test
    void reportsAKindMismatchAtTheRoot() {
        // Arrange
        Object expected = "text";

        // Act
        String result = difference(expected, number("1"), true);

        // Assert
        assertEquals("at $: expected string, got number", result);
    }

    @Test
    void reportsANullAgainstAnObjectAsAKindMismatch() {
        // Arrange
        Object expected = map("a", 1);

        // Act
        String result = difference(expected, null, true);

        // Assert
        assertNotNull(result);
        assertTrue(result.startsWith("at $: "));
        assertTrue(result.contains("object"));
        assertTrue(result.contains("null"));
    }

    @Test
    void reportsADifferingNumberWithItsPath() {
        // Arrange
        Object expected = map("n", 1);

        // Act
        String result = difference(expected, map("n", number("2")), true);

        // Assert
        assertEquals("at $.n: number differs", result);
    }

    @Test
    void reportsADifferingStringWithItsPath() {
        // Arrange
        Object expected = map("s", MARKER);

        // Act
        String result = difference(expected, map("s", "other"), true);

        // Assert
        assertEquals("at $.s: string differs", result);
    }

    @Test
    void reportsADifferingBooleanWithItsPath() {
        // Arrange
        Object expected = map("flag", true);

        // Act
        String result = difference(expected, map("flag", false), true);

        // Assert
        assertEquals("at $.flag: boolean differs", result);
    }

    @Test
    void reportsAListSizeMismatchWithBothCounts() {
        // Arrange
        Object expected = Arrays.asList(1, 2, 3);

        // Act
        String result = difference(expected, Arrays.asList(number("1")), true);

        // Assert
        assertEquals("at $: expected 3 elements, got 1", result);
    }

    @Test
    void reportsAMapSizeMismatchWithBothCounts() {
        // Arrange
        Object expected = map("a", 1, "b", 2);

        // Act
        String result = difference(expected, map("a", number("1")), false);

        // Assert
        assertEquals("at $: expected 2 keys, got 1", result);
    }

    @Test
    void reportsAMissingKeyWithItsPath() {
        // Arrange
        Object expected = map("a", 1, "b", 2);

        // Act
        String result = difference(expected, map("a", number("1"), "c", number("2")), false);

        // Assert
        assertEquals("at $.b: key is missing", result);
    }

    @Test
    void reportsTheIndexPathOfADifferingListElement() {
        // Arrange
        Object expected = map("items", Arrays.asList(1, 2, map("k", "v")));
        Object actual = map("items", Arrays.asList(number("1"), number("2"), map("k", "w")));

        // Act
        String result = difference(expected, actual, true);

        // Assert
        assertEquals("at $.items[2].k: string differs", result);
    }

    @Test
    void reportsTheFirstDifferenceOnlyWhenSeveralExist() {
        // Arrange
        Object expected = Arrays.asList(1, 2, 3);
        Object actual = Arrays.asList(number("1"), number("9"), number("8"));

        // Act
        String result = difference(expected, actual, true);

        // Assert
        assertEquals("at $[1]: number differs", result);
    }

    @Test
    void reportsAKeyOrderDifferenceInOrderedMode() {
        // Arrange
        Object expected = map("a", 1, "b", 2);
        Object actual = map("b", number("2"), "a", number("1"));

        // Act
        String result = difference(expected, actual, true);

        // Assert
        assertEquals("at $: key order differs at index 0", result);
    }

    @Test
    void ignoresKeyOrderInUnorderedMode() {
        // Arrange
        Object expected = map("a", 1, "b", 2);
        Object actual = map("b", number("2"), "a", number("1"));

        // Act
        String result = difference(expected, actual, false);

        // Assert
        assertNull(result);
    }

    @Test
    void keepsTheDifferingValueOutOfEveryDifferenceKind() {
        // Arrange
        Object expectedString = map("k", MARKER);
        Object actualString = map("k", MARKER + "-other");
        Object expectedList = Arrays.asList(MARKER, MARKER);
        Object actualList = Arrays.asList(MARKER);
        Object expectedKeys = map(MARKER, 1);
        Object actualKind = map("k", Arrays.asList(MARKER));

        // Act
        List<String> results = new ArrayList<>();
        results.add(difference(expectedString, actualString, true));
        results.add(difference(expectedList, actualList, true));
        results.add(difference(map("k", 1), map("k", MARKER), true));
        results.add(difference(map("k", MARKER), actualKind, true));
        results.add(difference(expectedKeys, map("x", number("1")), false));

        // Assert
        for (String text : results) {
            assertNotNull(text);
            assertTrue(text.startsWith("at $"));
            assertFalse(text.replace("$." + MARKER, "").contains(MARKER), text);
        }
        assertEquals("at $.k: string differs", results.get(0));
    }
}

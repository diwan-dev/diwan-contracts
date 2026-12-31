// --- about start ---
// desc: Proves the strict kit reader returns exact, ordered values for every accepted JSON form.
// outline: JsonReaderValuesTest, readsANumberAsTheExactBigDecimalOfItsText,
// readsNullTrueFalseAndStringsAsPlainValues, decodesEveryShortEscape,
// keepsARawSurrogatePairAsOneCodePoint,
// duplicateKeysKeepTheLastValueAtTheFirstPosition,
// emptyObjectAndEmptyArrayAreDistinctEmptyContainers
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonReaderValuesTest {
    private static final String BS = String.valueOf((char) 92);
    private static final String QUOTE = String.valueOf((char) 34);
    private static final int GRINNING_FACE = 0x1F600;
    private static final int EXPONENT_LIMIT = 10_000;

    private static Object read(String text) {
        return JsonReader.read(text).value();
    }

    private static String quoted(String body) {
        return QUOTE + body + QUOTE;
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678901234567890123", "1E+3", "-0", "0.1", "-12.50e-3", "0e0"})
    void readsANumberAsTheExactBigDecimalOfItsText(String text) {
        // Arrange
        BigDecimal expected = new BigDecimal(text);

        // Act
        Object value = read(text);

        // Assert
        BigDecimal actual = assertInstanceOf(BigDecimal.class, value);
        assertEquals(expected, actual);
    }

    @Test
    void keepsAllDigitsOfANumberBeyondDoublePrecision() {
        // Arrange
        String text = "12345678901234567890123";

        // Act
        BigDecimal value = assertInstanceOf(BigDecimal.class, read(text));

        // Assert
        assertEquals(text, value.toPlainString());
        assertNotEquals(Double.valueOf(1.2345678901234567E22), value);
    }

    @Test
    void readsPointOneAsADecimalNotAsTheNearestDouble() {
        // Arrange
        String text = "0.1";

        // Act
        BigDecimal value = assertInstanceOf(BigDecimal.class, read(text));

        // Assert
        assertEquals(1, value.unscaledValue().intValueExact());
        assertEquals(1, value.scale());
        assertNotEquals(new BigDecimal(0.1d), value);
    }

    @Test
    void readsAnExponentAtTheLimit() {
        // Arrange
        String text = "1e" + EXPONENT_LIMIT;

        // Act
        BigDecimal value = assertInstanceOf(BigDecimal.class, read(text));

        // Assert
        assertEquals(new BigDecimal(text), value);
        assertEquals(-EXPONENT_LIMIT, value.scale());
    }

    @Test
    void readsNullTrueFalseAndStringsAsPlainValues() {
        // Arrange
        String quotedText = quoted("hello");

        // Act
        Object nothing = read("null");
        Object yes = read("true");
        Object no = read("false");
        Object text = read(quotedText);

        // Assert
        assertNull(nothing);
        assertSame(Boolean.TRUE, yes);
        assertSame(Boolean.FALSE, no);
        assertEquals("hello", text);
    }

    @Test
    void readsAnObjectIntoALinkedHashMapWithTheKeyOrderOfTheText() {
        // Arrange
        String text = "{" + quoted("z") + ":1," + quoted("a") + ":2," + quoted("m") + ":3}";

        // Act
        Object value = read(text);

        // Assert
        Map<?, ?> map = assertInstanceOf(LinkedHashMap.class, value);
        assertEquals(List.of("z", "a", "m"), new ArrayList<Object>(map.keySet()));
        assertEquals(new BigDecimal("2"), map.get("a"));
    }

    @Test
    void readsAnArrayIntoAnArrayListWithTheOrderOfTheText() {
        // Arrange
        String text = "[3,1,2]";

        // Act
        Object value = read(text);

        // Assert
        List<?> list = assertInstanceOf(ArrayList.class, value);
        assertEquals(
                List.of(new BigDecimal("3"), new BigDecimal("1"), new BigDecimal("2")), list);
    }

    @Test
    void readsNestedMapsAndListsWithEveryValueType() {
        // Arrange
        String text = "{" + quoted("list") + ":[null,true," + quoted("s") + ",1.5,{}],"
                + quoted("map") + ":{" + quoted("k") + ":[]}}";

        // Act
        Object value = read(text);

        // Assert
        Map<?, ?> root = assertInstanceOf(LinkedHashMap.class, value);
        List<?> list = assertInstanceOf(ArrayList.class, root.get("list"));
        assertEquals(5, list.size());
        assertNull(list.get(0));
        assertEquals(Boolean.TRUE, list.get(1));
        assertEquals("s", list.get(2));
        assertEquals(new BigDecimal("1.5"), list.get(3));
        assertInstanceOf(LinkedHashMap.class, list.get(4));
        Map<?, ?> inner = assertInstanceOf(LinkedHashMap.class, root.get("map"));
        assertInstanceOf(ArrayList.class, inner.get("k"));
    }

    @Test
    void decodesEveryShortEscape() {
        // Arrange
        String text = quoted(BS + QUOTE + BS + BS + BS + "/" + BS + "b" + BS + "f" + BS + "n"
                + BS + "r" + BS + "t");

        // Act
        Object value = read(text);

        // Assert
        assertEquals("\"\\/\b\f\n\r\t", value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"00e9", "00E9", "00eA", "0041", "20aC"})
    void decodesAUnicodeEscapeWithHexDigitsInEitherCase(String hex) {
        // Arrange
        String text = quoted(BS + "u" + hex);
        char expected = (char) Integer.parseInt(hex, 16);

        // Act
        Object value = read(text);

        // Assert
        assertEquals(String.valueOf(expected), value);
    }

    @Test
    void keepsARawSurrogatePairAsOneCodePoint() {
        // Arrange
        String pair = new String(Character.toChars(GRINNING_FACE));

        // Act
        String value = assertInstanceOf(String.class, read(quoted(pair)));

        // Assert
        assertEquals(pair, value);
        assertEquals(2, value.length());
        assertEquals(1, value.codePointCount(0, value.length()));
        assertEquals(GRINNING_FACE, value.codePointAt(0));
    }

    @Test
    void decodesAnEscapedSurrogatePairIntoOneCodePoint() {
        // Arrange
        char[] pair = Character.toChars(GRINNING_FACE);
        String text = quoted(BS + "u" + Integer.toHexString(pair[0])
                + BS + "u" + Integer.toHexString(pair[1]));

        // Act
        String value = assertInstanceOf(String.class, read(text));

        // Assert
        assertEquals(new String(pair), value);
        assertEquals(1, value.codePointCount(0, value.length()));
        assertEquals(GRINNING_FACE, value.codePointAt(0));
    }

    @Test
    void rawAndEscapedSurrogatePairsReadAsEqualStrings() {
        // Arrange
        char[] pair = Character.toChars(GRINNING_FACE);
        String raw = quoted(new String(pair));
        String escaped = quoted(BS + "u" + Integer.toHexString(pair[0]).toUpperCase()
                + BS + "u" + Integer.toHexString(pair[1]).toUpperCase());

        // Act
        Object fromRaw = read(raw);
        Object fromEscaped = read(escaped);

        // Assert
        assertEquals(fromRaw, fromEscaped);
    }

    @Test
    void duplicateKeysKeepTheLastValueAtTheFirstPosition() {
        // Arrange
        String text = "{" + quoted("a") + ":1," + quoted("b") + ":2," + quoted("a") + ":3}";

        // Act
        Object value = read(text);

        // Assert
        Map<?, ?> map = assertInstanceOf(LinkedHashMap.class, value);
        assertEquals(List.of("a", "b"), new ArrayList<Object>(map.keySet()));
        assertEquals(new BigDecimal("3"), map.get("a"));
        assertEquals(new BigDecimal("2"), map.get("b"));
    }

    @Test
    void emptyObjectAndEmptyArrayAreDistinctEmptyContainers() {
        // Arrange
        String objectText = "{}";
        String arrayText = "[]";

        // Act
        Object object = read(objectText);
        Object array = read(arrayText);

        // Assert
        Map<?, ?> map = assertInstanceOf(LinkedHashMap.class, object);
        List<?> list = assertInstanceOf(ArrayList.class, array);
        assertTrue(map.isEmpty());
        assertTrue(list.isEmpty());
        assertNotEquals(object, array);
    }
}

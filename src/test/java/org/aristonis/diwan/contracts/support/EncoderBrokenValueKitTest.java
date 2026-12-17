// --- about start ---
// desc: Tests the values, shape, text and number rules of the JSON encoder kit: one broken
// encoder per rule fails exactly the checks that read the broken output, in every group.
// outline: EncoderBrokenValueKitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.aristonis.diwan.contracts.support.BrokenKitTables.allChecks;
import static org.aristonis.diwan.contracts.support.BrokenKitTables.assertEveryNamedCheckExists;
import static org.aristonis.diwan.contracts.support.BrokenKitTables.assertFailsExactly;
import static org.aristonis.diwan.contracts.support.BrokenKitTables.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Runs the whole encoder kit, locale check included, so the class holds the locale lock.
 */
@ResourceLock(Resources.LOCALE)
class EncoderBrokenValueKitTest {

    private static final String SPACE_AFTER_KEY = " ";
    private static final String PRETTY_SUFFIX = "!";
    private static final char ESCAPE_START = (char) 0x5C;
    private static final char UNICODE_ESCAPE_LETTER = 'u';
    private static final int UNICODE_ESCAPE_LENGTH = 6;
    private static final int HEX_RADIX = 16;
    private static final int FIRST_PRINTABLE = 0x20;
    private static final char SURROGATE_SUBSTITUTE = '?';

    /** One row per broken encoder; later groups append their rows to the end of this list. */
    static Stream<Arguments> brokenEncoders() {
        // Each set below is read from the nine check groups, in compact and pretty mode and at
        // the top, map and list places, against the one step the broken encoder changes.
        return Stream.of(
                row("sorts keys", SortsKeys::new,
                        "encoder.values.mapAndList", "encoder.values.arrayableWritten",
                        "encoder.shape.mapOrderKept", "encoder.shape.numericLookingKeysKeepOrder",
                        "encoder.shape.falsyValuesWritten", "encoder.shape.compactHasNoWhitespace",
                        "encoder.shape.prettyHasWhitespaceSameValue", "encoder.text.emptyKeyKept",
                        "encoder.thread.failuresAcrossThreads"),
                // nullAtTop writes null in a one-entry map, so the dropped entry shows there.
                row("drops a null map value", DropsNullMapValue::new,
                        "encoder.values.nullAtTop", "encoder.values.mapAndList",
                        "encoder.shape.mapOrderKept", "encoder.shape.falsyValuesWritten"),
                // The innermost arrayable of the depth chain has an empty map.
                row("writes an empty map as a list", WritesEmptyMapAsList::new,
                        "encoder.values.mapAndList", "encoder.shape.emptyMapAndEmptyListDiffer",
                        "encoder.shape.falsyValuesWritten", "encoder.shape.compactHasNoWhitespace",
                        "encoder.shape.prettyHasWhitespaceSameValue",
                        "encoder.depth.arrayableAtLimitWritten"),
                row("Arrayable wins over Jsonable", ArrayableWinsOverJsonable::new,
                        "encoder.values.jsonableWinsOverArrayable"),
                // It calls toJson() without the encoder, so the encoder-passing check fails too.
                row("reformats the Jsonable text", ReformatsJsonableText::new,
                        "encoder.values.jsonableTextAsIs",
                        "encoder.values.encoderPassesItselfToNestedJsonable"),
                row("compact output adds spaces", SpacesAfterKeys::new,
                        "encoder.shape.compactHasNoWhitespace"),
                // The mark lands on every string value in pretty mode: each check that reads a
                // string value back in pretty form fails, the write after a failure included.
                row("pretty output differs in value", PrettyChangesStrings::new,
                        "encoder.values.stringAndBooleanAtTop", "encoder.values.mapAndList",
                        "encoder.values.arrayableWritten", "encoder.shape.mapOrderKept",
                        "encoder.shape.zeroOneTwoKeysStayObject",
                        "encoder.shape.falsyValuesWritten", "encoder.shape.compactHasNoWhitespace",
                        "encoder.shape.prettyHasWhitespaceSameValue",
                        "encoder.text.specialTextInValueAndKey",
                        "encoder.text.controlQuoteBackslashEscaped",
                        "encoder.text.lineSeparatorsReadBack", "encoder.text.surrogatePairKept",
                        "encoder.text.emptyKeyKept", "encoder.failure.usableAfterFailure",
                        "encoder.depth.restoredAfterFailure",
                        "encoder.locale.numbersAndEscapesIgnoreLocale"),
                row("widens a Float to a double", WidensFloats::new,
                        "encoder.number.floatKeepsShortDecimal"),
                row("leaves a control character unescaped", LeavesControlsUnescaped::new,
                        "encoder.text.specialTextInValueAndKey",
                        "encoder.text.controlQuoteBackslashEscaped",
                        "encoder.thread.sameResultsAcrossThreads",
                        "encoder.thread.failuresAcrossThreads",
                        "encoder.locale.numbersAndEscapesIgnoreLocale"),
                row("drops an empty key", DropsEmptyKey::new,
                        "encoder.text.emptyKeyKept"),
                row("splits a valid surrogate pair", SplitsSurrogatePair::new,
                        "encoder.text.surrogatePairKept"),
                row("writes longs through a double", WritesLongsAsDouble::new,
                        "encoder.values.integralNumbers", "encoder.number.longExtremes",
                        "encoder.number.beyondDoublePrecision"),
                row("writes keys 0 to n-1 as a list", WritesZeroKeysAsList::new,
                        "encoder.shape.zeroOneTwoKeysStayObject"),
                row("checks Map and List before Jsonable and Arrayable",
                        MapAndListBeforeJsonable::new,
                        "encoder.values.listJsonableWritesItsOwnText",
                        "encoder.values.mapJsonableWritesItsOwnText",
                        "encoder.values.mapArrayableWritesItsToMap",
                        "encoder.values.listArrayableWritesItsToMap"),
                row("writes a Jsonable number as a number", NumberJsonableAsNumber::new,
                        "encoder.values.numberJsonableWritesItsOwnText"),
                row("calls toJson without the encoder", CallsToJsonWithoutEncoder::new,
                        "encoder.values.encoderPassesItselfToNestedJsonable"),
                // A BigDecimal through a double keeps every sample's value, so only the
                // BigInteger samples beyond 2^53 fail.
                row("writes BigInteger and BigDecimal through a double", BigNumbersAsDouble::new,
                        "encoder.values.integralNumbers", "encoder.number.beyondDoublePrecision",
                        "encoder.number.bigIntegerBeyondLong"),
                row("accepts a lone surrogate in a key", AcceptsLoneSurrogateKey::new,
                        "encoder.failure.loneSurrogate"),
                // The float of 1.7976931348623157E308 is infinite, so the max sample fails.
                row("writes a Double through a Float", WritesDoublesAsFloat::new,
                        "encoder.number.doublesKeepTheirValue"),
                // Only the BigDecimal samples turn into strings; every other number is intact.
                row("writes a BigDecimal as a string", WritesBigDecimalAsString::new,
                        "encoder.values.decimalNumbers", "encoder.number.bigDecimalExponent",
                        "encoder.number.beyondDoublePrecision",
                        "encoder.number.numbersAreUnquoted",
                        "encoder.locale.numbersAndEscapesIgnoreLocale"),
                // The compact form is intact, so only the checks that read the pretty form fail.
                row("pretty form writes a Jsonable with toString", PrettyWritesJsonableAsText::new,
                        "encoder.values.jsonableWritten",
                        "encoder.values.jsonableWinsOverArrayable",
                        "encoder.values.listJsonableWritesItsOwnText",
                        "encoder.values.mapJsonableWritesItsOwnText",
                        "encoder.values.numberJsonableWritesItsOwnText",
                        "encoder.failure.nullJsonableTextFails",
                        "encoder.failure.userExceptionPassesThrough",
                        "encoder.depth.restoredAfterFailure"),
                row("refuses negative zero as not finite", RefusesNegativeZero::new,
                        "encoder.number.negativeZero"));
    }

    @Test
    void everyNamedCheckExistsInTheKit() {
        assertEveryNamedCheckExists(brokenEncoders());
    }

    @Test
    void referenceEncoderPassesEveryCheck() {
        // Arrange
        List<ContractCheck> checks = allChecks(ReferenceJsonEncoder::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(!checks.isEmpty());
        assertEquals(Collections.emptySet(), failed);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenEncoders")
    void brokenEncoderFailsExactlyTheChecksItBreaks(
            String label, Set<String> expected, Supplier<ReferenceJsonEncoder> factory) {
        assertFailsExactly(expected, factory);
    }

    /** Writes the entries of a map ordered by key; maps with a non-String key are untouched. */
    private static class SortsKeys extends ReferenceJsonEncoder {
        @Override
        protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
            for (Object key : map.keySet()) {
                if (!(key instanceof String)) {
                    super.writeMap(out, map, indent);
                    return;
                }
            }
            Map<String, Object> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                sorted.put((String) entry.getKey(), entry.getValue());
            }
            super.writeMap(out, sorted, indent);
        }
    }

    /** Leaves out every map entry whose value is null. */
    private static class DropsNullMapValue extends ReferenceJsonEncoder {
        @Override
        protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
            Map<Object, Object> kept = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getValue() != null) {
                    kept.put(entry.getKey(), entry.getValue());
                }
            }
            super.writeMap(out, kept, indent);
        }
    }

    /** Writes a map with no entries as an empty array. */
    private static class WritesEmptyMapAsList extends ReferenceJsonEncoder {
        @Override
        protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
            if (map.isEmpty()) {
                writeList(out, Collections.emptyList(), indent);
                return;
            }
            super.writeMap(out, map, indent);
        }
    }

    /** Writes a value that is both Arrayable and Jsonable through its Arrayable map. */
    private static class ArrayableWinsOverJsonable extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Arrayable)) {
                super.writeValue(out, value, indent);
                return;
            }
            Map<?, ?> map = ((Arrayable<?, ?>) value).toMap();
            if (map == null) {
                throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
            }
            depthEnter();
            try {
                writeMap(out, map, indent);
            } finally {
                depthLeave();
            }
        }
    }

    /** Writes the text of a Jsonable without the whitespace outside its strings. */
    private static class ReformatsJsonableText extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Jsonable)) {
                super.writeValue(out, value, indent);
                return;
            }
            String text = ((Jsonable) value).toJson();
            if (text == null) {
                throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
            }
            out.append(withoutBlanksOutsideStrings(text));
        }

        private static String withoutBlanksOutsideStrings(String text) {
            StringBuilder kept = new StringBuilder();
            boolean isInString = false;
            boolean isEscaped = false;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (isInString) {
                    if (isEscaped) {
                        isEscaped = false;
                    } else if (c == '\\') {
                        isEscaped = true;
                    } else {
                        isInString = c != '"';
                    }
                    kept.append(c);
                } else if (!Character.isWhitespace(c)) {
                    isInString = c == '"';
                    kept.append(c);
                }
            }
            return kept.toString();
        }
    }

    /** Writes a space after every map key, so the compact text holds whitespace. */
    private static class SpacesAfterKeys extends ReferenceJsonEncoder {
        @Override
        protected void writeKey(StringBuilder out, Object key) {
            super.writeKey(out, key);
            out.append(SPACE_AFTER_KEY);
        }
    }

    /** Appends a mark to every string value, in the pretty form only. */
    private static class PrettyChangesStrings extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (indent >= 0 && value instanceof String) {
                super.writeValue(out, value + PRETTY_SUFFIX, indent);
                return;
            }
            super.writeValue(out, value, indent);
        }
    }

    /** Writes a Float as the double it widens to, so 0.1f becomes a long decimal. */
    private static class WidensFloats extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (number instanceof Float) {
                super.writeNumber(out, Double.valueOf(number.floatValue()));
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Writes every character below U+0020 as itself instead of as an escape. */
    private static class LeavesControlsUnescaped extends ReferenceJsonEncoder {
        @Override
        protected void writeString(StringBuilder out, String text) {
            StringBuilder escaped = new StringBuilder();
            super.writeString(escaped, text);
            out.append(withControlsRaw(escaped));
        }

        private static String withControlsRaw(CharSequence escaped) {
            StringBuilder raw = new StringBuilder(escaped.length());
            int i = 0;
            while (i < escaped.length()) {
                char c = escaped.charAt(i);
                if (c != ESCAPE_START || i + 1 >= escaped.length()) {
                    raw.append(c);
                    i++;
                } else if (escaped.charAt(i + 1) == UNICODE_ESCAPE_LETTER) {
                    int code = Integer.parseInt(
                            escaped.subSequence(i + 2, i + UNICODE_ESCAPE_LENGTH).toString(),
                            HEX_RADIX);
                    raw.append(code < FIRST_PRINTABLE ? (char) code : ESCAPE_START);
                    i += code < FIRST_PRINTABLE ? UNICODE_ESCAPE_LENGTH : 1;
                } else {
                    raw.append(c).append(escaped.charAt(i + 1));
                    i += 2;
                }
            }
            return raw.toString();
        }
    }

    /** Leaves out every map entry whose key is the empty string. */
    private static class DropsEmptyKey extends ReferenceJsonEncoder {
        @Override
        protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
            Map<Object, Object> kept = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!"".equals(entry.getKey())) {
                    kept.put(entry.getKey(), entry.getValue());
                }
            }
            super.writeMap(out, kept, indent);
        }
    }

    /**
     * Replaces both halves of a valid surrogate pair with a substitute; a lone or reversed
     * surrogate is still refused.
     */
    private static class SplitsSurrogatePair extends ReferenceJsonEncoder {
        @Override
        protected void writeString(StringBuilder out, String text) {
            super.writeString(new StringBuilder(), text);
            StringBuilder substituted = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                substituted.append(Character.isSurrogate(c) ? SURROGATE_SUBSTITUTE : c);
            }
            super.writeString(out, substituted.toString());
        }
    }

    /** Writes a Long through its double value, so a long beyond 2^53 loses digits. */
    private static class WritesLongsAsDouble extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (number instanceof Long) {
                super.writeNumber(out, Double.valueOf(number.doubleValue()));
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Writes a non-empty map whose keys are 0, 1, 2 and so on, in order, as an array. */
    private static class WritesZeroKeysAsList extends ReferenceJsonEncoder {
        @Override
        protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
            if (!hasKeysFromZero(map)) {
                super.writeMap(out, map, indent);
                return;
            }
            writeList(out, new ArrayList<Object>(map.values()), indent);
        }

        private static boolean hasKeysFromZero(Map<?, ?> map) {
            if (map.isEmpty()) {
                return false;
            }
            int expected = 0;
            for (Object key : map.keySet()) {
                if (!String.valueOf(expected).equals(key)) {
                    return false;
                }
                expected++;
            }
            return true;
        }
    }

    /** Writes a Map or a List as its content before it looks at Jsonable or Arrayable. */
    private static class MapAndListBeforeJsonable extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Map || value instanceof List)) {
                super.writeValue(out, value, indent);
                return;
            }
            depthEnter();
            try {
                if (value instanceof Map) {
                    writeMap(out, (Map<?, ?>) value, indent);
                } else {
                    writeList(out, (List<?>) value, indent);
                }
            } finally {
                depthLeave();
            }
        }
    }

    /** Writes a value that is both a Number and a Jsonable through its double value. */
    private static class NumberJsonableAsNumber extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (value instanceof Number && value instanceof Jsonable) {
                writeNumber(out, Double.valueOf(((Number) value).doubleValue()));
                return;
            }
            super.writeValue(out, value, indent);
        }
    }

    /** Places the text of a Jsonable from toJson() and never hands it the encoder. */
    private static class CallsToJsonWithoutEncoder extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Jsonable)) {
                super.writeValue(out, value, indent);
                return;
            }
            String text = ((Jsonable) value).toJson();
            if (text == null) {
                throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
            }
            out.append(text);
        }
    }

    /** Writes a BigInteger and a BigDecimal through their double value. */
    private static class BigNumbersAsDouble extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (number instanceof BigInteger || number instanceof BigDecimal) {
                super.writeNumber(out, Double.valueOf(number.doubleValue()));
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Replaces a lone or reversed surrogate in a map key with a substitute, never refusing it. */
    private static class AcceptsLoneSurrogateKey extends ReferenceJsonEncoder {
        @Override
        protected void writeKey(StringBuilder out, Object key) {
            if (key instanceof String) {
                super.writeKey(out, withoutLoneSurrogates((String) key));
                return;
            }
            super.writeKey(out, key);
        }

        private static String withoutLoneSurrogates(String text) {
            StringBuilder kept = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                boolean isPair = Character.isHighSurrogate(c) && i + 1 < text.length()
                        && Character.isLowSurrogate(text.charAt(i + 1));
                if (isPair) {
                    kept.append(c).append(text.charAt(i + 1));
                    i++;
                } else {
                    kept.append(Character.isSurrogate(c) ? SURROGATE_SUBSTITUTE : c);
                }
            }
            return kept.toString();
        }
    }

    /** Writes a Double through a Float, so a double beyond the float range becomes infinite. */
    private static class WritesDoublesAsFloat extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (number instanceof Double) {
                super.writeNumber(out, Float.valueOf(number.floatValue()));
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Writes a BigDecimal as a quoted string, so its digits are kept but it is no number. */
    private static class WritesBigDecimalAsString extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (number instanceof BigDecimal) {
                writeString(out, number.toString());
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Writes a Jsonable as the quoted toString of the object in the pretty form only. */
    private static class PrettyWritesJsonableAsText extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (indent >= 0 && value instanceof Jsonable) {
                writeString(out, value.toString());
                return;
            }
            super.writeValue(out, value, indent);
        }
    }

    /**
     * Reads a negative infinite reciprocal as a not finite value, so a negative zero is refused.
     */
    private static class RefusesNegativeZero extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            boolean isFloating = number instanceof Double || number instanceof Float;
            if (isFloating && 1.0 / number.doubleValue() == Double.NEGATIVE_INFINITY) {
                throw new DiwanContractsJsonNotFiniteException();
            }
            super.writeNumber(out, number);
        }
    }
}

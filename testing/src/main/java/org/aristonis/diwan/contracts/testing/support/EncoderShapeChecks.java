// --- about start ---
// desc: The checks of the JSON encoder output shape: key order, empty containers, falsy values,
// compact and pretty text.
// outline: EncoderShapeChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the shape of the text a JSON encoder writes: the order of map keys, the
 * difference between an empty map and an empty list, the values that are present but falsy,
 * and the compact and pretty forms.
 *
 * <p>Every check builds a fresh encoder from the factory, reads the written text back with the
 * strict kit reader and compares the parsed value, never the text. Failure texts name the check
 * and a path or a kind, never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderShapeChecks {

    private static final String GROUP = "shape";
    private static final String KEY_B = "b";
    private static final String KEY_A = "a";
    private static final String KEY_C = "c";
    private static final String KEY_TEN = "10";
    private static final String KEY_TWO = "2";
    private static final String KEY_ONE = "1";
    private static final String KEY_ZERO = "0";
    private static final String SAMPLE_TEXT = "x y";
    private static final String EMPTY_TEXT = "";
    private static final double ZERO_DECIMAL = 0.0d;

    private EncoderShapeChecks() {}

    /**
     * Builds the shape checks of a JSON encoder.
     *
     * @param factory the supplier of a fresh encoder for each check
     * @return an unmodifiable list of the shape checks, in a fixed order
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("mapOrderKept", () -> mapOrderKept(factory)));
        checks.add(check("numericLookingKeysKeepOrder", () -> numericLookingKeys(factory)));
        checks.add(check("zeroOneTwoKeysStayObject", () -> zeroOneTwoKeys(factory)));
        checks.add(check("emptyMapAndEmptyListDiffer", () -> emptyMapAndEmptyList(factory)));
        checks.add(check("falsyValuesWritten", () -> falsyValuesWritten(factory)));
        checks.add(check("compactHasNoWhitespace", () -> compactHasNoWhitespace(factory)));
        checks.add(check("prettyHasWhitespaceSameValue", () -> prettySameValue(factory)));
        checks.add(check("neverReturnsNull", () -> neverReturnsNull(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderKit.name(GROUP, rule), body);
    }

    private static void mapOrderKept(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "mapOrderKept");
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put(KEY_C, Boolean.TRUE);
        inner.put(KEY_A, SAMPLE_TEXT);
        inner.put(KEY_B, null);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(KEY_B, Integer.valueOf(1));
        map.put(KEY_A, inner);
        map.put(KEY_C, Boolean.FALSE);
        EncoderKit.sameEverywhere(factory, name, map, map);
    }

    private static void numericLookingKeys(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "numericLookingKeysKeepOrder");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(KEY_TEN, Integer.valueOf(1));
        map.put(KEY_TWO, Integer.valueOf(2));
        map.put(KEY_ONE, Integer.valueOf(3));
        EncoderKit.sameEverywhere(factory, name, map, map);
        List<Object> list = new ArrayList<>();
        list.add(map);
        EncoderKit.sameEverywhere(factory, name + " (in a list)", list, list);
    }

    private static void zeroOneTwoKeys(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "zeroOneTwoKeysStayObject");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(KEY_ZERO, SAMPLE_TEXT);
        map.put(KEY_ONE, SAMPLE_TEXT);
        map.put(KEY_TWO, SAMPLE_TEXT);
        for (boolean pretty : new boolean[] {false, true}) {
            Object actual = JsonReader.read(encodeEither(factory, map, pretty)).value();
            Verify.isTrue(actual instanceof Map, name + " (top level" + modeLabel(pretty)
                    + "): at $: keys 0, 1, 2 must stay an object");
        }
        EncoderKit.sameEverywhere(factory, name, map, map);
    }

    private static void emptyMapAndEmptyList(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "emptyMapAndEmptyListDiffer");
        for (boolean pretty : new boolean[] {false, true}) {
            emptyPairDiffers(factory, name + " (top level" + modeLabel(pretty) + ")", pretty);
        }
        Map<String, Object> both = new LinkedHashMap<>();
        both.put(KEY_A, new LinkedHashMap<String, Object>());
        both.put(KEY_B, new ArrayList<Object>());
        EncoderKit.sameEverywhere(factory, name + " (side by side)", both, both);
    }

    private static void emptyPairDiffers(
            Supplier<? extends JsonEncoder> factory, String label, boolean pretty) {
        Object emptyMap = JsonReader.read(
                encodeEither(factory, new LinkedHashMap<String, Object>(), pretty)).value();
        Object emptyList = JsonReader.read(
                encodeEither(factory, new ArrayList<Object>(), pretty)).value();
        Verify.isTrue(emptyMap instanceof Map && ((Map<?, ?>) emptyMap).isEmpty(),
                label + ": at $: an empty map must read as an empty object");
        Verify.isTrue(emptyList instanceof List && ((List<?>) emptyList).isEmpty(),
                label + ": at $: an empty list must read as an empty array");
        Verify.isTrue(!emptyMap.equals(emptyList),
                label + ": at $: an empty map and an empty list must differ");
    }

    private static String encodeEither(
            Supplier<? extends JsonEncoder> factory, Object value, boolean pretty) {
        return pretty ? EncoderKit.encodePretty(factory, value)
                : EncoderKit.encode(factory, value);
    }

    private static String modeLabel(boolean pretty) {
        return pretty ? ", pretty" : "";
    }

    private static void falsyValuesWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "falsyValuesWritten");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("emptyString", EMPTY_TEXT);
        map.put("zero", Integer.valueOf(0));
        map.put("zeroDecimal", Double.valueOf(ZERO_DECIMAL));
        map.put("false", Boolean.FALSE);
        map.put("null", null);
        map.put("emptyList", new ArrayList<Object>());
        map.put("emptyMap", new LinkedHashMap<String, Object>());
        EncoderKit.sameEverywhere(factory, name, map, map);
    }

    private static void compactHasNoWhitespace(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "compactHasNoWhitespace");
        Object sample = nestedRow();
        EncoderKit.sameEverywhere(factory, name, sample, sample);
        JsonRead read = JsonReader.read(EncoderKit.encode(factory, sample));
        Verify.isTrue(!read.hasWhitespaceOutsideStrings(),
                name + " (nested row): at $: encode must have no whitespace outside strings");
        EncoderKit.compare(name + " (nested row)", sample, read.value());
    }

    private static void prettySameValue(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "prettyHasWhitespaceSameValue");
        Object sample = nestedRow();
        EncoderKit.sameEverywhere(factory, name, sample, sample);
        JsonRead read = JsonReader.read(EncoderKit.encodePretty(factory, sample));
        Verify.isTrue(read.hasWhitespaceOutsideStrings(),
                name + " (nested row): at $: encodePretty must have whitespace");
        EncoderKit.compare(name + " (nested row)", sample, read.value());
    }

    private static void neverReturnsNull(Supplier<? extends JsonEncoder> factory) {
        Object[] samples = {null, SAMPLE_TEXT, new LinkedHashMap<String, Object>(),
            new ArrayList<Object>(), nestedRow()};
        for (Object sample : samples) {
            for (String place : EncoderKit.PLACES) {
                EncoderKit.encode(factory, EncoderKit.wrap(place, sample));
                EncoderKit.encodePretty(factory, EncoderKit.wrap(place, sample));
            }
        }
    }

    private static Object nestedRow() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put(KEY_B, Boolean.TRUE);
        inner.put(KEY_A, SAMPLE_TEXT);
        List<Object> list = new ArrayList<>();
        list.add(Integer.valueOf(1));
        list.add(SAMPLE_TEXT);
        list.add(inner);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put(KEY_A, list);
        row.put(KEY_B, new LinkedHashMap<String, Object>());
        row.put(KEY_C, SAMPLE_TEXT);
        return row;
    }
}

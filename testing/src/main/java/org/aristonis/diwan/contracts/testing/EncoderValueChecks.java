// --- about start ---
// desc: The checks of the JSON encoder value rules: the accepted types, Arrayable and Jsonable.
// outline: EncoderValueChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.JsonEncoder;

/**
 * The checks of the value rules of a JSON encoder: which values it writes, and how it writes an
 * {@code Arrayable} and a {@code Jsonable} at the top level, in a map and in a list, in the
 * compact and the pretty form.
 *
 * <p>Every check builds a fresh encoder from the factory, reads the written text back with the
 * strict kit reader and compares the parsed value, never the text, except for the one check
 * that proves a {@code Jsonable} text is placed unchanged. Failure texts name the check and a
 * place or a path, never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderValueChecks {

    private static final String GROUP = "values";
    private static final String NULL_TEXT = "null";
    private static final String SAMPLE_TEXT = "text";
    private static final long BEYOND_LONG = Long.MAX_VALUE;
    private static final int SAMPLE_INT = 42;
    private static final int SAMPLE_SHORT = 300;
    private static final int SAMPLE_BYTE = -7;
    private static final String BIG_DIGITS = "123456789012345678901234567890";
    private static final String BIG_DECIMAL_TEXT = "12.50";
    private static final double SAMPLE_DOUBLE = 1.5d;
    private static final float SAMPLE_FLOAT = 1.5f;
    private static final double NEGATIVE_DOUBLE = -0.25d;
    private static final int NINE = 9;

    private EncoderValueChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an encoder; each check builds its own
     * @return an unmodifiable list of the fifteen value checks, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("nullAtTop", () -> nullAtTop(factory)));
        checks.add(check("stringAndBooleanAtTop", () -> stringAndBooleanAtTop(factory)));
        checks.add(check("integralNumbers", () -> integralNumbers(factory)));
        checks.add(check("decimalNumbers", () -> decimalNumbers(factory)));
        checks.add(check("mapAndList", () -> mapAndList(factory)));
        checks.add(check("arrayableWritten", () -> arrayableWritten(factory)));
        checks.add(check("jsonableWritten", () -> jsonableWritten(factory)));
        checks.add(check("jsonableTextAsIs", () -> jsonableTextAsIs(factory)));
        checks.add(check("jsonableWinsOverArrayable", () -> jsonableWinsOverArrayable(factory)));
        checks.add(check("listJsonableWritesItsOwnText", () -> listJsonable(factory)));
        checks.add(check("mapJsonableWritesItsOwnText", () -> mapJsonable(factory)));
        checks.add(check("mapArrayableWritesItsToMap", () -> mapArrayable(factory)));
        checks.add(check("listArrayableWritesItsToMap", () -> listArrayable(factory)));
        checks.add(check("numberJsonableWritesItsOwnText", () -> numberJsonable(factory)));
        checks.add(check("encoderPassesItselfToNestedJsonable", () -> passesItself(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderChecks.name(GROUP, rule), body);
    }

    private static void nullAtTop(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "nullAtTop");
        String text = EncoderChecks.encode(factory, null);
        Verify.isTrue(NULL_TEXT.equals(text), "encode of null must give the text null");
        String pretty = EncoderChecks.encodePretty(factory, null);
        Verify.isTrue(NULL_TEXT.equals(pretty), "encodePretty of null must give the text null");
        EncoderChecks.sameEverywhere(factory, name, null, null);
    }

    private static void stringAndBooleanAtTop(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "stringAndBooleanAtTop");
        EncoderChecks.sameEverywhere(factory, name, SAMPLE_TEXT, SAMPLE_TEXT);
        EncoderChecks.sameEverywhere(factory, name, "", "");
        EncoderChecks.sameEverywhere(factory, name, Boolean.TRUE, Boolean.TRUE);
        EncoderChecks.sameEverywhere(factory, name, Boolean.FALSE, Boolean.FALSE);
    }

    private static void integralNumbers(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "integralNumbers");
        List<Object> samples = new ArrayList<>();
        samples.add(Byte.valueOf((byte) SAMPLE_BYTE));
        samples.add(Short.valueOf((short) SAMPLE_SHORT));
        samples.add(Integer.valueOf(SAMPLE_INT));
        samples.add(Integer.valueOf(0));
        samples.add(Long.valueOf(BEYOND_LONG));
        samples.add(Long.valueOf(Long.MIN_VALUE));
        samples.add(new BigInteger(BIG_DIGITS));
        samples.add(new BigInteger(BIG_DIGITS).negate());
        for (Object sample : samples) {
            EncoderChecks.sameEverywhere(factory, name, sample, sample);
        }
    }

    private static void decimalNumbers(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "decimalNumbers");
        List<Object> samples = new ArrayList<>();
        samples.add(new BigDecimal(BIG_DECIMAL_TEXT));
        samples.add(new BigDecimal(BIG_DECIMAL_TEXT).negate());
        samples.add(Double.valueOf(SAMPLE_DOUBLE));
        samples.add(Double.valueOf(NEGATIVE_DOUBLE));
        samples.add(Float.valueOf(SAMPLE_FLOAT));
        for (Object sample : samples) {
            EncoderChecks.sameEverywhere(factory, name, sample, sample);
        }
    }

    private static void mapAndList(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "mapAndList");
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("z", Boolean.TRUE);
        inner.put("a", null);
        List<Object> list = new ArrayList<>();
        list.add(SAMPLE_TEXT);
        list.add(Integer.valueOf(SAMPLE_INT));
        list.add(null);
        list.add(inner);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("m", list);
        map.put("b", new ArrayList<Object>());
        map.put("a", new LinkedHashMap<String, Object>());
        EncoderChecks.sameEverywhere(factory, name, map, map);
        EncoderChecks.sameEverywhere(factory, name, list, list);
        EncoderChecks.sameEverywhere(factory, name, new LinkedHashMap<String, Object>(),
                new LinkedHashMap<String, Object>());
        EncoderChecks.sameEverywhere(factory, name, new ArrayList<Object>(),
                new ArrayList<Object>());
    }

    private static void arrayableWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "arrayableWritten");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("s", SAMPLE_TEXT);
        data.put("n", Integer.valueOf(SAMPLE_INT));
        data.put("l", new ArrayList<Object>(Collections.singletonList(Boolean.TRUE)));
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.SampleArrayable(data), data);
    }

    private static void jsonableWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "jsonableWritten");
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("a", Integer.valueOf(1));
        Object value = new EncoderSamples.SampleJsonable(compactObject());
        EncoderChecks.sameEverywhere(factory, name, value, expected);
    }

    private static void jsonableTextAsIs(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "jsonableTextAsIs");
        String raw = spacedText();
        Object value = new EncoderSamples.SampleJsonable(raw);
        for (String place : EncoderChecks.PLACES) {
            String text = EncoderChecks.encode(factory, EncoderChecks.wrap(place, value));
            Verify.isTrue(text.contains(raw),
                    name + " (" + place + "): the Jsonable text was not placed unchanged");
        }
    }

    private static void jsonableWinsOverArrayable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "jsonableWinsOverArrayable");
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("j", Integer.valueOf(1));
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.Both(), expected);
    }

    private static void listJsonable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "listJsonableWritesItsOwnText");
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.ListJsonable(),
                Collections.singletonList(Integer.valueOf(NINE)));
    }

    private static void mapJsonable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "mapJsonableWritesItsOwnText");
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("j", Integer.valueOf(1));
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.MapJsonable(), expected);
    }

    private static void mapArrayable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "mapArrayableWritesItsToMap");
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.MapArrayable(),
                shownOnly());
    }

    private static void listArrayable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "listArrayableWritesItsToMap");
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.ListArrayable(),
                shownOnly());
    }

    private static void numberJsonable(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "numberJsonableWritesItsOwnText");
        EncoderChecks.sameEverywhere(factory, name, new EncoderSamples.NumberJsonable(),
                Collections.singletonList(Integer.valueOf(NINE)));
    }

    private static Map<String, Object> shownOnly() {
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put(EncoderSamples.SHOWN_KEY, Integer.valueOf(1));
        return expected;
    }

    private static void passesItself(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "encoderPassesItselfToNestedJsonable");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        for (String place : EncoderChecks.PLACES) {
            EncoderSamples.EncoderSeeingJsonable sample =
                    new EncoderSamples.EncoderSeeingJsonable();
            Object written = JsonReader.read(encoder.encode(EncoderChecks.wrap(place, sample)))
                    .value();
            String label = name + " (" + place + ")";
            Verify.isTrue(sample.seen() == encoder,
                    label + ": toJson did not receive the encoder that wrote it");
            EncoderChecks.compare(label, EncoderChecks.wrap(place, Integer.valueOf(1)), written);
        }
    }

    private static String compactObject() {
        return new StringBuilder().append('{').append('"').append('a').append('"')
                .append(':').append('1').append('}').toString();
    }

    /** Builds a valid text whose spaces, exponent and escape a re-writer would change. */
    private static String spacedText() {
        return new StringBuilder("{ \"a\" : [ 1.50 , 2e1 , \"x")
                .append('\\').append("n\" ] , \"b\" : null }").toString();
    }
}

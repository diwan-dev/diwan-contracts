// --- about start ---
// desc: Shared constants and helpers of the JSON encoder check groups: names, the depth limit
// read from the encoder, deep lists, lone surrogate samples, the encode and expected-failure
// calls, and the compare-by-value calls.
// outline: EncoderChecks, readLimit, requireLimit, encode, encodePretty, expectFail,
// expectPrettyFail, failThenWrite, deepList, loneSurrogates, wrap, same, samePretty, samePlaces,
// sameTop, sameEverywhere, compare, expectNoValueEverywhere
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.JsonEncoder;

/**
 * The constants and helpers that the JSON encoder check groups share, kept in one place so no
 * group repeats them.
 *
 * <p>Every group class of the encoder kit exposes {@code static List<ContractCheck> of(
 * Supplier<? extends JsonEncoder> factory)}. Each check builds its own encoder from the factory,
 * so no check sees the state another check left behind. Failure texts name the check, a path or a
 * class and never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread; the
 * helpers are as safe as the factory they receive.
 */
final class EncoderChecks {

    /** The prefix every encoder check name starts with, up to the group. */
    static final String PREFIX = "encoder.";

    /** The name of the thing under test, used in failure texts. */
    static final String ENCODER = "JSON encoder";

    /** The deepest limit the depth checks build a value for; a larger limit fails the checks. */
    static final int MAX_CHECKED_DEPTH = 1024;

    /** The nested calls a re-entrant check makes beyond the limit of the encoder under test. */
    static final int REENTRANT_MARGIN = 100;

    /** The number of threads a concurrency check runs. */
    static final int THREAD_COUNT = 8;

    /** The number of encodes each thread of a concurrency check makes. */
    static final int THREAD_SAMPLES = 100;

    /** The name of the one check that changes the default locale. */
    static final String LOCALE_CHECK = "encoder.locale.numbersAndEscapesIgnoreLocale";

    /** A high surrogate with no low surrogate after it. */
    static final String LONE_HIGH = String.valueOf((char) 0xD83D);

    /** A low surrogate with no high surrogate before it. */
    static final String LONE_LOW = String.valueOf((char) 0xDE00);

    /** A low surrogate followed by a high surrogate, the pair in the wrong order. */
    static final String REVERSED_PAIR = LONE_LOW + LONE_HIGH;

    /** The place name of a value written alone, at the top. */
    static final String PLACE_TOP = "top level";

    /** The place name of a value written as the entry of a map. */
    static final String PLACE_MAP = "map";

    /** The place name of a value written as the element of a list. */
    static final String PLACE_LIST = "list";

    /** The three places, in the order the checks walk them: top, in a map, in a list. */
    static final List<String> PLACES =
            Collections.unmodifiableList(Arrays.asList(PLACE_TOP, PLACE_MAP, PLACE_LIST));

    /** The key a value gets when it is wrapped in a map. */
    static final String WRAP_KEY = "k";

    /** The context key under which a too-deep failure holds its depth. */
    static final String DEPTH_KEY = "depth";

    /** The context key under which a too-deep failure holds the limit it was refused at. */
    static final String LIMIT_KEY = "limit";

    private static final String RECOVERY_KEY = "after";

    private EncoderChecks() {}

    /**
     * Builds the name of one check.
     *
     * @param group the group name, such as {@code text}
     * @param rule the rule name, such as {@code surrogatePairKept}
     * @return the check name {@code encoder.<group>.<rule>}; never null
     */
    static String name(String group, String rule) {
        return PREFIX + group + "." + rule;
    }

    /**
     * Builds one fresh encoder from the factory and rejects a null result.
     *
     * @param factory the implementation's factory of an encoder
     * @return the new encoder; never null
     * @throws AssertionError if the factory returns {@code null}
     */
    static JsonEncoder encoder(Supplier<? extends JsonEncoder> factory) {
        return Verify.built(factory, ENCODER);
    }

    /**
     * Reads the depth limit the encoder reports, before any value is built.
     *
     * @param encoder the encoder under test
     * @return the limit in levels, from 1 to {@link #MAX_CHECKED_DEPTH}
     * @throws AssertionError if the limit is below 1 or above {@link #MAX_CHECKED_DEPTH}
     */
    static int readLimit(JsonEncoder encoder) {
        int value = encoder.maxDepth();
        requireLimit(value);
        return value;
    }

    /**
     * Fails the check when a limit is one the depth checks will not build a value for.
     *
     * <p>The message names the range and never the value the encoder returned.
     *
     * @param value the limit an encoder reported
     * @throws AssertionError if {@code value} is below 1 or above {@link #MAX_CHECKED_DEPTH}
     */
    static void requireLimit(int value) {
        Verify.isTrue(value >= 1 && value <= MAX_CHECKED_DEPTH,
                "maxDepth() is outside 1 to " + MAX_CHECKED_DEPTH
                        + ", so the depth checks are not run");
    }

    /**
     * Encodes a value with a fresh encoder and rejects a null text.
     *
     * @param factory the implementation's factory of an encoder
     * @param value the value to encode, possibly {@code null}
     * @return the compact JSON text; never null
     * @throws AssertionError if the factory or the encoder returns {@code null}
     */
    static String encode(Supplier<? extends JsonEncoder> factory, Object value) {
        return encode(encoder(factory), value);
    }

    /**
     * Encodes a value with a given encoder and rejects a null text.
     *
     * @param encoder the encoder to call
     * @param value the value to encode, possibly {@code null}
     * @return the compact JSON text; never null
     * @throws AssertionError if the encoder returns {@code null}
     */
    static String encode(JsonEncoder encoder, Object value) {
        String text = encoder.encode(value);
        Verify.isTrue(text != null, "encode returned null instead of a text");
        return text;
    }

    /**
     * Encodes a value in the pretty form with a fresh encoder and rejects a null text.
     *
     * @param factory the implementation's factory of an encoder
     * @param value the value to encode, possibly {@code null}
     * @return the pretty JSON text; never null
     * @throws AssertionError if the factory or the encoder returns {@code null}
     */
    static String encodePretty(Supplier<? extends JsonEncoder> factory, Object value) {
        return encodePretty(encoder(factory), value);
    }

    /**
     * Encodes a value in the pretty form with a given encoder and rejects a null text.
     *
     * @param encoder the encoder to call
     * @param value the value to encode, possibly {@code null}
     * @return the pretty JSON text; never null
     * @throws AssertionError if the encoder returns {@code null}
     */
    static String encodePretty(JsonEncoder encoder, Object value) {
        String text = encoder.encodePretty(value);
        Verify.isTrue(text != null, "encodePretty returned null instead of a text");
        return text;
    }

    /**
     * Runs the compact encode that must fail with a given code.
     *
     * @param factory the implementation's factory of an encoder
     * @param value the value that cannot be encoded, possibly {@code null}
     * @param code the error code the failure must carry
     * @return the exception thrown, for further checks; never null
     * @throws AssertionError if the encode does not throw, or throws another type, code or kind
     */
    static DiwanContractsJsonEncodingException expectFail(
            Supplier<? extends JsonEncoder> factory, Object value, ErrorCode code) {
        JsonEncoder encoder = encoder(factory);
        return Verify.expectCoded(
                DiwanContractsJsonEncodingException.class, code, () -> encoder.encode(value));
    }

    /**
     * Runs the pretty encode that must fail with a given code.
     *
     * @param factory the implementation's factory of an encoder
     * @param value the value that cannot be encoded, possibly {@code null}
     * @param code the error code the failure must carry
     * @return the exception thrown, for further checks; never null
     * @throws AssertionError if the encode does not throw, or throws another type, code or kind
     */
    static DiwanContractsJsonEncodingException expectPrettyFail(
            Supplier<? extends JsonEncoder> factory, Object value, ErrorCode code) {
        JsonEncoder encoder = encoder(factory);
        return Verify.expectCoded(
                DiwanContractsJsonEncodingException.class, code,
                () -> encoder.encodePretty(value));
    }

    /**
     * Builds a list nested a given number of levels deep, with an empty list at the bottom.
     *
     * @param depth the number of nested lists, at least 1
     * @return the outermost list; never null
     * @throws IllegalArgumentException if {@code depth} is below 1
     */
    static List<Object> deepList(int depth) {
        return deepList(depth, null);
    }

    /**
     * Builds a list nested a given number of levels deep, with one leaf in the innermost list.
     *
     * @param depth the number of nested lists, at least 1
     * @param leaf the element of the innermost list; when {@code null} the innermost list is empty
     * @return the outermost list; never null
     * @throws IllegalArgumentException if {@code depth} is below 1
     */
    static List<Object> deepList(int depth, Object leaf) {
        if (depth < 1) {
            throw new IllegalArgumentException("depth must be at least 1");
        }
        List<Object> current = new ArrayList<>();
        if (leaf != null) {
            current.add(leaf);
        }
        for (int level = 1; level < depth; level++) {
            List<Object> outer = new ArrayList<>();
            outer.add(current);
            current = outer;
        }
        return current;
    }

    /**
     * Lists the lone surrogate samples in a fixed order: lone high, lone low, reversed pair.
     *
     * @return a new list of the three samples; never null
     */
    static List<String> loneSurrogates() {
        List<String> samples = new ArrayList<>();
        samples.add(LONE_HIGH);
        samples.add(LONE_LOW);
        samples.add(REVERSED_PAIR);
        return samples;
    }

    /**
     * Puts a value at a place: alone, as the entry of a one-entry map, or as the only list element.
     *
     * @param place one of {@link #PLACES}; any other name means the top level
     * @param value the value to place, possibly {@code null}
     * @return the value itself at the top, else a new map or list holding it; may be null
     */
    static Object wrap(String place, Object value) {
        if (PLACE_MAP.equals(place)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(WRAP_KEY, value);
            return map;
        }
        if (PLACE_LIST.equals(place)) {
            List<Object> list = new ArrayList<>();
            list.add(value);
            return list;
        }
        return value;
    }

    /**
     * Compares an expected value with a value read back, and fails on the first difference.
     *
     * @param label the failure prefix, such as {@code <check> (<place>)}
     * @param expected the value the check built, possibly {@code null}
     * @param actual the value read back from the encoder text, possibly {@code null}
     * @throws AssertionError with {@code <label>: at <path>: <kind>} when the values differ
     */
    static void compare(String label, Object expected, Object actual) {
        String difference =
                JsonValues.firstDifference(JsonValues.normalize(expected), actual, true);
        if (difference != null) {
            Verify.fail(label + ": " + difference);
        }
    }

    /**
     * Encodes a value, reads the text back and compares it with the expected value.
     *
     * @param factory the implementation's factory of an encoder
     * @param label the failure prefix, such as {@code <check> (<place>)}
     * @param value the value to encode, possibly {@code null}
     * @param expected the value the written text must read back as, possibly {@code null}
     * @throws AssertionError when the text differs from the expected value
     */
    static void same(Supplier<? extends JsonEncoder> factory, String label, Object value,
            Object expected) {
        compare(label, expected, JsonReader.read(encode(factory, value)).value());
    }

    /**
     * Runs {@link #same} at the top, in a map and in a list, labelled by place.
     *
     * @param factory the implementation's factory of an encoder
     * @param name the check name
     * @param value the value to encode at each place, possibly {@code null}
     * @param expected the value each place must read back as, possibly {@code null}
     * @throws AssertionError when any place differs
     */
    static void samePlaces(Supplier<? extends JsonEncoder> factory, String name, Object value,
            Object expected) {
        for (String place : PLACES) {
            same(factory, name + " (" + place + ")", wrap(place, value), wrap(place, expected));
        }
    }

    /**
     * Runs {@link #same} at the top only, labelled {@code <name> (top level)}.
     *
     * @param factory the implementation's factory of an encoder
     * @param name the check name
     * @param value the value to encode, possibly {@code null}
     * @param expected the value the text must read back as, possibly {@code null}
     * @throws AssertionError when the value differs
     */
    static void sameTop(Supplier<? extends JsonEncoder> factory, String name, Object value,
            Object expected) {
        same(factory, name + " (" + PLACE_TOP + ")", value, expected);
    }

    /**
     * Runs the encode that must fail with a given code, in the compact or the pretty form.
     *
     * @param encoder the encoder to call; the same instance may be used again afterwards
     * @param value the value that cannot be encoded, possibly {@code null}
     * @param code the error code the failure must carry
     * @param pretty {@code true} for {@code encodePretty}, {@code false} for {@code encode}
     * @return the exception thrown, for further checks; never null
     * @throws AssertionError if the encode does not throw, or throws another type, code or kind
     */
    static DiwanContractsJsonEncodingException expectFail(
            JsonEncoder encoder, Object value, ErrorCode code, boolean pretty) {
        return Verify.expectCoded(DiwanContractsJsonEncodingException.class, code,
                () -> encodeEither(encoder, value, pretty));
    }

    private static String encodeEither(JsonEncoder encoder, Object value, boolean pretty) {
        return pretty ? encoder.encodePretty(value) : encoder.encode(value);
    }

    /**
     * Fails on one encoder with a given code, then writes a normal value with the same encoder
     * and compares it, in the compact and the pretty form, so a failure leaves no state behind.
     *
     * @param encoder the one encoder used for every call
     * @param label the failure prefix, such as the check name
     * @param badValue the value that must fail, possibly {@code null}
     * @param code the error code the failure must carry
     * @throws AssertionError when the failure is wrong or the later write differs
     */
    static void failThenWrite(
            JsonEncoder encoder, String label, Object badValue, ErrorCode code) {
        for (boolean pretty : new boolean[] {false, true}) {
            expectFail(encoder, badValue, code, pretty);
            Map<String, Object> normal = new LinkedHashMap<>();
            normal.put(RECOVERY_KEY, Arrays.asList(Integer.valueOf(1), "x", Boolean.TRUE, null));
            String text = encodeEither(encoder, normal, pretty);
            Verify.isTrue(text != null, label + ": the write after a failure returned null");
            compare(label + " (write after failure" + (pretty ? ", pretty" : "") + ")",
                    normal, JsonReader.read(text).value());
        }
    }

    /**
     * Encodes a value in the pretty form, reads the text back and compares it with the expected
     * value.
     *
     * @param factory the implementation's factory of an encoder
     * @param label the failure prefix, such as {@code <check> (<place>, pretty)}
     * @param value the value to encode, possibly {@code null}
     * @param expected the value the written text must read back as, possibly {@code null}
     * @throws AssertionError when the text differs from the expected value
     */
    static void samePretty(Supplier<? extends JsonEncoder> factory, String label, Object value,
            Object expected) {
        compare(label, expected, JsonReader.read(encodePretty(factory, value)).value());
    }

    /**
     * Runs the compare rule in both modes (compact and pretty) at every place (top, map, list).
     *
     * @param factory the implementation's factory of an encoder
     * @param name the check name
     * @param value the value to encode at each place, possibly {@code null}
     * @param expected the value each place must read back as, possibly {@code null}
     * @throws AssertionError when any mode or place differs
     */
    static void sameEverywhere(Supplier<? extends JsonEncoder> factory, String name, Object value,
            Object expected) {
        for (String place : PLACES) {
            Object placed = wrap(place, value);
            Object placedExpected = wrap(place, expected);
            same(factory, name + " (" + place + ")", placed, placedExpected);
            samePretty(factory, name + " (" + place + ", pretty)", placed, placedExpected);
        }
    }

    /**
     * Runs a failing value in both modes at every place and fails the check when the marker of the
     * kit appears in the full trace of any failure or in any context value.
     *
     * @param factory the implementation's factory of an encoder
     * @param name the check name
     * @param value the value that must fail, possibly {@code null}
     * @param code the error code every failure must carry
     * @throws AssertionError when a failure has another code or carries the marker
     */
    static void expectNoValueEverywhere(Supplier<? extends JsonEncoder> factory, String name,
            Object value, ErrorCode code) {
        for (String place : PLACES) {
            for (boolean pretty : new boolean[] {false, true}) {
                String label = name + " (" + place + (pretty ? ", pretty" : "") + ")";
                DiwanContractsJsonEncodingException error =
                        expectFail(encoder(factory), wrap(place, value), code, pretty);
                KitTrace.markerFree(label + " trace", error, EncoderSamples.MARKER);
                for (Object entry : error.context().values()) {
                    Verify.isTrue(!String.valueOf(entry).contains(EncoderSamples.MARKER),
                            label + ": a context value carries a value it must not");
                }
            }
        }
    }
}

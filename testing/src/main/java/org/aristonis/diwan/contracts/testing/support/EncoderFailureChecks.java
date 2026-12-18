// --- about start ---
// desc: The checks of the failures a JSON encoder reports: an unsupported type, a key that is
// not a String, NaN and infinity, a lone surrogate, the pretty form and reuse after a failure.
// outline: EncoderFailureChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitTrace;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the failures a JSON encoder reports: a type it does not support, a map key that
 * is not a String, NaN and infinity, a lone or reversed surrogate, the same failures from the
 * pretty form and an encoder that stays usable after a failure.
 *
 * <p>Every failing check expects a {@link DiwanContractsJsonEncodingException} with the exact
 * code and, where the code carries one, the class name in the context. Failure texts name the
 * check, a place and a kind, never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderFailureChecks {

    private static final String GROUP = "failure";
    private static final String CONTEXT_TYPE = "type";
    private static final String NULL_KEY_TYPE = "null";
    private static final String INTEGER_KEY_TYPE = Integer.class.getName();
    private static final String SAMPLE_TEXT = "text";
    private static final int SAMPLE_NUMBER = 5;
    private static final int SAMPLE_ARRAY_LENGTH = 2;
    private static final char SAMPLE_CHARACTER = 'c';
    private static final long SAMPLE_DAY = 0L;
    private static final double SAMPLE_FINITE = 1.5;

    private EncoderFailureChecks() {}

    /**
     * Lists the failure checks of the encoder contract.
     *
     * @param factory the implementation's factory of an encoder
     * @return an unmodifiable list of the nine failure checks, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("unsupportedType", () -> unsupportedType(factory)));
        checks.add(check("keyNotString", () -> keyNotString(factory)));
        checks.add(check("notFinite", () -> notFinite(factory)));
        checks.add(check("loneSurrogate", () -> loneSurrogate(factory)));
        checks.add(check("prettyFailsTheSame", () -> prettyFailsTheSame(factory)));
        checks.add(check("usableAfterFailure", () -> usableAfterFailure(factory)));
        checks.add(check("nullJsonableTextFails", () -> nullJsonableTextFails(factory)));
        checks.add(check("nullArrayableMapFails", () -> nullArrayableMapFails(factory)));
        checks.add(check("userExceptionPassesThrough", () -> userExceptionPassesThrough(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderKit.name(GROUP, rule), body);
    }

    private static void unsupportedType(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "unsupportedType");
        List<String> places = new ArrayList<>();
        places.add(EncoderKit.PLACE_TOP);
        places.add(EncoderKit.PLACE_LIST);
        for (Map.Entry<String, Object> sample : unsupportedSamples().entrySet()) {
            for (String place : places) {
                String label = name + " " + sample.getKey() + " (" + place + ")";
                Object value = sample.getValue();
                DiwanContractsJsonEncodingException error = EncoderKit.expectFail(factory,
                        EncoderKit.wrap(place, value),
                        DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE);
                expectType(label, error, value.getClass().getName());
            }
        }
    }

    private static Map<String, Object> unsupportedSamples() {
        Set<Object> set = new LinkedHashSet<>();
        set.add(SAMPLE_TEXT);
        Map<String, Object> samples = new LinkedHashMap<>();
        samples.put("AtomicInteger", new AtomicInteger(SAMPLE_NUMBER));
        samples.put("LongAdder", new LongAdder());
        samples.put("enum", TimeUnit.SECONDS);
        samples.put("enum with body", Sample.BODY);
        samples.put("Set", set);
        samples.put("int array", new int[SAMPLE_ARRAY_LENGTH]);
        samples.put("Character", Character.valueOf(SAMPLE_CHARACTER));
        samples.put("LocalDate", LocalDate.ofEpochDay(SAMPLE_DAY));
        return samples;
    }

    private static void keyNotString(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "keyNotString");
        for (String place : EncoderKit.PLACES) {
            Map<Object, Object> integerKey = new LinkedHashMap<>();
            integerKey.put(Integer.valueOf(1), SAMPLE_TEXT);
            DiwanContractsJsonEncodingException error = EncoderKit.expectFail(factory,
                    EncoderKit.wrap(place, integerKey),
                    DiwanContractsErrorCode.JSON_KEY_NOT_STRING);
            expectType(name + " integer (" + place + ")", error, INTEGER_KEY_TYPE);
            Map<Object, Object> nullKey = new LinkedHashMap<>();
            nullKey.put(null, SAMPLE_TEXT);
            error = EncoderKit.expectFail(factory, EncoderKit.wrap(place, nullKey),
                    DiwanContractsErrorCode.JSON_KEY_NOT_STRING);
            expectType(name + " null (" + place + ")", error, NULL_KEY_TYPE);
        }
    }

    private static void notFinite(Supplier<? extends JsonEncoder> factory) {
        List<Object> samples = new ArrayList<>();
        samples.add(Double.valueOf(Double.NaN));
        samples.add(Double.valueOf(Double.POSITIVE_INFINITY));
        samples.add(Float.valueOf(Float.NEGATIVE_INFINITY));
        List<String> places = new ArrayList<>();
        places.add(EncoderKit.PLACE_TOP);
        places.add(EncoderKit.PLACE_MAP);
        for (Object sample : samples) {
            for (String place : places) {
                EncoderKit.expectFail(factory, EncoderKit.wrap(place, sample),
                        DiwanContractsErrorCode.JSON_NOT_FINITE);
            }
            List<Object> afterFinite = new ArrayList<>();
            afterFinite.add(Double.valueOf(SAMPLE_FINITE));
            afterFinite.add(sample);
            EncoderKit.expectFail(factory, afterFinite,
                    DiwanContractsErrorCode.JSON_NOT_FINITE);
        }
    }

    private static void loneSurrogate(Supplier<? extends JsonEncoder> factory) {
        List<String> samples = EncoderSamples.loneSurrogates();
        for (String text : samples) {
            EncoderKit.expectFail(factory, EncoderKit.wrap(EncoderKit.PLACE_MAP, text),
                    DiwanContractsErrorCode.JSON_INVALID_TEXT);
            EncoderKit.expectFail(factory, keyed(text),
                    DiwanContractsErrorCode.JSON_INVALID_TEXT);
        }
    }

    private static Map<String, Object> keyed(String key) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(key, SAMPLE_TEXT);
        return map;
    }

    private static void prettyFailsTheSame(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "prettyFailsTheSame");
        int limit = EncoderKit.readLimit(EncoderKit.encoder(factory));
        for (ErrorCode code : EncoderSamples.failureCodes()) {
            DiwanContractsJsonEncodingException error = EncoderKit.expectPrettyFail(factory,
                    EncoderSamples.failureSample(code, limit), code);
            KitTrace.markerFree(name + " trace", error, EncoderSamples.MARKER);
        }
    }

    private static void usableAfterFailure(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "usableAfterFailure");
        JsonEncoder encoder = EncoderKit.encoder(factory);
        int limit = EncoderKit.readLimit(encoder);
        for (ErrorCode code : EncoderSamples.failureCodes()) {
            EncoderKit.failThenWrite(encoder, name + " " + code.caseName(),
                    EncoderSamples.failureSample(code, limit), code);
        }
    }

    private static void nullJsonableTextFails(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "nullJsonableTextFails");
        expectNullResult(factory, name, new EncoderSamples.NullJsonable());
    }

    private static void nullArrayableMapFails(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "nullArrayableMapFails");
        expectNullResult(factory, name, new EncoderSamples.NullArrayable());
    }

    private static void expectNullResult(Supplier<? extends JsonEncoder> factory, String name,
            Object value) {
        for (String place : EncoderKit.PLACES) {
            for (boolean pretty : new boolean[] {false, true}) {
                String label = name + " (" + place + (pretty ? ", pretty" : "") + ")";
                DiwanContractsJsonEncodingException error = EncoderKit.expectFail(
                        EncoderKit.encoder(factory), EncoderKit.wrap(place, value),
                        DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE, pretty);
                expectType(label, error, value.getClass().getName());
            }
        }
    }

    private static void userExceptionPassesThrough(Supplier<? extends JsonEncoder> factory) {
        EncoderSamples.ThrowingJsonable jsonable = new EncoderSamples.ThrowingJsonable();
        expectPassThrough(factory, jsonable, jsonable.failure());
        EncoderSamples.ThrowingArrayable arrayable = new EncoderSamples.ThrowingArrayable();
        expectPassThrough(factory, arrayable, arrayable.failure());
    }

    private static void expectPassThrough(Supplier<? extends JsonEncoder> factory, Object value,
            RuntimeException expected) {
        for (String place : EncoderKit.PLACES) {
            Object placed = EncoderKit.wrap(place, value);
            JsonEncoder encoder = EncoderKit.encoder(factory);
            Verify.expectSame(expected, () -> encoder.encode(placed));
            Verify.expectSame(expected, () -> encoder.encodePretty(placed));
        }
    }

    /** A kit-local enum whose constant has its own class body. */
    private enum Sample {
        BODY {
            @Override
            public String toString() {
                return "body";
            }
        }
    }

    private static void expectType(
            String label, DiwanContractsJsonEncodingException error, String type) {
        Object actual = error.context().get(CONTEXT_TYPE);
        Verify.isTrue(type.equals(actual), label + ": the context type is wrong");
    }
}

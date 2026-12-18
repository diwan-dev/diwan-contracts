// --- about start ---
// desc: The sample values the JSON encoder checks hand to an encoder: Arrayable and Jsonable
// samples, a hop-bounded re-entrant value, a marker value, a latch-based blocking value, deep
// lists and lone surrogate texts.
// outline: EncoderSamples, deepList, loneSurrogates, SampleArrayable, SampleJsonable, Both,
// SelfArrayable, Reentrant, MarkerValue, BlockingJsonable, failureSample, failureCodes,
// ListJsonable, MapJsonable, MapArrayable, ListArrayable, NumberJsonable, NullJsonable,
// NullArrayable, KitSampleException, ThrowingJsonable, ThrowingArrayable, EncoderSeeingJsonable
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.Arrayable;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The sample values the JSON encoder checks hand to an encoder, kept in one place so no check
 * group repeats them. Each sample has a fixed behaviour and holds no input value.
 *
 * <p>The re-entrant and blocking samples call the encoder they are given. Their hop counts are
 * bounded, so a broken encoder fails a check instead of overflowing the stack of the kit.
 *
 * <p>Thread safety: every sample is immutable once built, so a sample is safe to share between
 * threads; the blocking sample is as safe as the latches it receives.
 */
final class EncoderSamples {

    /** The text of the marker value, which no failure text may hold. */
    static final String MARKER = "secret-value-42";

    /** The text a {@link Both} sample gives from {@code toJson}. */
    static final String BOTH_JSON = "{\"j\":1}";

    /** The key of the one entry a {@link Both} sample gives from {@code toMap}. */
    static final String BOTH_MAP_KEY = "m";

    /** The text a {@link ListJsonable} and a {@link NumberJsonable} give from {@code toJson}. */
    static final String LIST_JSON = "[9]";

    /** The key a {@link MapArrayable} and a {@link ListArrayable} give from {@code toMap}. */
    static final String SHOWN_KEY = "shown";

    /** The key a {@link MapArrayable} holds as a map entry but hides from {@code toMap}. */
    static final String HIDDEN_KEY = "hidden";

    /** The text a {@link EncoderSeeingJsonable} gives from {@code toJson(JsonEncoder)}. */
    static final String SEEING_JSON = "1";

    /** The message of a {@link KitSampleException}, which holds no marker. */
    static final String KIT_FAILURE_MESSAGE = "kit sample failure";

    /** A high surrogate with no low surrogate after it. */
    static final String LONE_HIGH = String.valueOf((char) 0xD83D);

    /** A low surrogate with no high surrogate before it. */
    static final String LONE_LOW = String.valueOf((char) 0xDE00);

    /** A low surrogate followed by a high surrogate, the pair in the wrong order. */
    static final String REVERSED_PAIR = LONE_LOW + LONE_HIGH;

    private static final String SELF_KEY = "self";
    private static final String ZERO_TEXT = "0";
    private static final String DONE_TEXT = "1";

    private EncoderSamples() {}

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
     * Lists the codes that {@link #failureSample} has a sample for, in a fixed order.
     *
     * @return a new list of the five codes; never null
     */
    static List<ErrorCode> failureCodes() {
        List<ErrorCode> codes = new ArrayList<>();
        codes.add(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE);
        codes.add(DiwanContractsErrorCode.JSON_KEY_NOT_STRING);
        codes.add(DiwanContractsErrorCode.JSON_NOT_FINITE);
        codes.add(DiwanContractsErrorCode.JSON_INVALID_TEXT);
        codes.add(DiwanContractsErrorCode.JSON_TOO_DEEP);
        return codes;
    }

    /**
     * Builds a value that makes an encoder fail with a given code. Each sample carries the
     * {@link #MARKER} text where the failure could copy a value: the unsupported type prints as
     * the marker, the key that is not a string prints as the marker, the map with the not finite
     * number has the marker as key, the string with a lone surrogate starts with the marker and
     * the list that is too deep holds the marker at the bottom.
     *
     * <p>The list that is too deep is nested one level past the limit, so it is refused by an
     * encoder with that limit.
     *
     * @param code one of {@link #failureCodes()}
     * @param limit the depth limit of the encoder under test; the list that is too deep has one
     *     level more, at least 1
     * @return a new sample each call; never null
     * @throws IllegalArgumentException if {@code code} has no sample, or if {@code limit} is
     *     below 1 for the list that is too deep
     */
    static Object failureSample(ErrorCode code, int limit) {
        if (code == DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE) {
            return new MarkerValue();
        }
        if (code == DiwanContractsErrorCode.JSON_KEY_NOT_STRING) {
            Map<Object, Object> keyed = new LinkedHashMap<>();
            keyed.put(new MarkerValue(), Integer.valueOf(1));
            return keyed;
        }
        if (code == DiwanContractsErrorCode.JSON_NOT_FINITE) {
            Map<String, Object> carrier = new LinkedHashMap<>();
            carrier.put(MARKER, Double.valueOf(Double.NaN));
            return carrier;
        }
        if (code == DiwanContractsErrorCode.JSON_INVALID_TEXT) {
            return MARKER + LONE_HIGH;
        }
        if (code == DiwanContractsErrorCode.JSON_TOO_DEEP) {
            return deepList(limit + 1, MARKER);
        }
        throw new IllegalArgumentException("no failure sample for the given code");
    }

    /** An {@link Arrayable} that gives a copy of the map it was built with. */
    static final class SampleArrayable implements Arrayable<String, Object> {

        private final Map<String, Object> data;

        /**
         * Builds the sample.
         *
         * @param data the entries {@code toMap} gives, copied in order
         * @throws NullPointerException if {@code data} is null
         */
        SampleArrayable(Map<String, Object> data) {
            this.data = new LinkedHashMap<>(Objects.requireNonNull(data, "data"));
        }

        @Override
        public Map<String, Object> toMap() {
            return new LinkedHashMap<>(data);
        }
    }

    /** A {@link Jsonable} that gives the text it was built with. */
    static final class SampleJsonable implements Jsonable {

        private final String json;

        /**
         * Builds the sample.
         *
         * @param json the text {@code toJson} gives, kept as it is
         * @throws NullPointerException if {@code json} is null
         */
        SampleJsonable(String json) {
            this.json = Objects.requireNonNull(json, "json");
        }

        @Override
        public String toJson() {
            return json;
        }
    }

    /**
     * A type that is both {@link Jsonable} and {@link Arrayable}: {@code toJson} gives
     * {@code {"j":1}} and {@code toMap} gives the one entry {@code m} mapped to {@code 1}.
     */
    static final class Both implements Jsonable, Arrayable<String, Object> {

        /** Builds the sample. */
        Both() {}

        @Override
        public String toJson() {
            return BOTH_JSON;
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(BOTH_MAP_KEY, 1);
            return map;
        }
    }

    /** An {@link Arrayable} whose map holds the sample itself, so writing it never ends. */
    static final class SelfArrayable implements Arrayable<String, Object> {

        /** Builds the sample. */
        SelfArrayable() {}

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(SELF_KEY, this);
            return map;
        }
    }

    /**
     * A {@link Jsonable} that calls the encoder again from {@code toJson}. At zero hops it gives
     * {@code 0}; otherwise it gives the encoder's text for a list that holds a sample with one hop
     * less, so each hop adds one list level on the same thread.
     */
    static final class Reentrant implements Jsonable {

        private final JsonEncoder encoder;
        private final int hopsLeft;

        /**
         * Builds the sample.
         *
         * @param encoder the encoder {@code toJson} calls
         * @param hopsLeft the number of nested calls still to make, zero or more
         * @throws NullPointerException if {@code encoder} is null
         * @throws IllegalArgumentException if {@code hopsLeft} is negative
         */
        Reentrant(JsonEncoder encoder, int hopsLeft) {
            if (hopsLeft < 0) {
                throw new IllegalArgumentException("hopsLeft must not be negative");
            }
            this.encoder = Objects.requireNonNull(encoder, "encoder");
            this.hopsLeft = hopsLeft;
        }

        @Override
        public String toJson() {
            if (hopsLeft == 0) {
                return ZERO_TEXT;
            }
            return encoder.encode(
                    Collections.singletonList(new Reentrant(encoder, hopsLeft - 1)));
        }
    }

    /** A value of a type no encoder supports, whose {@code toString} is the marker text. */
    static final class MarkerValue {

        /** Builds the sample. */
        MarkerValue() {}

        @Override
        public String toString() {
            return MARKER;
        }
    }

    /**
     * A {@link Jsonable} that waits on a latch inside {@code toJson}, at the bottom of a chain of
     * nested encoder calls. With {@code hops} above zero it calls the encoder with a list that
     * holds a sample with one hop less. At zero hops it counts down the entered latch, waits for
     * the release latch for at most the probe bound, and gives {@code 1}.
     */
    static final class BlockingJsonable implements Jsonable {

        private final JsonEncoder encoder;
        private final int hops;
        private final CountDownLatch entered;
        private final CountDownLatch release;

        /**
         * Builds the sample.
         *
         * @param encoder the encoder {@code toJson} calls while hops remain
         * @param hops the number of nested calls to make before the wait, zero or more
         * @param entered the latch counted down once the wait begins
         * @param release the latch the wait ends on
         * @throws NullPointerException if an argument is null
         * @throws IllegalArgumentException if {@code hops} is negative
         */
        BlockingJsonable(JsonEncoder encoder, int hops, CountDownLatch entered,
                CountDownLatch release) {
            if (hops < 0) {
                throw new IllegalArgumentException("hops must not be negative");
            }
            this.encoder = Objects.requireNonNull(encoder, "encoder");
            this.hops = hops;
            this.entered = Objects.requireNonNull(entered, "entered");
            this.release = Objects.requireNonNull(release, "release");
        }

        @Override
        public String toJson() {
            if (hops > 0) {
                return encoder.encode(Collections.singletonList(
                        new BlockingJsonable(encoder, hops - 1, entered, release)));
            }
            entered.countDown();
            try {
                if (!release.await(ConcurrentRun.PROBE_WAIT_SECONDS, TimeUnit.SECONDS)) {
                    Verify.fail("the blocking sample was not released in time");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                Verify.fail("the blocking sample was interrupted while waiting", interrupted);
            }
            return DONE_TEXT;
        }
    }

    /**
     * A list that is also a {@link Jsonable}: it holds {@code 1} and {@code 2}, and {@code toJson}
     * gives {@link #LIST_JSON}, so the text shows which one an encoder used.
     */
    static final class ListJsonable extends ArrayList<Object> implements Jsonable {

        private static final long serialVersionUID = 1L;

        /** Builds the sample. */
        ListJsonable() {
            super(Arrays.<Object>asList(1, 2));
        }

        @Override
        public String toJson() {
            return LIST_JSON;
        }
    }

    /**
     * A map that is also a {@link Jsonable}: it holds the entry {@code m} mapped to {@code 1}, and
     * {@code toJson} gives {@link #BOTH_JSON}.
     */
    static final class MapJsonable extends LinkedHashMap<String, Object> implements Jsonable {

        private static final long serialVersionUID = 1L;

        /** Builds the sample. */
        MapJsonable() {
            put(BOTH_MAP_KEY, 1);
        }

        @Override
        public String toJson() {
            return BOTH_JSON;
        }
    }

    /**
     * A map that is also an {@link Arrayable}: the map holds {@link #SHOWN_KEY} and
     * {@link #HIDDEN_KEY}, and {@code toMap} gives only {@link #SHOWN_KEY}.
     */
    static final class MapArrayable extends LinkedHashMap<String, Object>
            implements Arrayable<String, Object> {

        private static final long serialVersionUID = 1L;

        /** Builds the sample. */
        MapArrayable() {
            put(SHOWN_KEY, 1);
            put(HIDDEN_KEY, 2);
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(SHOWN_KEY, 1);
            return map;
        }
    }

    /**
     * A list that is also an {@link Arrayable}: the list holds {@code 1} and {@code 2}, and
     * {@code toMap} gives the one entry {@link #SHOWN_KEY} mapped to {@code 1}.
     */
    static final class ListArrayable extends ArrayList<Object>
            implements Arrayable<String, Object> {

        private static final long serialVersionUID = 1L;

        /** Builds the sample. */
        ListArrayable() {
            super(Arrays.<Object>asList(1, 2));
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put(SHOWN_KEY, 1);
            return map;
        }
    }

    /**
     * A {@link Number} that is also a {@link Jsonable}: its value is 7 and {@code toJson} gives
     * {@link #LIST_JSON}.
     */
    static final class NumberJsonable extends Number implements Jsonable {

        private static final long serialVersionUID = 1L;
        private static final int VALUE = 7;

        /** Builds the sample. */
        NumberJsonable() {}

        @Override
        public int intValue() {
            return VALUE;
        }

        @Override
        public long longValue() {
            return VALUE;
        }

        @Override
        public float floatValue() {
            return VALUE;
        }

        @Override
        public double doubleValue() {
            return VALUE;
        }

        @Override
        public String toJson() {
            return LIST_JSON;
        }
    }

    /** A {@link Jsonable} whose {@code toJson} gives {@code null}. */
    static final class NullJsonable implements Jsonable {

        /** Builds the sample. */
        NullJsonable() {}

        @Override
        public String toJson() {
            return null;
        }
    }

    /** An {@link Arrayable} whose {@code toMap} gives {@code null}. */
    static final class NullArrayable implements Arrayable<String, Object> {

        /** Builds the sample. */
        NullArrayable() {}

        @Override
        public Map<String, Object> toMap() {
            return null;
        }
    }

    /** The exception of the throwing samples: a runtime exception of the kit with no marker. */
    static final class KitSampleException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        /** Builds the exception with the fixed message {@link #KIT_FAILURE_MESSAGE}. */
        KitSampleException() {
            super(KIT_FAILURE_MESSAGE);
        }
    }

    /** A {@link Jsonable} whose {@code toJson} throws one {@link KitSampleException}. */
    static final class ThrowingJsonable implements Jsonable {

        private final KitSampleException failure = new KitSampleException();

        /** Builds the sample. */
        ThrowingJsonable() {}

        /**
         * Gives the exception every {@code toJson} call throws.
         *
         * @return the exception; never null
         */
        KitSampleException failure() {
            return failure;
        }

        @Override
        public String toJson() {
            throw failure;
        }
    }

    /** An {@link Arrayable} whose {@code toMap} throws one {@link KitSampleException}. */
    static final class ThrowingArrayable implements Arrayable<String, Object> {

        private final KitSampleException failure = new KitSampleException();

        /** Builds the sample. */
        ThrowingArrayable() {}

        /**
         * Gives the exception every {@code toMap} call throws.
         *
         * @return the exception; never null
         */
        KitSampleException failure() {
            return failure;
        }

        @Override
        public Map<String, Object> toMap() {
            throw failure;
        }
    }

    /**
     * A {@link Jsonable} that records the encoder its {@code toJson(JsonEncoder)} received.
     * {@code toJson()} gives {@code 0} and {@code toJson(JsonEncoder)} gives {@link #SEEING_JSON},
     * so the text shows which one an encoder called. The record is safe to read from any thread.
     */
    static final class EncoderSeeingJsonable implements Jsonable {

        private final AtomicReference<JsonEncoder> seen = new AtomicReference<>();

        /** Builds the sample. */
        EncoderSeeingJsonable() {}

        /**
         * Gives the encoder the last {@code toJson(JsonEncoder)} call received.
         *
         * @return that encoder, or {@code null} when the method was not called
         */
        JsonEncoder seen() {
            return seen.get();
        }

        @Override
        public String toJson() {
            return ZERO_TEXT;
        }

        @Override
        public String toJson(JsonEncoder encoder) {
            seen.set(encoder);
            return SEEING_JSON;
        }
    }
}

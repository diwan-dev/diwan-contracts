// --- about start ---
// desc: The checks of the depth limit of a JSON encoder: the limit, cycles and re-entrant calls.
// outline: of
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.Arrayable;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.support.JsonEncodingException;

/**
 * The checks of the depth limit of a JSON encoder: a list nested exactly at the limit, a list one
 * level over it, a map, an arrayable and a jsonable that contain themselves, a jsonable that calls
 * the same encoder again, a chain of arrayables at the limit, the same limit in the pretty form
 * and reuse of the encoder after each failure.
 *
 * <p>A self-containing value is bounded by the encoder, never by this class. The self map and the
 * self arrayable checks catch only {@link StackOverflowError} and report it as the named failure
 * "no depth limit", without a value or a stack trace, like the infinite-recursion report of
 * Jackson; every other {@link Error} passes through. The re-entrant jsonable stops itself after a
 * fixed number of hops, so an encoder with a counter that is reset on each call finishes and fails
 * the check with a message. Failure texts name the check and a kind, never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderDepthChecks {

    private static final String GROUP = "depth";
    private static final String ARRAYABLE_KEY = "next";

    private EncoderDepthChecks() {}

    /**
     * Builds the depth checks of an encoder.
     *
     * @param factory the supplier of the encoder under test, called once per check
     * @return the checks, in a fixed order, as an unmodifiable list
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("limitWritten", () -> limitWritten(factory)));
        checks.add(check("overLimitFails", () -> overLimitFails(factory)));
        checks.add(check("selfMap", () -> selfMap(factory)));
        checks.add(check("selfArrayable", () -> selfArrayable(factory)));
        checks.add(check("selfJsonable", () -> selfJsonable(factory)));
        checks.add(check("reentrantAtLimitWritten", () -> reentrantAtLimitWritten(factory)));
        checks.add(check("reentrantOverLimitFails", () -> reentrantOverLimitFails(factory)));
        checks.add(check("restoredAfterFailure", () -> restoredAfterFailure(factory)));
        checks.add(check("prettySameLimit", () -> prettySameLimit(factory)));
        checks.add(check("arrayableAtLimitWritten", () -> arrayableAtLimitWritten(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderChecks.name(GROUP, rule), body);
    }

    private static void limitWritten(Supplier<? extends JsonEncoder> factory) {
        List<Object> atLimit = EncoderChecks.deepList(JsonEncoder.MAX_DEPTH);
        EncoderChecks.same(factory, EncoderChecks.name(GROUP, "limitWritten"), atLimit, atLimit);
    }

    private static void overLimitFails(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "overLimitFails");
        JsonEncodingException error = EncoderChecks.expectFail(factory,
                EncoderChecks.deepList(EncoderChecks.OVER_LIMIT),
                DiwanContractsErrorCode.JSON_TOO_DEEP);
        Object depth = error.context().get(EncoderChecks.DEPTH_KEY);
        Verify.isTrue(depth instanceof Integer && ((Integer) depth).intValue()
                > JsonEncoder.MAX_DEPTH, name + ": the context depth is not over the limit");
    }

    private static void selfMap(Supplier<? extends JsonEncoder> factory) {
        expectBounded(EncoderChecks.name(GROUP, "selfMap"), factory, selfMapValue());
    }

    private static void selfArrayable(Supplier<? extends JsonEncoder> factory) {
        expectBounded(EncoderChecks.name(GROUP, "selfArrayable"), factory,
                new EncoderSamples.SelfArrayable());
    }

    /** Expects the depth failure and turns only a stack overflow into the named failure. */
    private static void expectBounded(
            String name, Supplier<? extends JsonEncoder> factory, Object value) {
        try {
            EncoderChecks.expectFail(factory, value, DiwanContractsErrorCode.JSON_TOO_DEEP);
        } catch (StackOverflowError overflow) {
            throw Verify.failure(name + ": no depth limit");
        }
    }

    private static void selfJsonable(Supplier<? extends JsonEncoder> factory) {
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        EncoderChecks.expectFail(encoder,
                new EncoderSamples.Reentrant(encoder, EncoderChecks.REENTRANT_HOPS),
                DiwanContractsErrorCode.JSON_TOO_DEEP, false);
    }

    private static void reentrantAtLimitWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "reentrantAtLimitWritten");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        String text = encoder.encode(new EncoderSamples.Reentrant(encoder, JsonEncoder.MAX_DEPTH));
        Verify.isTrue(text != null, name + ": the encode returned null");
        EncoderChecks.compare(name,
                EncoderChecks.deepList(JsonEncoder.MAX_DEPTH, Integer.valueOf(0)),
                JsonReader.read(text).value());
    }

    private static void reentrantOverLimitFails(Supplier<? extends JsonEncoder> factory) {
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        EncoderChecks.expectFail(encoder,
                new EncoderSamples.Reentrant(encoder, EncoderChecks.OVER_LIMIT),
                DiwanContractsErrorCode.JSON_TOO_DEEP, false);
    }

    private static void restoredAfterFailure(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "restoredAfterFailure");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        ErrorCode tooDeep = DiwanContractsErrorCode.JSON_TOO_DEEP;
        EncoderChecks.failThenWrite(encoder, name + " over limit",
                EncoderChecks.deepList(EncoderChecks.OVER_LIMIT), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self map", selfMapValue(), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self arrayable",
                new EncoderSamples.SelfArrayable(), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " reentrant over limit",
                new EncoderSamples.Reentrant(encoder, EncoderChecks.OVER_LIMIT), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self jsonable",
                new EncoderSamples.Reentrant(encoder, EncoderChecks.REENTRANT_HOPS), tooDeep);
    }

    private static void prettySameLimit(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "prettySameLimit");
        List<Object> atLimit = EncoderChecks.deepList(JsonEncoder.MAX_DEPTH);
        String text = EncoderChecks.encodePretty(factory, atLimit);
        Verify.isTrue(text != null, name + ": the pretty encode returned null");
        EncoderChecks.compare(name + " at limit", atLimit, JsonReader.read(text).value());
        EncoderChecks.expectPrettyFail(factory, EncoderChecks.deepList(EncoderChecks.OVER_LIMIT),
                DiwanContractsErrorCode.JSON_TOO_DEEP);
    }

    private static Map<Object, Object> selfMapValue() {
        Map<Object, Object> self = new LinkedHashMap<>();
        self.put(EncoderChecks.WRAP_KEY, self);
        return self;
    }

    private static void arrayableAtLimitWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "arrayableAtLimitWritten");
        EncoderChecks.same(factory, name + " at limit", new ChainArrayable(JsonEncoder.MAX_DEPTH),
                nestedMaps(JsonEncoder.MAX_DEPTH));
        JsonEncodingException error = EncoderChecks.expectFail(factory,
                new ChainArrayable(EncoderChecks.OVER_LIMIT),
                DiwanContractsErrorCode.JSON_TOO_DEEP);
        Object depth = error.context().get(EncoderChecks.DEPTH_KEY);
        Verify.isTrue(depth instanceof Integer && ((Integer) depth).intValue()
                > JsonEncoder.MAX_DEPTH, name + ": the context depth is not over the limit");
    }

    /** Builds the map value a chain of the given number of arrayables stands for. */
    private static Map<String, Object> nestedMaps(int levels) {
        Map<String, Object> current = new LinkedHashMap<>();
        for (int level = 1; level < levels; level++) {
            Map<String, Object> outer = new LinkedHashMap<>();
            outer.put(ARRAYABLE_KEY, current);
            current = outer;
        }
        return current;
    }

    /** An arrayable whose map holds the arrayable one level shorter; the last one is empty. */
    private static final class ChainArrayable implements Arrayable<String, Object> {

        private final int levels;

        ChainArrayable(int levels) {
            this.levels = levels;
        }

        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            if (levels > 1) {
                map.put(ARRAYABLE_KEY, new ChainArrayable(levels - 1));
            }
            return map;
        }
    }
}

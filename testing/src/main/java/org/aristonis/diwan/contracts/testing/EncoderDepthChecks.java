// --- about start ---
// desc: The checks of the depth limit of a JSON encoder, read from its maxDepth(): the limit,
// cycles and re-entrant calls.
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
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.JsonEncoder;

/**
 * The checks of the depth limit of a JSON encoder, read from {@link JsonEncoder#maxDepth()} of
 * the encoder each check builds: a list nested exactly at the limit, a list one level over it, a
 * map, an arrayable and a jsonable that contain themselves, a jsonable that calls the same encoder
 * again, a chain of arrayables at the limit, the same limit in the pretty form and reuse of the
 * encoder after each failure. A failure holds the depth and the limit in its
 * context, and the limit must equal {@code maxDepth()}. A limit outside 1 to
 * {@link EncoderChecks#MAX_CHECKED_DEPTH} fails every check here with a fixed message, before any
 * value is built.
 *
 * <p>A self-containing value is bounded by the encoder, never by this class. The self map and the
 * self arrayable checks catch only {@link StackOverflowError} and report it as the named failure
 * "no depth limit", without a value or a stack trace, like the infinite-recursion report of
 * Jackson; every other {@link Error} passes through. The re-entrant jsonable stops itself after a
 * number of hops above the limit, so an encoder with a counter that is reset on each call
 * finishes and fails the check with a message. Failure texts name the check and a kind, never a
 * data value.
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
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        List<Object> atLimit = EncoderChecks.deepList(limit);
        EncoderChecks.compare(EncoderChecks.name(GROUP, "limitWritten"), atLimit,
                JsonReader.read(EncoderChecks.encode(encoder, atLimit)).value());
    }

    private static void overLimitFails(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "overLimitFails");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        DiwanContractsJsonEncodingException error = EncoderChecks.expectFail(encoder,
                EncoderChecks.deepList(limit + 1), DiwanContractsErrorCode.JSON_TOO_DEEP, false);
        requireContext(name, error, limit);
    }

    /** Checks that the failure holds a depth over the limit and the limit itself. */
    private static void requireContext(
            String name, DiwanContractsJsonEncodingException error, int limit) {
        Object depth = error.context().get(EncoderChecks.DEPTH_KEY);
        Verify.isTrue(depth instanceof Integer && ((Integer) depth).intValue() > limit,
                name + ": the context depth is not over the limit");
        Object reported = error.context().get(EncoderChecks.LIMIT_KEY);
        Verify.isTrue(reported instanceof Integer && ((Integer) reported).intValue() == limit,
                name + ": the context limit is not maxDepth()");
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
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        EncoderChecks.readLimit(encoder);
        try {
            EncoderChecks.expectFail(encoder, value, DiwanContractsErrorCode.JSON_TOO_DEEP, false);
        } catch (StackOverflowError overflow) {
            throw Verify.failure(name + ": no depth limit");
        }
    }

    private static void selfJsonable(Supplier<? extends JsonEncoder> factory) {
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        EncoderChecks.expectFail(encoder,
                new EncoderSamples.Reentrant(encoder, reentrantHops(limit)),
                DiwanContractsErrorCode.JSON_TOO_DEEP, false);
    }

    private static int reentrantHops(int limit) {
        return limit + EncoderChecks.REENTRANT_MARGIN;
    }

    private static void reentrantAtLimitWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "reentrantAtLimitWritten");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        String text = EncoderChecks.encode(encoder, new EncoderSamples.Reentrant(encoder, limit));
        EncoderChecks.compare(name, EncoderChecks.deepList(limit, Integer.valueOf(0)),
                JsonReader.read(text).value());
    }

    private static void reentrantOverLimitFails(Supplier<? extends JsonEncoder> factory) {
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        EncoderChecks.expectFail(encoder, new EncoderSamples.Reentrant(encoder, limit + 1),
                DiwanContractsErrorCode.JSON_TOO_DEEP, false);
    }

    private static void restoredAfterFailure(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "restoredAfterFailure");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        ErrorCode tooDeep = DiwanContractsErrorCode.JSON_TOO_DEEP;
        EncoderChecks.failThenWrite(encoder, name + " over limit",
                EncoderChecks.deepList(limit + 1), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self map", selfMapValue(), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self arrayable",
                new EncoderSamples.SelfArrayable(), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " reentrant over limit",
                new EncoderSamples.Reentrant(encoder, limit + 1), tooDeep);
        EncoderChecks.failThenWrite(encoder, name + " self jsonable",
                new EncoderSamples.Reentrant(encoder, reentrantHops(limit)), tooDeep);
    }

    private static void prettySameLimit(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "prettySameLimit");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        List<Object> atLimit = EncoderChecks.deepList(limit);
        String text = EncoderChecks.encodePretty(encoder, atLimit);
        EncoderChecks.compare(name + " at limit", atLimit, JsonReader.read(text).value());
        EncoderChecks.expectFail(encoder, EncoderChecks.deepList(limit + 1),
                DiwanContractsErrorCode.JSON_TOO_DEEP, true);
    }

    private static Map<Object, Object> selfMapValue() {
        Map<Object, Object> self = new LinkedHashMap<>();
        self.put(EncoderChecks.WRAP_KEY, self);
        return self;
    }

    private static void arrayableAtLimitWritten(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "arrayableAtLimitWritten");
        JsonEncoder encoder = EncoderChecks.encoder(factory);
        int limit = EncoderChecks.readLimit(encoder);
        String text = EncoderChecks.encode(encoder, new ChainArrayable(limit));
        EncoderChecks.compare(
                name + " at limit", nestedMaps(limit), JsonReader.read(text).value());
        DiwanContractsJsonEncodingException error = EncoderChecks.expectFail(encoder,
                new ChainArrayable(limit + 1), DiwanContractsErrorCode.JSON_TOO_DEEP, false);
        requireContext(name, error, limit);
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

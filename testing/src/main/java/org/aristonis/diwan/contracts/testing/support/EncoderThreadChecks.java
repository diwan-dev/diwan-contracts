// --- about start ---
// desc: The checks that one JSON encoder instance is safe to share between threads, sized to the
// depth limit it reports.
// outline: of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks that one JSON encoder instance may be shared and called from many threads: the same
 * values give the same results, failures keep their codes while other threads succeed, and the
 * nesting depth of a call belongs to its own thread.
 *
 * <p>Check names have the shape {@code encoder.thread.<rule>} and never change once shipped. Every
 * check builds one encoder, starts its threads together through a latch and waits for them within
 * a fixed bound. The threads are daemon threads, so an encoder that blocks forever cannot keep the
 * test process alive. No check sleeps or measures elapsed time. Failure texts name the check and
 * the kind of difference, never a value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderThreadChecks {

    private static final String GROUP = "thread";
    private static final String CHECK_THREAD_PREFIX = "encoder-thread-check";
    private static final String THREAD = "thread";
    private static final String THREADS = "encoder threads";
    private static final String START_TIMEOUT = "the threads did not start in time";
    private static final int POOL_SIZE_PAIR = 2;
    private static final String SAMPLE_INDEX = "index";
    private static final String SAMPLE_TEXT = "text";
    private static final String SAMPLE_FLAGS = "flags";
    private static final String SAMPLE_NESTED = "nested";

    private EncoderThreadChecks() {}

    /**
     * Builds the thread checks of an encoder.
     *
     * @param factory the supplier of the encoder under test, called once per check
     * @return the checks, in a fixed order, as an unmodifiable list
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("sameResultsAcrossThreads", () -> sameResultsAcrossThreads(factory)));
        checks.add(check("failuresAcrossThreads", () -> failuresAcrossThreads(factory)));
        checks.add(check("depthIsPerThread", () -> depthIsPerThread(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderKit.name(GROUP, rule), body);
    }

    private static void sameResultsAcrossThreads(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "sameResultsAcrossThreads");
        JsonEncoder encoder = EncoderKit.encoder(factory);
        List<Object> expected = new ArrayList<>();
        for (int row = 0; row < EncoderKit.THREAD_SAMPLES; row++) {
            expected.add(encodeParsed(encoder, name, sample(row)));
        }
        runAll(thread -> {
            for (int row = 0; row < EncoderKit.THREAD_SAMPLES; row++) {
                Object actual = encodeParsed(encoder, name, sample(row));
                EncoderKit.compare(rowLabel(name, row), expected.get(row), actual);
            }
        });
    }

    private static void failuresAcrossThreads(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "failuresAcrossThreads");
        JsonEncoder encoder = EncoderKit.encoder(factory);
        int limit = EncoderKit.readLimit(encoder);
        List<ErrorCode> codes = EncoderSamples.failureCodes();
        runAll(thread -> {
            for (int row = 0; row < EncoderKit.THREAD_SAMPLES; row++) {
                if ((row + thread) % 2 == 0) {
                    ErrorCode code = codes.get((row / 2 + thread) % codes.size());
                    Verify.expectCoded(DiwanContractsJsonEncodingException.class, code,
                            () -> encoder.encode(EncoderSamples.failureSample(code, limit)));
                } else {
                    int number = thread * EncoderKit.THREAD_SAMPLES + row;
                    Object value = sample(number);
                    EncoderKit.compare(rowLabel(name, row), value,
                            encodeParsed(encoder, name, value));
                }
            }
        });
    }

    /**
     * Holds one call blocked at depth while another thread writes. The blocked call is as deep as
     * the limit read from the encoder and the bystander is half of it, at least one level, so
     * the two together are over the limit and each alone is within it, also for a limit of 1.
     * An encoder that never calls {@code toJson}, or that holds a lock for the whole call, makes
     * this check wait {@code PROBE_WAIT_SECONDS} before it fails.
     */
    private static void depthIsPerThread(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "depthIsPerThread");
        JsonEncoder encoder = EncoderKit.encoder(factory);
        int heldHops = EncoderKit.readLimit(encoder);
        int bystanderDepth = Math.max(1, heldHops / 2);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = ConcurrentRun.daemonPool(POOL_SIZE_PAIR, CHECK_THREAD_PREFIX);
        try {
            Future<Boolean> blocked = pool.submit(() -> {
                String text = encoder.encode(new EncoderSamples.BlockingJsonable(
                        encoder, heldHops, entered, release));
                Verify.isTrue(text != null, name + ": the blocked call returned no text");
                return Boolean.TRUE;
            });
            ConcurrentRun.awaitLatch(entered, ConcurrentRun.PROBE_WAIT_SECONDS,
                    name + ": the blocked call never reached its depth", THREADS);
            Future<Boolean> bystander = pool.submit(() -> {
                List<Object> value = EncoderSamples.deepList(bystanderDepth);
                EncoderKit.compare(name + " (bystander)", value,
                        encodeParsed(encoder, name, value));
                return Boolean.TRUE;
            });
            ConcurrentRun.joinAll(Collections.singletonList(bystander), THREAD, THREADS);
            release.countDown();
            ConcurrentRun.joinAll(Collections.singletonList(blocked), THREAD, THREADS);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    /** Runs the body on every thread of the check, all released together, and joins them. */
    private static void runAll(IntConsumer body) {
        ExecutorService pool =
                ConcurrentRun.daemonPool(EncoderKit.THREAD_COUNT, CHECK_THREAD_PREFIX);
        try {
            CountDownLatch ready = new CountDownLatch(EncoderKit.THREAD_COUNT);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int thread = 0; thread < EncoderKit.THREAD_COUNT; thread++) {
                int number = thread;
                futures.add(pool.submit(() -> {
                    ConcurrentRun.awaitStart(ready, start, THREAD);
                    body.accept(number);
                    return Boolean.TRUE;
                }));
            }
            ConcurrentRun.awaitLatch(ready, START_TIMEOUT, THREADS);
            start.countDown();
            ConcurrentRun.joinAll(futures, THREAD, THREADS);
        } finally {
            pool.shutdownNow();
        }
    }

    private static Object encodeParsed(JsonEncoder encoder, String name, Object value) {
        String text = encoder.encode(value);
        Verify.isTrue(text != null, name + ": encode returned null instead of a text");
        return JsonReader.read(text).value();
    }

    private static String rowLabel(String name, int row) {
        return name + " (row " + row + ")";
    }

    /** Builds the fixed, deterministic value of a row. */
    private static Map<String, Object> sample(int row) {
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put(SAMPLE_INDEX, Integer.valueOf(row * 2));
        Map<String, Object> value = new LinkedHashMap<>();
        value.put(SAMPLE_INDEX, Integer.valueOf(row));
        value.put(SAMPLE_TEXT, "row \"" + row + "\"\né");
        value.put(SAMPLE_FLAGS, Arrays.asList(Boolean.TRUE, null, Integer.valueOf(row)));
        value.put(SAMPLE_NESTED, nested);
        return value;
    }
}

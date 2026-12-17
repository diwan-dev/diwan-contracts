// --- about start ---
// desc: Tests the failure, depth, safety, thread and null-result rules of the JSON encoder kit:
// one broken encoder per rule fails exactly the checks that read the broken behaviour, in every
// group.
// outline: EncoderBrokenFailureKitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.aristonis.diwan.contracts.support.BrokenKitTables.assertEveryNamedCheckExists;
import static org.aristonis.diwan.contracts.support.BrokenKitTables.assertFailsExactly;
import static org.aristonis.diwan.contracts.support.BrokenKitTables.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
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
class EncoderBrokenFailureKitTest {

    private static final String NOT_FINITE_TEXT = "NaN";
    private static final String NULL_TEXT = "null";
    private static final char REPLACEMENT_CHARACTER = (char) 0xFFFD;
    private static final int HIGHER_LIMIT = 1000;
    private static final int LIMIT_BELOW_CONTRACT = JsonEncoder.DEFAULT_MAX_DEPTH - 1;
    private static final String MARKER = "secret-value-42";
    private static final String SAFETY_PREFIX = "encoder.safety.";
    private static final String DEPTH_PREFIX = "encoder.depth.";
    private static final int RAISED_LIMIT = 600;
    private static final int SAFETY_CHECK_COUNT = 5;
    private static final String DEPTH_IS_PER_THREAD = "encoder.thread.depthIsPerThread";
    private static final Set<String> SHARED_DEPTH_MAY_FAIL =
            Set.of(DEPTH_IS_PER_THREAD, "encoder.thread.failuresAcrossThreads");

    /** One row per broken encoder; later groups append their rows to the end of this list. */
    static Stream<Arguments> brokenEncoders() {
        return Stream.of(
                row("writes NaN as the text NaN", WritesNotFiniteAsText::new,
                        "encoder.failure.notFinite", "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure", "encoder.safety.notFiniteNoValue",
                        "encoder.thread.failuresAcrossThreads"),
                row("substitutes a character for a lone surrogate", SubstitutesLoneSurrogate::new,
                        "encoder.failure.loneSurrogate", "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure",
                        "encoder.safety.loneSurrogateNoValue",
                        "encoder.thread.failuresAcrossThreads"),
                row("writes an unsupported type with toString", WritesUnsupportedAsText::new,
                        "encoder.failure.unsupportedType", "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure",
                        "encoder.safety.unsupportedTypeNoValue",
                        "encoder.thread.failuresAcrossThreads"),
                row("writes a key that is not a String with toString", WritesKeyAsText::new,
                        "encoder.failure.keyNotString", "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure", "encoder.safety.keyNotStringNoValue",
                        "encoder.thread.failuresAcrossThreads"),
                row("pretty form accepts NaN", PrettyAcceptsNotFinite::new,
                        "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure", "encoder.safety.notFiniteNoValue"),
                row("stays broken after one failure", StaysBrokenAfterFailure::new,
                        "encoder.failure.usableAfterFailure", "encoder.depth.restoredAfterFailure",
                        "encoder.thread.failuresAcrossThreads"),
                row("counts depth per call, not across re-entrant calls", CountsDepthPerCall::new,
                        "encoder.depth.selfJsonable", "encoder.depth.reentrantOverLimitFails",
                        "encoder.depth.restoredAfterFailure"),
                // The too-deep samples are nested one past the reported limit, so every check
                // that sends one sees a refusal that comes too late.
                row("allows a depth limit above the reported limit", HasHigherDepthLimit::new,
                        "encoder.depth.overLimitFails", "encoder.depth.selfJsonable",
                        "encoder.depth.reentrantOverLimitFails",
                        "encoder.depth.restoredAfterFailure", "encoder.depth.prettySameLimit",
                        "encoder.depth.arrayableAtLimitWritten",
                        "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure", "encoder.safety.tooDeepNoValue",
                        "encoder.thread.failuresAcrossThreads"),
                // The per-thread check holds a call at the limit, so a refusal there fails it too.
                row("reports a raised limit but refuses at the old one", ClaimsHigherLimit::new,
                        "encoder.depth.limitWritten", "encoder.depth.overLimitFails",
                        "encoder.depth.reentrantAtLimitWritten", "encoder.depth.prettySameLimit",
                        "encoder.depth.arrayableAtLimitWritten",
                        "encoder.thread.depthIsPerThread"),
                row("reports a limit of zero", ReportsZeroLimit::new, zeroLimitCheckNames()),
                row("pretty form has no depth limit", PrettyHasNoDepthLimit::new,
                        "encoder.depth.prettySameLimit", "encoder.depth.restoredAfterFailure",
                        "encoder.failure.prettyFailsTheSame",
                        "encoder.failure.usableAfterFailure", "encoder.safety.tooDeepNoValue"),
                row("does not restore the depth after a failure", KeepsDepthAfterFailure::new,
                        "encoder.depth.restoredAfterFailure",
                        "encoder.failure.usableAfterFailure",
                        "encoder.thread.failuresAcrossThreads"),
                row("puts the value of an unsupported type in a suppressed message",
                        () -> new LeaksInSuppressed(DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE),
                        "encoder.safety.unsupportedTypeNoValue"),
                row("puts the value of a bad key in a suppressed message",
                        () -> new LeaksInSuppressed(DiwanContractsErrorCode.JSON_KEY_NOT_STRING),
                        "encoder.safety.keyNotStringNoValue"),
                row("puts the value of a not finite carrier in a suppressed message",
                        () -> new LeaksInSuppressed(DiwanContractsErrorCode.JSON_NOT_FINITE),
                        "encoder.safety.notFiniteNoValue"),
                row("puts the value of a too deep list in a suppressed message",
                        () -> new LeaksInSuppressed(DiwanContractsErrorCode.JSON_TOO_DEEP),
                        "encoder.safety.tooDeepNoValue"),
                row("puts the value of a lone surrogate text in a suppressed message",
                        () -> new LeaksInSuppressed(DiwanContractsErrorCode.JSON_INVALID_TEXT),
                        "encoder.safety.loneSurrogateNoValue"),
                row("copies a library cause message that holds the value", CopiesCauseMessage::new,
                        "encoder.safety.unsupportedTypeNoValue",
                        "encoder.safety.keyNotStringNoValue", "encoder.safety.notFiniteNoValue",
                        "encoder.safety.tooDeepNoValue", "encoder.safety.loneSurrogateNoValue"),
                row("shares one output buffer between threads", SharesOutputBuffer::new,
                        "encoder.thread.sameResultsAcrossThreads",
                        "encoder.thread.failuresAcrossThreads",
                        "encoder.thread.depthIsPerThread"),
                row("does not count depth for an Arrayable", UncountedArrayableDepth::new,
                        "encoder.depth.selfArrayable", "encoder.depth.arrayableAtLimitWritten",
                        "encoder.depth.restoredAfterFailure"),
                row("writes null for a Jsonable that gives a null text",
                        WritesNullForNullJsonableText::new,
                        "encoder.failure.nullJsonableTextFails"),
                row("writes null for an Arrayable that gives a null map",
                        WritesNullForNullArrayableMap::new,
                        "encoder.failure.nullArrayableMapFails"),
                row("wraps a user exception from toJson or toMap", WrapsUserException::new,
                        "encoder.failure.userExceptionPassesThrough"),
                // The over-limit context depth is the limit itself, so overLimitFails reads it too;
                // the per-thread check holds a call at the limit, so it fails as well.
                row("refuses the level at the depth limit", RefusesTheLevelAtTheLimit::new,
                        "encoder.depth.limitWritten", "encoder.depth.overLimitFails",
                        "encoder.depth.reentrantAtLimitWritten", "encoder.depth.prettySameLimit",
                        "encoder.depth.arrayableAtLimitWritten",
                        "encoder.thread.depthIsPerThread"),
                // The self-referencing map ends in the fixed bound, not in the depth failure.
                row("does not count depth for a Map", UncountedMapDepth::new,
                        "encoder.depth.selfMap", "encoder.depth.restoredAfterFailure"),
                row("returns null from encode and encodePretty", ReturnsNull::new,
                        everyCheckName()));
    }

    /** The name of every depth check, read from the kit itself so none is missed. */
    private static String[] depthCheckNames() {
        return BrokenKitTables.allChecks(ReferenceJsonEncoder::new).stream()
                .map(ContractCheck::name)
                .filter(name -> name.startsWith(DEPTH_PREFIX))
                .toArray(String[]::new);
    }

    /** The depth checks and the other checks that read the limit of the encoder. */
    private static String[] zeroLimitCheckNames() {
        List<String> names = new ArrayList<>(Arrays.asList(depthCheckNames()));
        names.addAll(Arrays.asList("encoder.failure.prettyFailsTheSame",
                "encoder.failure.usableAfterFailure", "encoder.safety.tooDeepNoValue",
                "encoder.thread.failuresAcrossThreads", DEPTH_IS_PER_THREAD));
        return names.toArray(new String[0]);
    }

    /** The name of every check of the kit, read from the kit itself so none is missed. */
    private static String[] everyCheckName() {
        return BrokenKitTables.allChecks(ReferenceJsonEncoder::new).stream()
                .map(ContractCheck::name)
                .toArray(String[]::new);
    }

    @Test
    void everyNamedCheckExistsInTheKit() {
        assertEveryNamedCheckExists(brokenEncoders());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenEncoders")
    void brokenEncoderFailsExactlyTheChecksItBreaks(
            String label, Set<String> expected, Supplier<ReferenceJsonEncoder> factory) {
        assertFailsExactly(expected, factory);
    }

    /**
     * The counter shared by every thread is refused by the depth-per-thread check. Other threads
     * writing a too deep list at the same moment can also make the failures check fail, which
     * depends on timing, so that one name is allowed but not required.
     */
    @Test
    void sharedDepthCounterFailsTheDepthIsPerThreadCheck() {
        // Arrange
        List<ContractCheck> checks = BrokenKitTables.allChecks(SharesDepthAcrossThreads::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(failed.contains(DEPTH_IS_PER_THREAD), failed.toString());
        assertTrue(failed.size() <= 1 || failed.equals(SHARED_DEPTH_MAY_FAIL), failed.toString());
    }

    @Test
    void safetyFailureTextNeverPrintsTheMarker() {
        // Arrange
        List<ContractCheck> checks = BrokenKitTables.allChecks(CopiesCauseMessage::new);
        int seen = 0;

        // Act and Assert
        for (ContractCheck check : checks) {
            if (!check.name().startsWith(SAFETY_PREFIX)) {
                continue;
            }
            seen++;
            AssertionError failure = assertThrows(AssertionError.class, check::run);
            assertFalse(fullTrace(failure).contains(MARKER), check.name());
        }
        assertEquals(SAFETY_CHECK_COUNT, seen);
    }

    private static String fullTrace(Throwable failure) {
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    private static boolean isNotFinite(Object value) {
        if (value instanceof Double) {
            double d = ((Double) value).doubleValue();
            return Double.isNaN(d) || Double.isInfinite(d);
        }
        if (value instanceof Float) {
            float f = ((Float) value).floatValue();
            return Float.isNaN(f) || Float.isInfinite(f);
        }
        return false;
    }

    private static boolean isSupported(Object value) {
        return value == null || value instanceof String || value instanceof Boolean
                || value instanceof Jsonable || value instanceof List || value instanceof Map
                || value instanceof Arrayable || value instanceof Float
                || value instanceof Double || value instanceof BigDecimal
                || value instanceof BigInteger || value instanceof Integer
                || value instanceof Long || value instanceof Short || value instanceof Byte;
    }

    /** Writes every non-finite Float or Double as the quoted text NaN instead of refusing it. */
    private static class WritesNotFiniteAsText extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            if (isNotFinite(number)) {
                writeString(out, NOT_FINITE_TEXT);
                return;
            }
            super.writeNumber(out, number);
        }
    }

    /** Replaces a lone or reversed surrogate with U+FFFD, in values and in keys. */
    private static class SubstitutesLoneSurrogate extends ReferenceJsonEncoder {
        @Override
        protected void writeString(StringBuilder out, String text) {
            StringBuilder repaired = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char unit = text.charAt(i);
                boolean isPair = Character.isHighSurrogate(unit) && i + 1 < text.length()
                        && Character.isLowSurrogate(text.charAt(i + 1));
                if (isPair) {
                    repaired.append(unit).append(text.charAt(++i));
                } else if (Character.isSurrogate(unit)) {
                    repaired.append(REPLACEMENT_CHARACTER);
                } else {
                    repaired.append(unit);
                }
            }
            super.writeString(out, repaired.toString());
        }
    }

    /** Writes a value of a type the encoder does not support as the string of its toString. */
    private static class WritesUnsupportedAsText extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (isSupported(value)) {
                super.writeValue(out, value, indent);
                return;
            }
            writeString(out, value.toString());
        }
    }

    /** Writes a key that is not a String as the string of its toString; null reads null. */
    private static class WritesKeyAsText extends ReferenceJsonEncoder {
        @Override
        protected void writeKey(StringBuilder out, Object key) {
            if (key instanceof String) {
                super.writeKey(out, key);
                return;
            }
            writeString(out, String.valueOf(key));
        }
    }

    /** Refuses a non-finite number in the compact form but writes null for it when pretty. */
    private static class PrettyAcceptsNotFinite extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (indent >= 0 && isNotFinite(value)) {
                out.append(NULL_TEXT);
                return;
            }
            super.writeValue(out, value, indent);
        }
    }

    /** Returns null from every encode that follows a failed one on the same instance. */
    private static class StaysBrokenAfterFailure extends ReferenceJsonEncoder {
        private volatile boolean isBroken;

        @Override
        public String encode(Object value) {
            if (isBroken) {
                return null;
            }
            try {
                return super.encode(value);
            } catch (DiwanContractsJsonEncodingException failure) {
                isBroken = true;
                throw failure;
            }
        }
    }

    /** Keeps its own per-thread depth count; subclasses change the limit or the counting. */
    private abstract static class OwnDepthEncoder extends ReferenceJsonEncoder {
        private final ThreadLocal<Integer> ownDepth = ThreadLocal.withInitial(() -> 0);

        protected int limit() {
            return maxDepth();
        }

        protected int depthCount() {
            return ownDepth.get();
        }

        protected void setDepthCount(int count) {
            ownDepth.set(count);
        }

        @Override
        protected void depthEnter() {
            int next = depthCount() + 1;
            if (next > limit()) {
                throw new DiwanContractsJsonTooDeepException(limit(), next);
            }
            setDepthCount(next);
        }

        @Override
        protected void depthLeave() {
            setDepthCount(depthCount() - 1);
        }
    }

    /** Starts the depth count at zero in every encode call, so a re-entrant call has its own. */
    private static class CountsDepthPerCall extends OwnDepthEncoder {
        @Override
        public String encode(Object value) {
            int outer = depthCount();
            setDepthCount(0);
            try {
                return super.encode(value);
            } finally {
                setDepthCount(outer);
            }
        }
    }

    /** Refuses a level only above a limit that is higher than the contract limit. */
    private static class HasHigherDepthLimit extends OwnDepthEncoder {
        @Override
        protected int limit() {
            return HIGHER_LIMIT;
        }
    }

    /** Reports a limit of 600 levels but refuses at the default limit of 512. */
    private static class ClaimsHigherLimit extends OwnDepthEncoder {
        @Override
        public int maxDepth() {
            return RAISED_LIMIT;
        }

        @Override
        protected int limit() {
            return DEFAULT_MAX_DEPTH;
        }
    }

    /** Reports a limit of zero, which is outside the range the depth checks run for. */
    private static class ReportsZeroLimit extends OwnDepthEncoder {
        @Override
        public int maxDepth() {
            return 0;
        }

        @Override
        protected int limit() {
            return DEFAULT_MAX_DEPTH;
        }
    }

    /** Refuses a level already at the contract limit: the test is "at least", not "above". */
    private static class RefusesTheLevelAtTheLimit extends OwnDepthEncoder {
        @Override
        protected int limit() {
            return LIMIT_BELOW_CONTRACT;
        }
    }

    /**
     * Gives no level back once a failure has unwound, so every later write of a normal value is
     * judged too deep; that refusal is then returned as no text.
     */
    private static class KeepsDepthAfterFailure extends OwnDepthEncoder {
        private final ThreadLocal<Boolean> hasLeaked = ThreadLocal.withInitial(() -> Boolean.FALSE);

        @Override
        public String encode(Object value) {
            boolean wasLeaking = hasLeaked.get().booleanValue();
            try {
                return super.encode(value);
            } catch (DiwanContractsJsonEncodingException failure) {
                boolean isTooDeep =
                        DiwanContractsErrorCode.JSON_TOO_DEEP.equals(failure.errorCode());
                if (wasLeaking && isTooDeep) {
                    return null;
                }
                throw failure;
            }
        }

        @Override
        protected void depthEnter() {
            int next = depthCount() + 1;
            if (next > limit()) {
                hasLeaked.set(Boolean.TRUE);
                throw new DiwanContractsJsonTooDeepException(limit(), next);
            }
            setDepthCount(next);
        }

        @Override
        protected void depthLeave() {
            if (!hasLeaked.get().booleanValue()) {
                super.depthLeave();
            }
        }
    }

    /** Counts no depth while writing the pretty form, so only the compact form has a limit. */
    private static class PrettyHasNoDepthLimit extends ReferenceJsonEncoder {
        private final ThreadLocal<Boolean> isPretty = ThreadLocal.withInitial(() -> Boolean.FALSE);

        @Override
        public String encodePretty(Object value) {
            isPretty.set(Boolean.TRUE);
            try {
                return super.encodePretty(value);
            } finally {
                isPretty.remove();
            }
        }

        @Override
        protected void depthEnter() {
            if (!isPretty.get().booleanValue()) {
                super.depthEnter();
            }
        }

        @Override
        protected void depthLeave() {
            if (!isPretty.get().booleanValue()) {
                super.depthLeave();
            }
        }
    }

    /** Counts the nesting depth in one counter that every thread of the encoder shares. */
    private static class SharesDepthAcrossThreads extends ReferenceJsonEncoder {
        private final AtomicInteger sharedDepth = new AtomicInteger();

        @Override
        protected void depthEnter() {
            int next = sharedDepth.incrementAndGet();
            if (next > maxDepth()) {
                sharedDepth.decrementAndGet();
                throw new DiwanContractsJsonTooDeepException(maxDepth(), next);
            }
        }

        @Override
        protected void depthLeave() {
            sharedDepth.decrementAndGet();
        }
    }

    /**
     * Keeps the text of each call in one buffer that every thread shares. The first call of
     * every other thread appends its text in two halves with a meeting of all threads between
     * them, so the threads interleave the same way on every run; later calls are atomic. A
     * call on the thread that built the encoder never waits, so a single thread cannot block.
     */
    private static class SharesOutputBuffer extends ReferenceJsonEncoder {
        /** The thread count of the kit's concurrency checks. */
        private static final int THREAD_COUNT = 8;
        private static final long MEETING_SECONDS = 5;

        private final StringBuilder shared = new StringBuilder();
        private final CyclicBarrier meeting = new CyclicBarrier(THREAD_COUNT);
        private final Thread owner = Thread.currentThread();
        private final ThreadLocal<Boolean> isInside = ThreadLocal.withInitial(() -> Boolean.FALSE);
        private final ThreadLocal<Boolean> hasMet = ThreadLocal.withInitial(() -> Boolean.FALSE);

        @Override
        public String encode(Object value) {
            if (isInside.get().booleanValue()) {
                return super.encode(value);
            }
            isInside.set(Boolean.TRUE);
            try {
                String own = super.encode(value);
                if (Thread.currentThread() == owner || hasMet.get().booleanValue()) {
                    return replaceAndRead(own);
                }
                hasMet.set(Boolean.TRUE);
                return interleave(own);
            } finally {
                isInside.remove();
            }
        }

        private String replaceAndRead(String own) {
            synchronized (shared) {
                shared.setLength(0);
                shared.append(own);
                return shared.toString();
            }
        }

        private String interleave(String own) {
            int half = own.length() / 2;
            append(own.substring(0, half));
            meet();
            append(own.substring(half));
            meet();
            synchronized (shared) {
                return shared.toString();
            }
        }

        private void append(String part) {
            synchronized (shared) {
                shared.append(part);
            }
        }

        private void meet() {
            try {
                meeting.await(MEETING_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while waiting for the threads");
            } catch (BrokenBarrierException | TimeoutException notMet) {
                throw new IllegalStateException("the threads did not meet");
            }
        }
    }

    /**
     * Writes an Arrayable without counting a level, with a fixed bound of its own so a value
     * that holds itself ends with an exception instead of a stack overflow.
     */
    private static class UncountedArrayableDepth extends ReferenceJsonEncoder {
        private static final int RUNAWAY_LEVELS = 2000;
        private final ThreadLocal<Integer> levels = ThreadLocal.withInitial(() -> 0);

        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Arrayable) || value instanceof Jsonable) {
                super.writeValue(out, value, indent);
                return;
            }
            Map<?, ?> map = ((Arrayable<?, ?>) value).toMap();
            if (map == null) {
                throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
            }
            int level = levels.get() + 1;
            if (level > RUNAWAY_LEVELS) {
                throw new IllegalStateException("runaway nesting");
            }
            levels.set(level);
            try {
                writeMap(out, map, indent);
            } finally {
                levels.set(level - 1);
            }
        }
    }

    /**
     * Writes a Map without counting a level, with a fixed bound of its own so a map that holds
     * itself ends with an exception instead of a stack overflow.
     */
    private static class UncountedMapDepth extends ReferenceJsonEncoder {
        private static final int RUNAWAY_LEVELS = 2000;
        private final ThreadLocal<Integer> levels = ThreadLocal.withInitial(() -> 0);

        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            boolean isPlainMap = value instanceof Map && !(value instanceof Jsonable)
                    && !(value instanceof Arrayable);
            if (!isPlainMap) {
                super.writeValue(out, value, indent);
                return;
            }
            int level = levels.get() + 1;
            if (level > RUNAWAY_LEVELS) {
                throw new IllegalStateException("runaway nesting");
            }
            levels.set(level);
            try {
                writeMap(out, (Map<?, ?>) value, indent);
            } finally {
                levels.set(level - 1);
            }
        }
    }

    /** Writes the text null for a Jsonable whose text is null, instead of refusing it. */
    private static class WritesNullForNullJsonableText extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (value instanceof Jsonable) {
                String text = ((Jsonable) value).toJson(this);
                out.append(text == null ? NULL_TEXT : text);
                return;
            }
            super.writeValue(out, value, indent);
        }
    }

    /** Writes the text null for an Arrayable whose map is null, instead of refusing it. */
    private static class WritesNullForNullArrayableMap extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            if (!(value instanceof Arrayable) || value instanceof Jsonable) {
                super.writeValue(out, value, indent);
                return;
            }
            Map<?, ?> map = ((Arrayable<?, ?>) value).toMap();
            if (map == null) {
                out.append(NULL_TEXT);
                return;
            }
            depthEnter();
            try {
                writeMap(out, map, indent);
            } finally {
                depthLeave();
            }
        }
    }

    /** Wraps any user exception from a value into a refusal of the value's type. */
    private static class WrapsUserException extends ReferenceJsonEncoder {
        @Override
        protected void writeValue(StringBuilder out, Object value, int indent) {
            try {
                super.writeValue(out, value, indent);
            } catch (DiwanContractsJsonEncodingException failure) {
                throw failure;
            } catch (RuntimeException userFailure) {
                throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
            }
        }
    }

    /** Returns null instead of a text from both the compact and the pretty form. */
    private static class ReturnsNull extends ReferenceJsonEncoder {
        @Override
        public String encode(Object value) {
            return null;
        }

        @Override
        public String encodePretty(Object value) {
            return null;
        }
    }

    /** Fails like the reference encoder, then adds a leak of the value to the failure. */
    private abstract static class LeaksValue extends ReferenceJsonEncoder {
        abstract boolean isLeaked(ErrorCode code);

        abstract void leak(DiwanContractsJsonEncodingException failure, String valueText);

        @Override
        public String encode(Object value) {
            try {
                return super.encode(value);
            } catch (DiwanContractsJsonEncodingException failure) {
                if (isLeaked(failure.errorCode())) {
                    leak(failure, String.valueOf(value));
                }
                throw failure;
            }
        }
    }

    /** Adds the text of the value as a suppressed exception, for one error code only. */
    private static class LeaksInSuppressed extends LeaksValue {
        private final ErrorCode leakedCode;

        LeaksInSuppressed(ErrorCode leakedCode) {
            this.leakedCode = leakedCode;
        }

        @Override
        boolean isLeaked(ErrorCode code) {
            return leakedCode.equals(code);
        }

        @Override
        void leak(DiwanContractsJsonEncodingException failure, String valueText) {
            failure.addSuppressed(new RuntimeException("value: " + valueText));
        }
    }

    /** Wraps a library failure whose message holds the value and copies it as the cause. */
    private static class CopiesCauseMessage extends LeaksValue {
        @Override
        boolean isLeaked(ErrorCode code) {
            return true;
        }

        @Override
        void leak(DiwanContractsJsonEncodingException failure, String valueText) {
            if (failure.getCause() == null) {
                failure.initCause(new IllegalStateException("library: " + valueText));
            }
        }
    }
}

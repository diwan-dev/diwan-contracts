// --- about start ---
// desc: The threshold, empty-value and unavailable-source checks of the verifier contract.
// outline: VerifierChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;
import org.aristonis.diwan.contracts.validation.UncompromisedVerifier;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationVerifierUnavailableException;

/**
 * The checks of the threshold rules, the empty-value rule and the unavailable-source rules of an
 * {@link UncompromisedVerifier}.
 *
 * <p>Check names have the shape {@code verifier.<group>.<rule>} and never change once shipped.
 * Every check builds its own source and its own verifier from the factory, so no check depends on
 * another. The value that a check passes to a failing source and the marker inside the failure
 * signals are texts that must never reach the error the verifier throws.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class VerifierChecks {

    private static final String VERIFIER = "uncompromised verifier";
    private static final String PLAIN = "plain-value";
    private static final String ZERO = "0";
    private static final String VALUE_MARKER = "value-marker-23";
    private static final String SOURCE_MARKER = "source-marker-31";
    private static final int LIMIT = 3;

    private VerifierChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of a verifier over a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("verifier.threshold.atLimitPasses",
                () -> atLimitPasses(factory)));
        checks.add(new ContractCheck("verifier.threshold.aboveLimitFails",
                () -> aboveLimitFails(factory)));
        checks.add(new ContractCheck("verifier.threshold.negativeRejected",
                () -> negativeRejected(factory)));
        checks.add(new ContractCheck("verifier.empty.failsWithoutAsking",
                () -> failsWithoutAsking(factory)));
        checks.add(new ContractCheck("verifier.empty.zeroIsAValue", () -> zeroIsAValue(factory)));
        checks.add(new ContractCheck("verifier.unavailable.unreachableThrows",
                () -> unavailableThrows(factory, FakeSource.unreachable())));
        checks.add(new ContractCheck("verifier.unavailable.errorAnswerThrows",
                () -> unavailableThrows(factory, FakeSource.errorAnswer())));
        checks.add(new ContractCheck("verifier.unavailable.neverPasses",
                () -> neverPasses(factory)));
        return checks;
    }

    private static UncompromisedVerifier verifier(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory,
            VerifierSource source) {
        return Verify.built(() -> factory.apply(source), VERIFIER);
    }

    private static void atLimitPasses(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        FakeSource atLimit = FakeSource.counting(LIMIT);
        FakeSource unseen = FakeSource.counting(0);

        boolean limitResult = verifier(factory, atLimit).verify(PLAIN, LIMIT);
        boolean zeroResult = verifier(factory, unseen).verify(PLAIN, 0);

        Verify.isTrue(limitResult, "a value seen exactly threshold times must pass");
        Verify.isTrue(zeroResult, "a value seen 0 times must pass with threshold 0");
    }

    private static void aboveLimitFails(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        FakeSource oneAbove = FakeSource.counting(LIMIT + 1);
        FakeSource seenOnce = FakeSource.counting(1);

        boolean limitResult = verifier(factory, oneAbove).verify(PLAIN, LIMIT);
        boolean zeroResult = verifier(factory, seenOnce).verify(PLAIN, 0);

        Verify.isTrue(!limitResult, "a value seen threshold plus 1 times must fail");
        Verify.isTrue(!zeroResult, "a value seen once must fail with threshold 0");
    }

    private static void negativeRejected(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        UncompromisedVerifier verifier = verifier(factory, FakeSource.counting(0));

        expectIllegalArgument(() -> verifier.verify(PLAIN, -1), "threshold -1");
        expectIllegalArgument(() -> verifier.verify(PLAIN, Integer.MIN_VALUE),
                "the lowest threshold");
    }

    private static void failsWithoutAsking(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        FakeSource source = FakeSource.counting(0);
        UncompromisedVerifier verifier = verifier(factory, source);

        boolean atZero = verifier.verify("", 0);
        boolean atLimit = verifier.verify("", LIMIT);

        Verify.isTrue(!atZero, "an empty value must fail with threshold 0");
        Verify.isTrue(!atLimit, "an empty value must fail with a higher threshold");
        Verify.isTrue(source.asked().isEmpty(), "an empty value must not be sent to the source");
    }

    private static void zeroIsAValue(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        FakeSource passing = FakeSource.counting(LIMIT);
        FakeSource failing = FakeSource.counting(LIMIT + 1);

        boolean passed = verifier(factory, passing).verify(ZERO, LIMIT);
        boolean failed = verifier(factory, failing).verify(ZERO, LIMIT);

        Verify.isTrue(passed, "the value \"0\" must pass when the source count is at the limit");
        Verify.isTrue(!failed,
                "the value \"0\" must fail when the source count is above the limit");
        Verify.isTrue(passing.asked().equals(Collections.singletonList(ZERO)),
                "the value \"0\" must be sent to the source exactly once");
    }

    private static void unavailableThrows(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory, FakeSource source) {
        UncompromisedVerifier verifier = verifier(factory, source);

        DiwanContractsValidationVerifierUnavailableException thrown =
                Verify.expectCoded(DiwanContractsValidationVerifierUnavailableException.class,
                        DiwanContractsErrorCode.VALIDATION_VERIFIER_UNAVAILABLE,
                        () -> verifier.verify(VALUE_MARKER, LIMIT));

        Verify.isTrue(thrown.errorCode().kind() == ErrorKind.TRANSIENT,
                "the unavailable error must have the kind TRANSIENT");
        Verify.noProblems(leaks(thrown));
    }

    private static void neverPasses(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        List<String> problems = new ArrayList<>();
        List<Supplier<FakeSource>> sources = Arrays.<Supplier<FakeSource>>asList(
                FakeSource::unreachable, FakeSource::errorAnswer);
        int[] thresholds = {0, LIMIT, Integer.MAX_VALUE};
        for (Supplier<FakeSource> source : sources) {
            for (int threshold : thresholds) {
                UncompromisedVerifier verifier = verifier(factory, source.get());
                if (passes(verifier, threshold)) {
                    problems.add("a failing source returned true with threshold " + threshold);
                }
            }
        }
        Verify.noProblems(problems);
    }

    private static boolean passes(UncompromisedVerifier verifier, int threshold) {
        try {
            return verifier.verify(VALUE_MARKER, threshold);
        } catch (DiwanContractsValidationException expected) {
            return false;
        }
    }

    private static List<String> leaks(DiwanContractsValidationException thrown) {
        List<String> problems = new ArrayList<>();
        if (thrown.getCause() != null) {
            problems.add("the unavailable error must carry no cause");
        }
        if (thrown.getSuppressed().length != 0) {
            problems.add("the unavailable error must carry no suppressed error");
        }
        String message = String.valueOf(thrown.getMessage());
        String context = thrown.context().toString();
        String trace = traceOf(thrown);
        for (String marker : Arrays.asList(VALUE_MARKER, SOURCE_MARKER)) {
            if (message.contains(marker)) {
                problems.add("the message of the unavailable error repeats a marker text");
            }
            if (context.contains(marker)) {
                problems.add("the context of the unavailable error repeats a marker text");
            }
            if (trace.contains(marker)) {
                problems.add("the trace of the unavailable error repeats a marker text");
            }
        }
        return problems;
    }

    private static String traceOf(Throwable failure) {
        StringWriter text = new StringWriter();
        failure.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    private static void expectIllegalArgument(Runnable action, String what) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        } catch (RuntimeException error) {
            throw new AssertionError(
                    "expected an IllegalArgumentException for " + what + " but got "
                            + error.getClass().getName(),
                    Verify.valueFree(error));
        }
        Verify.fail("expected an IllegalArgumentException for " + what
                + " but nothing was thrown");
    }

    /** The source the kit hands to the verifier under test: a fixed count or a failure signal. */
    private static final class FakeSource implements VerifierSource {

        private final int count;
        private final Supplier<RuntimeException> failure;
        private final List<String> asked = new ArrayList<>();

        private FakeSource(int count, Supplier<RuntimeException> failure) {
            this.count = count;
            this.failure = failure;
        }

        static FakeSource counting(int count) {
            return new FakeSource(count, null);
        }

        static FakeSource unreachable() {
            return new FakeSource(0, () -> new VerifierSource.Unreachable(SOURCE_MARKER));
        }

        static FakeSource errorAnswer() {
            return new FakeSource(0, () -> new VerifierSource.ErrorAnswer(SOURCE_MARKER));
        }

        List<String> asked() {
            return asked;
        }

        @Override
        public int timesSeen(CharSequence value) {
            asked.add(value.toString());
            if (failure != null) {
                throw failure.get();
            }
            return count;
        }
    }
}

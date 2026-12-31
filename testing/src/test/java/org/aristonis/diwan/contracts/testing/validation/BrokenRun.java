// --- about start ---
// desc: Test-only broken validators that break how often or when the run happens, how a
// throwing rule is handled, and what a result call made during the run gets. A rerun goes
// through the rule-list step, so a type rule is cast and not called as a field rule.
// outline: BrokenRun, cases, RerunsEveryCall, BagDoesNotRun, RunsAtMake, ChangesResult,
// SwallowsRuleException, WrapsException, RerunsAfterThrow, KeepsRunningAfterThrow,
// CatchesRuntimeOnly, RethrowsEqualCopy, SwallowsAfterRuleException, ReentersFreely,
// ReentersFreelyInAfterRule, RefusalPoisonsRun, ReentersUntilStackOverflow, GuardsOnlyFails,
// RunsARepeatedRuleTwice, RunsARepeatedImplicitRuleTwice, SkipsARuleEqualToOneThatPassed
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * Broken variants of the reference validator whose defect is in the run itself: a rerun, a bag
 * that does not run, a run at make, a result that changes between calls, a throwing rule that is
 * swallowed, wrapped, rerun or stored only in part, and a result call made while the run is
 * going that is answered, poisons the run or never ends, or is refused only inside {@code fails},
 * and a rule called twice for one list or skipped because an equal one passed.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step.
 *
 * <p>Thread safety: stateless; the nested validators are not thread safe, like their parent.
 */
final class BrokenRun {

    private BrokenRun() {}

    /**
     * Builds the cases of this holder.
     *
     * @return a new list of cases in table order
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "RerunsEveryCall",
                        new ReferenceFactory(RerunsEveryCall::new),
                        "validator.run.onceOverEveryResultCall",
                        "validator.progress.validatorUsableAfterRefusal",
                        "validator.implicit.failureSkipsRestOfPath"));
        cases.add(
                new BrokenCase<>(
                        "BagDoesNotRun",
                        new ReferenceFactory(BagDoesNotRun::new),
                        "validator.run.getMessageBagRuns",
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.throwing.errorRethrownSame",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.progress.validatorUsableAfterRefusal"));
        cases.add(
                new BrokenCase<>(
                        "RunsAtMake",
                        new ReferenceFactory(RunsAtMake::new),
                        "validator.validated.parentMapWithNoRuledChildIsEmpty",
                        "validator.run.onceOverEveryResultCall",
                        "validator.run.makeRunsNothing",
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.laterCallsRethrowSame",
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.throwing.ruleNotRunAgain",
                        "validator.throwing.endsTheRun",
                        "validator.throwing.errorRethrownSame",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.sometimes.trueAddsFalseSkips",
                        "validator.sometimes.addsAtEndInCallOrder",
                        "validator.sometimes.conditionAtCallOnReadOnlyView",
                        "validator.sometimes.copiesListsAtCall",
                        "validator.sometimes.throwingConditionPropagates",
                        "validator.after.runsOnceAfterFieldRulesInOrder",
                        "validator.after.attributeEmptyAndInputView",
                        "validator.after.errorsCarryRuleNameAndAttribute",
                        "validator.leak.fullTraceAndFieldPath",
                        "validator.type.inputUnchanged",
                        "validator.type.duplicateRejectedAtSometimes",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.stopsOnFailure.appliesAcrossLists",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.stopOnFirstFailure.failingListFinishes",
                        "validator.stopOnFirstFailure.stopsBetweenPaths",
                        "validator.stopOnFirstFailure.failureOnOtherAttributeStops",
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.stopOnFirstFailure.refusedOnceRun",
                        "validator.casts.allowsNullIsNotCast",
                        "validator.casts.lastListDecides",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops",
                        "validator.casts.castThrowEndsRun",
                        "validator.casts.typeRuleGetsNoView",
                        "validator.input.missingCallsValidateMissing",
                        "validator.fields.mistakenPathThrows",
                        "validator.fields.afterRuleReadsPlainNames",
                        "validator.fields.ruleKeyNamesTheHoldingList",
                        "validator.report.afterRuleKeyIsTheField"));
        cases.add(
                new BrokenCase<>(
                        "ChangesResult",
                        new ReferenceFactory(ChangesResult::new),
                        "validator.run.sameResultOnLaterCalls",
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.throwing.errorRethrownSame",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.progress.validatorUsableAfterRefusal",
                        "validator.after.errorsCarryRuleNameAndAttribute",
                        "validator.make.copiesDataAndRules",
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.validated.throwsFailedWithErrors",
                        "validator.readOnly.errorsAndFieldResults",
                        "validator.type.failedCastSkipsListRules",
                        "validator.stopsOnFailure.placeInListDoesNotMatter",
                        "validator.implicit.failureSkipsRestOfPath",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops"));
        cases.add(
                new BrokenCase<>(
                        "SwallowsRuleException",
                        new ReferenceFactory(SwallowsRuleException::new),
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.laterCallsRethrowSame",
                        "validator.throwing.endsTheRun",
                        "validator.leak.fullTraceAndFieldPath",
                        "validator.stopOnFirstFailure.refusedOnceRun",
                        "validator.casts.castThrowEndsRun",
                        "validator.fields.mistakenPathThrows"));
        cases.add(
                new BrokenCase<>(
                        "WrapsException",
                        new ReferenceFactory(WrapsException::new),
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.laterCallsRethrowSame",
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.casts.castThrowEndsRun",
                        "validator.throwing.endsTheRun",
                        "validator.fields.mistakenPathThrows"));
        cases.add(
                new BrokenCase<>(
                        "RerunsAfterThrow",
                        new ReferenceFactory(RerunsAfterThrow::new),
                        "validator.throwing.ruleNotRunAgain",
                        "validator.casts.castThrowEndsRun",
                        "validator.fields.mistakenPathThrows"));
        cases.add(
                new BrokenCase<>(
                        "KeepsRunningAfterThrow",
                        new ReferenceFactory(KeepsRunningAfterThrow::new),
                        "validator.throwing.endsTheRun",
                        "validator.casts.castThrowEndsRun",
                        "validator.fields.mistakenPathThrows"));
        cases.add(
                new BrokenCase<>(
                        "CatchesRuntimeOnly",
                        new ReferenceFactory(CatchesRuntimeOnly::new),
                        "validator.throwing.errorRethrownSame",
                        "validator.casts.castThrowEndsRun"));
        cases.add(
                new BrokenCase<>(
                        "RethrowsEqualCopy",
                        new ReferenceFactory(RethrowsEqualCopy::new),
                        "validator.throwing.firstCallRethrows",
                        "validator.throwing.laterCallsRethrowSame",
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.casts.castThrowEndsRun",
                        "validator.throwing.endsTheRun",
                        "validator.fields.mistakenPathThrows"));
        cases.add(
                new BrokenCase<>(
                        "SwallowsAfterRuleException",
                        new ReferenceFactory(SwallowsAfterRuleException::new),
                        "validator.throwing.afterRuleFirstCallRethrows",
                        "validator.fields.afterRuleReadsPlainNames"));
        cases.add(
                new BrokenCase<>(
                        "ReentersFreely",
                        new ReferenceFactory(ReentersFreely::new),
                        "validator.progress.resultCallInFieldRuleRefused"));
        cases.add(
                new BrokenCase<>(
                        "ReentersFreelyInAfterRule",
                        new ReferenceFactory(ReentersFreelyInAfterRule::new),
                        "validator.progress.resultCallInAfterRuleRefused"));
        cases.add(
                new BrokenCase<>(
                        "RefusalPoisonsRun",
                        new ReferenceFactory(RefusalPoisonsRun::new),
                        "validator.progress.validatorUsableAfterRefusal"));
        cases.add(
                new BrokenCase<>(
                        "ReentersUntilStackOverflow",
                        new ReferenceFactory(ReentersUntilStackOverflow::new),
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused"));
        cases.add(
                new BrokenCase<>(
                        "GuardsOnlyFails",
                        new ReferenceFactory(GuardsOnlyFails::new),
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused"));
        cases.add(
                new BrokenCase<>(
                        "RunsARepeatedRuleTwice",
                        new ReferenceFactory(RunsARepeatedRuleTwice::new),
                        "validator.run.sameRuleTwiceInAListRunsOnce"));
        cases.add(
                new BrokenCase<>(
                        "RunsARepeatedImplicitRuleTwice",
                        new ReferenceFactory(RunsARepeatedImplicitRuleTwice::new),
                        "validator.run.sameRuleTwiceInAListRunsOnce"));
        cases.add(
                new BrokenCase<>(
                        "SkipsARuleEqualToOneThatPassed",
                        new ReferenceFactory(SkipsARuleEqualToOneThatPassed::new),
                        "validator.run.equalRulesInAListBothRun"));
        return cases;
    }

    /** Runs the rules again on every result call after the first, unless a throw is stored. */
    private static final class RerunsEveryCall extends ReferenceValidator {

        private final Map<String, List<ValidationRule>> ruleMap;
        private boolean isRerunning;
        private boolean hasRunOnce;

        RerunsEveryCall(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.ruleMap = new LinkedHashMap<>(rules);
        }

        @Override
        protected void run() {
            super.run();
            if (!hasRunOnce) {
                hasRunOnce = true;
                return;
            }
            isRerunning = true;
            try {
                for (Map.Entry<String, List<ValidationRule>> entry : ruleMap.entrySet()) {
                    runRuleList(entry.getKey(), entry.getValue());
                }
            } finally {
                isRerunning = false;
            }
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            if (!isRerunning) {
                super.recordFailure(field, text, rule);
            }
        }
    }

    /** Returns an empty bag when the bag is the first result call, without running. */
    private static final class BagDoesNotRun extends ReferenceValidator {

        private boolean hasRun;

        BagDoesNotRun(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            hasRun = true;
            super.run();
        }

        @Override
        public MessageBag getMessageBag() {
            if (!hasRun) {
                return new InMemoryMessageBag();
            }
            return super.getMessageBag();
        }
    }

    /** Runs {@code fails()} while it is being made. */
    private static final class RunsAtMake extends ReferenceValidator {

        RunsAtMake(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            fails();
        }
    }

    /** Returns an empty error result from the second {@code errors()} call on. */
    private static final class ChangesResult extends ReferenceValidator {

        private int calls;

        ChangesResult(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            calls++;
            if (calls > 1) {
                return ReferenceErrors.of(Collections.<ValidationError>emptyList());
            }
            return super.errors();
        }
    }

    /** Catches a field rule's exception and records nothing, so the run goes on. */
    private static final class SwallowsRuleException extends ReferenceValidator {

        SwallowsRuleException(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            try {
                super.callFieldRule(rule, path, value, failures);
            } catch (RuntimeException swallowed) {
                // the defect: the rule's exception is dropped
            }
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            try {
                super.callMissingRule(rule, path, failures);
            } catch (RuntimeException swallowed) {
                // the defect: the rule's exception is dropped
            }
        }
    }

    /** Throws the original exception on the first call and a wrapping one on later calls. */
    private static final class WrapsException extends ReferenceValidator {

        private boolean hasThrown;

        WrapsException(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            try {
                super.run();
            } catch (RuntimeException thrown) {
                if (hasThrown) {
                    throw new IllegalStateException(thrown);
                }
                hasThrown = true;
                throw thrown;
            }
        }
    }

    /** Throws an equal-text copy of the stored exception on later calls, not the same object. */
    private static final class RethrowsEqualCopy extends ReferenceValidator {

        private boolean hasThrown;

        RethrowsEqualCopy(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            try {
                super.run();
            } catch (RuntimeException thrown) {
                if (hasThrown) {
                    throw new RuntimeException(thrown.getMessage());
                }
                hasThrown = true;
                throw thrown;
            }
        }
    }

    /** Remembers the first field rule exception, runs everything else, and throws it at the end. */
    private static final class KeepsRunningAfterThrow extends ReferenceValidator {

        private RuntimeException remembered;

        KeepsRunningAfterThrow(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            try {
                super.callFieldRule(rule, path, value, failures);
            } catch (RuntimeException thrown) {
                if (remembered == null) {
                    remembered = thrown;
                }
            }
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            try {
                super.callMissingRule(rule, path, failures);
            } catch (RuntimeException thrown) {
                if (remembered == null) {
                    remembered = thrown;
                }
            }
        }

        @Override
        protected void runAfterRules() {
            super.runAfterRules();
            if (remembered != null) {
                throw remembered;
            }
        }
    }

    /** Catches an after rule's exception and records nothing. */
    private static final class SwallowsAfterRuleException extends ReferenceValidator {

        SwallowsAfterRuleException(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callAfterRule(
                ValidationRule rule, Object value, Failures failures) {
            try {
                super.callAfterRule(rule, value, failures);
            } catch (RuntimeException swallowed) {
                // the defect: the after rule's exception is dropped
            }
        }
    }

    /**
     * Does not keep a throw of one kind: the next result call runs the field rules again and then
     * replays the stored throw.
     */
    private abstract static class ForgetsThrow extends ReferenceValidator {

        private final Map<String, List<ValidationRule>> ruleMap;
        private boolean hasForgotten;

        ForgetsThrow(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.ruleMap = new LinkedHashMap<>(rules);
        }

        /**
         * Tells whether a throw of this kind is the one that is not kept.
         *
         * @param thrown the throwable a rule threw
         * @return {@code true} when this variant forgets that kind of throw
         */
        abstract boolean isForgotten(Throwable thrown);

        @Override
        protected void run() {
            if (hasForgotten) {
                for (Map.Entry<String, List<ValidationRule>> entry : ruleMap.entrySet()) {
                    runRuleList(entry.getKey(), entry.getValue());
                }
            }
            super.run();
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            try {
                super.callFieldRule(rule, path, value, failures);
            } catch (RuntimeException | Error thrown) {
                note(thrown);
                throw thrown;
            }
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            try {
                super.callMissingRule(rule, path, failures);
            } catch (RuntimeException | Error thrown) {
                note(thrown);
                throw thrown;
            }
        }

        @Override
        protected void callAfterRule(
                ValidationRule rule, Object value, Failures failures) {
            try {
                super.callAfterRule(rule, value, failures);
            } catch (RuntimeException | Error thrown) {
                note(thrown);
                throw thrown;
            }
        }

        private void note(Throwable thrown) {
            if (isForgotten(thrown)) {
                hasForgotten = true;
            }
        }
    }

    /** Forgets a stored exception, so a later call runs the rules again. */
    private static final class RerunsAfterThrow extends ForgetsThrow {

        RerunsAfterThrow(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        boolean isForgotten(Throwable thrown) {
            return thrown instanceof RuntimeException;
        }
    }

    /** Stores only a {@code RuntimeException}; an {@code Error} is not kept and the rules rerun. */
    private static final class CatchesRuntimeOnly extends ForgetsThrow {

        CatchesRuntimeOnly(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        boolean isForgotten(Throwable thrown) {
            return thrown instanceof Error;
        }
    }

    /**
     * Answers a result call made while a rule of one kind runs, instead of refusing it. The
     * answer is the current state, with no new run.
     */
    private abstract static class ReentersFreelyIn extends ReferenceValidator {

        private boolean isInFieldRule;
        private boolean isInAfterRule;

        ReentersFreelyIn(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        /**
         * Tells whether a result call made now is answered and not refused.
         *
         * @param isFieldRule whether a field rule is running
         * @param isAfterRule whether an after rule is running
         * @return {@code true} when this variant answers the call
         */
        abstract boolean isAnswered(boolean isFieldRule, boolean isAfterRule);

        @Override
        protected void run() {
            if (isAnswered(isInFieldRule, isInAfterRule)) {
                return;
            }
            super.run();
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            isInFieldRule = true;
            try {
                super.callFieldRule(rule, path, value, failures);
            } finally {
                isInFieldRule = false;
            }
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            isInFieldRule = true;
            try {
                super.callMissingRule(rule, path, failures);
            } finally {
                isInFieldRule = false;
            }
        }

        @Override
        protected void callAfterRule(
                ValidationRule rule, Object value, Failures failures) {
            isInAfterRule = true;
            try {
                super.callAfterRule(rule, value, failures);
            } finally {
                isInAfterRule = false;
            }
        }
    }

    /** Answers a result call made while a field rule runs, and refuses one in an after rule. */
    private static final class ReentersFreely extends ReentersFreelyIn {

        ReentersFreely(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        boolean isAnswered(boolean isFieldRule, boolean isAfterRule) {
            return isFieldRule;
        }
    }

    /** Answers a result call made while an after rule runs, and refuses one in a field rule. */
    private static final class ReentersFreelyInAfterRule extends ReentersFreelyIn {

        ReentersFreelyInAfterRule(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        boolean isAnswered(boolean isFieldRule, boolean isAfterRule) {
            return isAfterRule;
        }
    }

    /**
     * Refuses a result call made during the run, but keeps the refusal: the run ends well, and
     * every later result call throws that refusal.
     */
    private static final class RefusalPoisonsRun extends ReferenceValidator {

        private boolean isRunning;
        private RuntimeException refusal;

        RefusalPoisonsRun(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            if (isRunning) {
                try {
                    super.run();
                } catch (RuntimeException refused) {
                    refusal = refused;
                    throw refused;
                }
                return;
            }
            if (refusal != null) {
                throw refusal;
            }
            isRunning = true;
            try {
                super.run();
            } finally {
                isRunning = false;
            }
        }
    }

    /** Answers a result call made during the run with another run call, which never ends. */
    private static final class ReentersUntilStackOverflow extends ReferenceValidator {

        private boolean isRunning;

        ReentersUntilStackOverflow(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            if (isRunning) {
                run();
                return;
            }
            isRunning = true;
            try {
                super.run();
            } finally {
                isRunning = false;
            }
        }
    }

    /**
     * Refuses a result call made during the run only when the run was started by {@code fails};
     * a run started by any other result call answers the call instead.
     */
    private static final class GuardsOnlyFails extends ReferenceValidator {

        private boolean isInFails;
        private boolean isRunning;

        GuardsOnlyFails(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public boolean fails() {
            boolean wasInFails = isInFails;
            isInFails = true;
            try {
                return super.fails();
            } finally {
                isInFails = wasInFails;
            }
        }

        @Override
        protected void run() {
            if (isRunning) {
                if (!isInFails) {
                    return;
                }
                super.run();
                return;
            }
            isRunning = true;
            try {
                super.run();
            } finally {
                isRunning = false;
            }
        }
    }

    /** Calls a rule object once for every place it takes in a list. */
    private static final class RunsARepeatedRuleTwice extends ReferenceValidator {

        RunsARepeatedRuleTwice(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<ValidationRule> distinctRules(List<ValidationRule> rules) {
            return rules;
        }
    }

    /** Drops a repeated rule only from a list without an implicit rule. */
    private static final class RunsARepeatedImplicitRuleTwice extends ReferenceValidator {

        RunsARepeatedImplicitRuleTwice(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<ValidationRule> distinctRules(List<ValidationRule> rules) {
            boolean hasImplicit = rules.stream().anyMatch(ValidationRule::implicit);
            return hasImplicit ? rules : super.distinctRules(rules);
        }
    }

    /** Skips a rule when another object that equals it has already run without a failure. */
    private static final class SkipsARuleEqualToOneThatPassed extends ReferenceValidator {

        private final List<ValidationRule> passed = new ArrayList<>();
        private final List<ValidationRule> failing = new ArrayList<>();

        SkipsARuleEqualToOneThatPassed(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            // The same object is left alone: only an equal but different one counts.
            if (passed.stream().anyMatch(other -> other != rule && other.equals(rule))) {
                return;
            }
            super.callFieldRule(rule, path, value, failures);
            if (failing.stream().noneMatch(other -> other == rule)) {
                passed.add(rule);
            }
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, text, rule);
            failing.add(rule);
        }
    }
}

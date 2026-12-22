// --- about start ---
// desc: Test-only broken validators that break how rules added after make are stored, ordered,
// asked and refused, and what an after rule is given, when it runs and how its errors are named.
// outline: BrokenRegister, cases, IgnoresCondition, AddsAtFront, CallsConditionAtRun,
// KeepsCallerList, StoresBeforeCondition, AsksConditionPerAttribute, AllowsLate,
// RunsBeforeFieldRules, PassesNullInput, DropsRuleName
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * Broken variants of the reference validator whose defect is in the rules added after make: a
 * {@code sometimes} call whose condition is ignored, asked late, early or once per attribute,
 * whose rules are stored out of order or by reference, or that is accepted after the run; and an
 * {@code after} rule that runs too early, is given no input or loses its rule name.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step.
 *
 * <p>Thread safety: stateless; the nested validators are not thread safe, like their parent.
 */
final class BrokenRegister {

    private BrokenRegister() {}

    /**
     * Builds the cases of this holder.
     *
     * @return a new list of cases in table order
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "IgnoresCondition",
                        new ReferenceFactory(IgnoresCondition::new),
                        "validator.sometimes.trueAddsFalseSkips"));
        cases.add(
                new BrokenCase<>(
                        "AddsAtFront",
                        new ReferenceFactory(AddsAtFront::new),
                        "validator.sometimes.addsAtEndInCallOrder",
                        "validator.stopsOnFailure.appliesAcrossLists",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.stopOnFirstFailure.failingListFinishes",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "CallsConditionAtRun",
                        new ReferenceFactory(CallsConditionAtRun::new),
                        "validator.sometimes.conditionAtCallOnReadOnlyView",
                        "validator.sometimes.throwingConditionPropagates"));
        cases.add(
                new BrokenCase<>(
                        "AsksConditionPerAttribute",
                        new ReferenceFactory(AsksConditionPerAttribute::new),
                        "validator.sometimes.conditionAtCallOnReadOnlyView"));
        cases.add(
                new BrokenCase<>(
                        "KeepsCallerList",
                        new ReferenceFactory(KeepsCallerList::new),
                        "validator.sometimes.copiesListsAtCall",
                        "validator.type.duplicateRejectedAtSometimes",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.stopsOnFailure.appliesAcrossLists",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.casts.lastListDecides"));
        cases.add(
                new BrokenCase<>(
                        "StoresBeforeCondition",
                        new ReferenceFactory(StoresBeforeCondition::new),
                        "validator.sometimes.throwingConditionPropagates"));
        cases.add(
                new BrokenCase<>(
                        "AllowsLate",
                        new ReferenceFactory(AllowsLate::new),
                        "validator.sometimes.afterRunThrowsAlreadyRun"));
        cases.add(
                new BrokenCase<>(
                        "RunsBeforeFieldRules",
                        new ReferenceFactory(RunsBeforeFieldRules::new),
                        "validator.throwing.endsTheRun",
                        "validator.after.runsOnceAfterFieldRulesInOrder",
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.casts.castThrowEndsRun"));
        cases.add(
                new BrokenCase<>(
                        "PassesNullInput",
                        new ReferenceFactory(PassesNullInput::new),
                        "validator.after.attributeEmptyAndInputView",
                        "validator.type.inputUnchanged"));
        cases.add(
                new BrokenCase<>(
                        "DropsRuleName",
                        new ReferenceFactory(DropsRuleName::new),
                        "validator.after.errorsCarryRuleNameAndAttribute"));
        return cases;
    }

    /** Adds the rules of a {@code sometimes} call whatever its condition answers. */
    private static final class IgnoresCondition extends ReferenceValidator {

        IgnoresCondition(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            Objects.requireNonNull(attributes, "attributes");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(condition, "condition");
            return super.sometimes(
                    attributes,
                    rules,
                    view -> {
                        condition.test(view);
                        return true;
                    });
        }
    }

    /** Runs the rules of {@code sometimes} calls before the rules given at make. */
    private static final class AddsAtFront extends ReferenceValidator {

        private final List<Map.Entry<String, List<ValidationRule>>> made = new ArrayList<>();
        private final int madeCount;
        private int seen;

        AddsAtFront(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.madeCount = rules.size();
        }

        @Override
        protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
            if (seen++ < madeCount) {
                made.add(new AbstractMap.SimpleImmutableEntry<>(ruleKey, rules));
                return;
            }
            super.runRuleList(ruleKey, rules);
        }

        @Override
        protected void runAfterRules() {
            for (Map.Entry<String, List<ValidationRule>> entry : made) {
                super.runRuleList(entry.getKey(), entry.getValue());
            }
            super.runAfterRules();
        }
    }

    /**
     * Stores every {@code sometimes} rule and decides at the run, from a gate per call, whether
     * the rules of that call run. A subclass picks when the gate asks its condition.
     */
    private abstract static class GatedSometimes extends ReferenceValidator {

        private final List<Gate> gates = new ArrayList<>();
        private final int madeCount;
        private int seen;

        GatedSometimes(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.madeCount = rules.size();
        }

        /**
         * Lets a subclass ask the condition once the call has stored its rules.
         *
         * @param gate the gate of the call that was just stored
         */
        abstract void afterStoring(Gate gate);

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            Objects.requireNonNull(attributes, "attributes");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(condition, "condition");
            Gate gate = new Gate(condition);
            super.sometimes(attributes, rules, gate::capture);
            for (int i = 0; i < attributes.size(); i++) {
                gates.add(gate);
            }
            afterStoring(gate);
            return this;
        }

        @Override
        protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
            int index = seen++;
            if (index >= madeCount && !gates.get(index - madeCount).isOpen()) {
                return;
            }
            super.runRuleList(ruleKey, rules);
        }
    }

    /** One {@code sometimes} call's condition, the data view it is given and its answer. */
    private static final class Gate {

        private final Predicate<Map<String, Object>> condition;
        private Map<String, Object> view;
        private boolean isAsked;
        private boolean answer;

        Gate(Predicate<Map<String, Object>> condition) {
            this.condition = condition;
        }

        boolean capture(Map<String, Object> given) {
            view = given;
            return true;
        }

        boolean isOpen() {
            if (!isAsked) {
                ask();
            }
            return answer;
        }

        /** Asks the condition; a condition that throws leaves the answer open. */
        void ask() {
            isAsked = true;
            answer = true;
            answer = condition.test(view);
        }
    }

    /** Stores the rules of a {@code sometimes} call and asks its condition only at the run. */
    private static final class CallsConditionAtRun extends GatedSometimes {

        CallsConditionAtRun(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        void afterStoring(Gate gate) {
            // the defect: the condition is not asked at the call
        }
    }

    /** Stores the rules of a {@code sometimes} call first and asks the condition after that. */
    private static final class StoresBeforeCondition extends GatedSometimes {

        StoresBeforeCondition(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        void afterStoring(Gate gate) {
            gate.ask();
        }
    }

    /** Asks the condition of a {@code sometimes} call once per attribute, not once per call. */
    private static final class AsksConditionPerAttribute extends ReferenceValidator {

        AsksConditionPerAttribute(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            Objects.requireNonNull(attributes, "attributes");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(condition, "condition");
            for (String attribute : attributes) {
                super.sometimes(Collections.singletonList(attribute), rules, condition);
            }
            return this;
        }
    }

    /** Keeps the caller's own list and collection of a {@code sometimes} call, not copies. */
    private static final class KeepsCallerList extends ReferenceValidator {

        private final List<Call> calls = new ArrayList<>();

        KeepsCallerList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            Objects.requireNonNull(attributes, "attributes");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(condition, "condition");
            Call call = new Call(attributes, rules);
            super.sometimes(
                    attributes, Collections.<ValidationRule>emptyList(), call.watch(condition));
            calls.add(call);
            return this;
        }

        @Override
        protected void runAfterRules() {
            for (Call call : calls) {
                if (!call.isMatched) {
                    continue;
                }
                for (String attribute : call.attributes) {
                    runRuleList(attribute, call.rules);
                }
            }
            super.runAfterRules();
        }

        /** The caller's own collections of one call and whether its condition said yes. */
        private static final class Call {

            private final Collection<String> attributes;
            private final List<ValidationRule> rules;
            private boolean isMatched;

            Call(Collection<String> attributes, List<ValidationRule> rules) {
                this.attributes = attributes;
                this.rules = rules;
            }

            Predicate<Map<String, Object>> watch(Predicate<Map<String, Object>> condition) {
                return view -> {
                    isMatched = condition.test(view);
                    return isMatched;
                };
            }
        }
    }

    /** Accepts {@code sometimes} and {@code after} after the run instead of refusing them. */
    private static final class AllowsLate extends ReferenceValidator {

        private boolean hasRun;

        AllowsLate(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            hasRun = true;
            super.run();
        }

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            if (!hasRun) {
                return super.sometimes(attributes, rules, condition);
            }
            Objects.requireNonNull(attributes, "attributes");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(condition, "condition");
            return this;
        }

        @Override
        public Validator after(ValidationRule rule) {
            if (!hasRun) {
                return super.after(rule);
            }
            Objects.requireNonNull(rule, "rule");
            return this;
        }
    }

    /** Runs the after rules before the field rules, once each, instead of after them. */
    private static final class RunsBeforeFieldRules extends ReferenceValidator {

        RunsBeforeFieldRules(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void addSometimesRules() {
            super.addSometimesRules();
            super.runAfterRules();
        }

        @Override
        protected void runAfterRules() {
            // the defect: the after rules already ran, ahead of the field rules
        }
    }

    /** Gives every after rule a null input instead of the read-only view of the data. */
    private static final class PassesNullInput extends ReferenceValidator {

        PassesNullInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
            super.callAfterRule(rule, null, failures);
        }
    }

    /** Stores the errors of an after rule under a stand-in rule named {@code after}. */
    private static final class DropsRuleName extends ReferenceValidator {

        private boolean isInAfterRule;

        DropsRuleName(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
            isInAfterRule = true;
            try {
                super.callAfterRule(rule, value, failures);
            } finally {
                isInAfterRule = false;
            }
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, text, isInAfterRule ? new StandIn() : rule);
        }
    }

    /** A rule that checks nothing and is named {@code after}. */
    private static final class StandIn implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
        }

        @Override
        public String ruleName() {
            return "after";
        }
    }
}

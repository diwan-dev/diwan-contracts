// --- about start ---
// desc: The checks of the run lifecycle of a validator: when the rules run, how often (a rule
//   object listed twice too), what a throwing rule does, and that a result call from inside a
//   running rule is refused.
// outline: ValidatorRunChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of the run lifecycle of a validator: the rules run once over any of the six result
 * calls, {@code make} runs nothing, and a later call reads the same result. A rule object listed
 * twice in one rule list is called once, while two equal rule objects are both called. A result
 * call made from inside a running rule is refused.
 *
 * <p>Check names have the shape {@code validator.run.<rule>} and never change once shipped. Every
 * check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorRunChecks {

    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "b";
    private static final String FAIL_TEXT = "the kit rule failed";
    private static final String FAILING_NAME = "kit_fail";

    private ValidatorRunChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.run.onceOverEveryResultCall",
                () -> onceOverEveryResultCall(factory)));
        checks.add(new ContractCheck("validator.run.getMessageBagRuns",
                () -> getMessageBagRuns(factory)));
        checks.add(new ContractCheck("validator.run.makeRunsNothing",
                () -> makeRunsNothing(factory)));
        checks.add(new ContractCheck("validator.run.sameResultOnLaterCalls",
                () -> sameResultOnLaterCalls(factory)));
        checks.add(new ContractCheck("validator.run.sameRuleTwiceInAListRunsOnce",
                () -> sameRuleTwiceInAListRunsOnce(factory)));
        checks.add(new ContractCheck("validator.run.equalRulesInAListBothRun",
                () -> equalRulesInAListBothRun(factory)));
        checks.add(new ContractCheck("validator.throwing.firstCallRethrows",
                () -> firstCallRethrows(factory)));
        checks.add(new ContractCheck("validator.throwing.laterCallsRethrowSame",
                () -> laterCallsRethrowSame(factory)));
        checks.add(new ContractCheck("validator.throwing.afterRuleFirstCallRethrows",
                () -> afterRuleFirstCallRethrows(factory)));
        checks.add(new ContractCheck("validator.throwing.ruleNotRunAgain",
                () -> ruleNotRunAgain(factory)));
        checks.add(new ContractCheck("validator.throwing.endsTheRun",
                () -> endsTheRun(factory)));
        checks.add(new ContractCheck("validator.throwing.errorRethrownSame",
                () -> errorRethrownSame(factory)));
        checks.add(new ContractCheck("validator.progress.resultCallInFieldRuleRefused",
                () -> resultCallRefused(factory, false)));
        checks.add(new ContractCheck("validator.progress.resultCallInAfterRuleRefused",
                () -> resultCallRefused(factory, true)));
        checks.add(new ContractCheck("validator.progress.validatorUsableAfterRefusal",
                () -> validatorUsableAfterRefusal(factory)));
        return checks;
    }

    private static void onceOverEveryResultCall(Supplier<? extends Factory> factory) {
        for (ResultCall first : ResultCall.values()) {
            ValidatorRules.Counting fieldRule = new ValidatorRules.Counting();
            ValidatorRules.Counting afterRule = new ValidatorRules.Counting();
            Validator validator = make(factory, data(fresh(FIELD), 1),
                    rules(fresh(FIELD), fieldRule));
            validator.after(afterRule);
            first.call(validator);
            for (ResultCall call : ResultCall.values()) {
                if (call != first) {
                    call.call(validator);
                }
            }
            Verify.isTrue(fieldRule.calls() == 1,
                    "the field rule ran " + fieldRule.calls() + " times when " + first.name()
                            + " came first, expected once");
            Verify.isTrue(afterRule.calls() == 1,
                    "the after rule ran " + afterRule.calls() + " times when " + first.name()
                            + " came first, expected once");
        }
    }

    private static void getMessageBagRuns(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting second = new ValidatorRules.Counting();
        ValidationRule failing = new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
        Validator validator = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 2),
                rules(fresh(FIELD), failing, fresh(OTHER_FIELD), second));
        MessageBag bag = validator.getMessageBag();
        Verify.isTrue(bag != null, "getMessageBag returned null");
        Verify.isTrue(bag.has(fresh(FIELD)),
                "getMessageBag as the only call did not run the rules: the failing field has no"
                        + " message");
        Verify.isTrue(second.calls() == 1,
                "getMessageBag as the only call ran the second rule " + second.calls()
                        + " times, expected once");
    }

    private static void makeRunsNothing(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting fieldRule = new ValidatorRules.Counting();
        ValidatorRules.Counting afterRule = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), fieldRule));
        validator.after(afterRule);
        Verify.isTrue(fieldRule.calls() == 0 && afterRule.calls() == 0,
                "make and after ran a rule before any result call");
        validator.fails();
        Verify.isTrue(fieldRule.calls() == 1 && afterRule.calls() == 1,
                "the rules were not registered: a result call did not run the field rule and the"
                        + " after rule once each");
    }

    private static void sameResultOnLaterCalls(Supplier<? extends Factory> factory) {
        for (ResultCall firstCall : ResultCall.values()) {
            ValidationRule failing = new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
            ValidatorRules.Counting passing = new ValidatorRules.Counting();
            Validator validator = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 2),
                    rules(fresh(FIELD), failing, fresh(OTHER_FIELD), passing));
            ValidatorKit.firstCall(firstCall, validator);
            Map<String, Object> first = snapshot(validator);
            Verify.isTrue(Boolean.TRUE.equals(first.get("fails")),
                    "the read after " + firstCall.name() + " did not report the failing field");
            Verify.isTrue(validator.errors().has(fresh(FIELD)),
                    "the read after " + firstCall.name() + " has no error for the failing field");
            ValidatorEquality.assertSame(first, snapshot(validator),
                    "the second read after " + firstCall.name());
        }
    }

    private static void sameRuleTwiceInAListRunsOnce(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting passing = new ValidatorRules.Counting();
        ValidationRule failing = new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        Validator validator = make(factory,
                data(fresh(FIELD), 1, fresh(OTHER_FIELD), 2, fresh("third"), 3),
                rules(fresh(FIELD), passing, passing, fresh(OTHER_FIELD), failing, failing,
                        fresh("third"), implicit, implicit));
        ValidationErrors errors = validator.errors();
        Verify.isTrue(passing.calls() == 1,
                "a rule listed twice ran " + passing.calls() + " times, expected once");
        Verify.isTrue(implicit.calls() == 1, "an implicit rule listed twice ran "
                + implicit.calls() + " times, expected once");
        // Counted by rule object, so an error of another rule does not change the number.
        long own = errors.all().stream().filter(error -> error.rule() == failing).count();
        Verify.isTrue(own == 1,
                "a failing rule listed twice left " + own + " errors, expected one");
    }

    private static void equalRulesInAListBothRun(Supplier<? extends Factory> factory) {
        ValidatorRules.Twin first = new ValidatorRules.Twin();
        ValidatorRules.Twin second = new ValidatorRules.Twin();
        Verify.isTrue(first != second && first.equals(second),
                "the kit built two rules that are not distinct and equal");
        make(factory, data(fresh(FIELD), 1), rules(fresh(FIELD), first, second)).fails();
        Verify.isTrue(first.calls() == 1 && second.calls() == 1,
                "two equal rule objects of one list ran " + first.calls() + " and "
                        + second.calls() + " times, expected once each");
    }

    private static Validator makeThrowing(
            Supplier<? extends Factory> factory, ValidationRule thrower, boolean isAfterRule) {
        if (isAfterRule) {
            Validator validator = make(factory, data(fresh(FIELD), 1),
                    rules(fresh(FIELD), new ValidatorRules.Counting()));
            validator.after(thrower);
            return validator;
        }
        return make(factory, data(fresh(FIELD), 1), rules(fresh(FIELD), thrower));
    }

    private static void firstCallRethrows(Supplier<? extends Factory> factory) {
        rethrowsFromEachFirstCall(factory, false, false);
    }

    private static void afterRuleFirstCallRethrows(Supplier<? extends Factory> factory) {
        rethrowsFromEachFirstCall(factory, true, false);
    }

    private static void rethrowsFromEachFirstCall(
            Supplier<? extends Factory> factory, boolean isAfterRule, boolean isError) {
        for (ResultCall first : ResultCall.values()) {
            ValidatorRules.Throwing thrower = thrower(isError);
            Validator validator = makeThrowing(factory, thrower, isAfterRule);
            Verify.expectSame(thrower.thrown(), () -> first.call(validator));
            for (ResultCall later : ResultCall.values()) {
                Verify.expectSame(thrower.thrown(), () -> later.call(validator));
            }
        }
    }

    private static ValidatorRules.Throwing thrower(boolean isError) {
        return isError ? ValidatorRules.Throwing.error() : ValidatorRules.Throwing.fault();
    }

    private static void laterCallsRethrowSame(Supplier<? extends Factory> factory) {
        ValidatorRules.Throwing thrower = ValidatorRules.Throwing.fault();
        Validator validator = makeThrowing(factory, thrower, false);
        Verify.thrownBy(() -> ResultCall.FAILS.call(validator));
        for (ResultCall later : ResultCall.values()) {
            Verify.expectSame(thrower.thrown(), () -> later.call(validator));
        }
    }

    private static void ruleNotRunAgain(Supplier<? extends Factory> factory) {
        for (boolean isAfterRule : new boolean[] {false, true}) {
            ValidatorRules.Throwing thrower = ValidatorRules.Throwing.fault();
            Validator validator = makeThrowing(factory, thrower, isAfterRule);
            for (ResultCall call : ResultCall.values()) {
                Verify.thrownBy(() -> call.call(validator));
            }
            Verify.isTrue(thrower.calls() == 1,
                    "the throwing " + (isAfterRule ? "after" : "field") + " rule ran "
                            + thrower.calls() + " times over six calls, expected once");
        }
    }

    private static void endsTheRun(Supplier<? extends Factory> factory) {
        endsTheRunAtPresentField(factory);
        endsTheRunAtMissingField(factory);
    }

    private static void endsTheRunAtPresentField(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting before = new ValidatorRules.Counting();
        ValidatorRules.Throwing thrower = ValidatorRules.Throwing.fault();
        ValidatorRules.Counting behind = new ValidatorRules.Counting();
        ValidatorRules.Counting afterRule = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), before, thrower, behind));
        validator.after(afterRule);
        Throwable thrown = Verify.thrownBy(validator::fails);
        Verify.isTrue(thrown != null, "the result call did not throw the rule's exception");
        Verify.isTrue(before.calls() == 1,
                "the rule before the thrower ran " + before.calls() + " times, expected once");
        Verify.isTrue(thrower.calls() == 1,
                "the throwing rule ran " + thrower.calls() + " times, expected once");
        Verify.isTrue(behind.calls() == 0,
                "the rule after the thrower ran " + behind.calls() + " times, expected never");
        Verify.isTrue(afterRule.calls() == 0,
                "the after rule ran " + afterRule.calls() + " times, expected never");
    }

    private static void endsTheRunAtMissingField(Supplier<? extends Factory> factory) {
        ValidatorRules.Throwing thrower = ValidatorRules.Throwing.implicitFault();
        ValidatorRules.Counting behind = new ValidatorRules.Counting(true, null);
        ValidatorRules.Counting afterRule = new ValidatorRules.Counting();
        Validator validator = make(factory, data(), rules(fresh(FIELD), thrower, behind));
        validator.after(afterRule);
        Verify.expectSame(thrower.thrown(), validator::fails);
        Verify.expectSame(thrower.thrown(), validator::errors);
        Verify.isTrue(thrower.calls() == 1, "the throwing rule on a missing field ran "
                + thrower.calls() + " times, expected once");
        Verify.isTrue(behind.calls() == 0, "the rule after the thrower on a missing field ran "
                + behind.calls() + " times, expected never");
        Verify.isTrue(afterRule.calls() == 0, "the after rule of a run a missing field ended ran "
                + afterRule.calls() + " times, expected never");
    }

    private static void errorRethrownSame(Supplier<? extends Factory> factory) {
        for (boolean isAfterRule : new boolean[] {false, true}) {
            rethrowsFromEachFirstCall(factory, isAfterRule, true);
            ValidatorRules.Throwing thrower = ValidatorRules.Throwing.error();
            Validator validator = makeThrowing(factory, thrower, isAfterRule);
            Verify.expectSame(thrower.thrown(), validator::fails);
            Verify.expectSame(thrower.thrown(), validator::errors);
            Verify.isTrue(thrower.calls() == 1,
                    "the throwing " + (isAfterRule ? "after" : "field") + " rule ran "
                            + thrower.calls() + " times over two calls, expected once");
        }
    }

    private static void resultCallRefused(
            Supplier<? extends Factory> factory, boolean isAfterRule) {
        for (ResultCall first : ResultCall.values()) {
            ValidatorRules.ReentryProbe probe = new ValidatorRules.ReentryProbe();
            Validator validator = makeThrowing(factory, probe, isAfterRule);
            probe.attach(validator);
            first.call(validator);
            Verify.isTrue(probe.ran() == 1, "the " + (isAfterRule ? "after" : "field")
                    + " probe rule ran " + probe.ran() + " times when " + first.name()
                    + " came first, expected once");
            Verify.noProblems(probe.problems());
        }
    }

    private static void validatorUsableAfterRefusal(Supplier<? extends Factory> factory) {
        for (ResultCall first : ResultCall.values()) {
            ValidatorRules.ReentryProbe probe = new ValidatorRules.ReentryProbe();
            ValidationRule failing = new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
            Validator validator = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 2),
                    rules(fresh(FIELD), probe, fresh(OTHER_FIELD), failing));
            probe.attach(validator);
            ValidatorKit.firstCall(first, validator);
            Verify.isTrue(probe.ran() == 1, "the probe rule ran " + probe.ran()
                    + " times when " + first.name() + " came first, expected once");
            Verify.isTrue(validator.fails(),
                    "fails after a refused call did not report the failure when " + first.name()
                            + " came first");
            Verify.isTrue(validator.errors().has(fresh(OTHER_FIELD)),
                    "errors after a refused call lost the error of the failing field when "
                            + first.name() + " came first");
        }
    }

    private static Map<String, Object> snapshot(Validator validator) {
        boolean fails = validator.fails();
        Map<String, Object> failed = new LinkedHashMap<>();
        for (Map.Entry<String, List<ValidationRule>> entry : validator.failed().entrySet()) {
            List<Object> names = list();
            for (ValidationRule rule : entry.getValue()) {
                names.add(rule.ruleName());
            }
            failed.put(entry.getKey(), names);
        }
        List<Object> errorFields = list();
        for (String field : validator.errors().fields()) {
            errorFields.add(field);
        }
        Map<String, Object> bag = new LinkedHashMap<>();
        MessageBag messages = validator.getMessageBag();
        for (String key : messages.keys()) {
            bag.put(key, new ArrayList<Object>(messages.get(key)));
        }
        return data("fails", fails, "failed", failed, "errorFields", errorFields,
                "errorCount", validator.errors().count(), "bag", bag);
    }
}

// --- about start ---
// desc: The checks of stopOnFirstFailure: where the run ends after a failure and when the option
//   is refused.
// outline: ValidatorRunStopChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.addAlways;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.expectCalls;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.expectErrorFields;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;

/**
 * The checks of {@code stopOnFirstFailure}: the rule list in progress finishes its path, then no
 * further path, rule list or {@code after} rule runs. Without the option everything runs, and once
 * the run has started the option is refused.
 *
 * <p>Check names have the shape {@code validator.stopOnFirstFailure.<rule>} and never change once
 * shipped. Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorRunStopChecks {

    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "b";
    private static final String MISSING_FIELD = "z";
    private static final String LIST_FIELD = "items";
    private static final String AFTER_ATTRIBUTE = "after_field";
    private static final String PLAIN_INPUT = "plain";
    private static final String BAD_INPUT = "abc";
    private static final String FAILING_NAME = "kit_failing";
    private static final String FAIL_TEXT = "the kit rule failed";

    private ValidatorRunStopChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.stopOnFirstFailure.failingListFinishes",
                () -> failingListFinishes(factory)));
        checks.add(new ContractCheck("validator.stopOnFirstFailure.stopsBetweenPaths",
                () -> stopsBetweenPaths(factory)));
        checks.add(new ContractCheck("validator.stopOnFirstFailure.failureOnOtherAttributeStops",
                () -> failureOnOtherAttributeStops(factory)));
        checks.add(new ContractCheck("validator.stopOnFirstFailure.passingRunRunsEverything",
                () -> passingRunRunsEverything(factory)));
        checks.add(new ContractCheck("validator.stopOnFirstFailure.skipsAfterRules",
                () -> skipsAfterRules(factory)));
        checks.add(new ContractCheck("validator.stopOnFirstFailure.refusedOnceRun",
                () -> refusedOnceRun(factory)));
        return checks;
    }

    private static void failingListFinishes(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting same = new ValidatorRules.Counting();
        ValidatorRules.Counting next = new ValidatorRules.Counting();
        Validator validator = make(factory, twoFields(),
                rules(fresh(FIELD), failing(), same, fresh(OTHER_FIELD), next));
        validator.stopOnFirstFailure();
        expectErrorFields(validator, "a failure with the run stop", FIELD);
        expectCalls("the rule after the failure in the same list", same.calls(), 1);
        expectCalls("the rule of the next list", next.calls(), 0);

        ValidatorRules.Counting added = new ValidatorRules.Counting();
        Validator later = make(factory, twoFields(), rules(fresh(FIELD), failing()));
        addAlways(later, FIELD, added);
        later.stopOnFirstFailure();
        expectErrorFields(later, "a failure before a later list of the same path", FIELD);
        expectCalls("the later list of the failed path", added.calls(), 0);

        ValidatorRules.Counting behind = new ValidatorRules.Counting();
        Validator missing = make(factory, twoFields(),
                rules(fresh(MISSING_FIELD), failing().implicitly(), fresh(OTHER_FIELD), behind));
        missing.stopOnFirstFailure();
        expectErrorFields(missing, "a failure on a missing field", MISSING_FIELD);
        expectCalls("the list after the failure on a missing field", behind.calls(), 0);
    }

    private static void stopsBetweenPaths(Supplier<? extends Factory> factory) {
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        Validator validator = make(factory,
                data(fresh(LIST_FIELD), list(fresh(BAD_INPUT), fresh("2"))),
                rules(fresh(LIST_FIELD + ".*"), cast, count));
        validator.stopOnFirstFailure();
        expectErrorFields(validator, "a failed cast with the run stop", LIST_FIELD + ".0");
        expectCalls("the type rule of a list stopped at its first path", cast.calls(), 1);
        expectCalls("the rule behind the failed cast", count.calls(), 0);
    }

    private static void failureOnOtherAttributeStops(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting next = new ValidatorRules.Counting();
        Validator validator = make(factory, twoFields(),
                rules(fresh(FIELD), failingUnder(MISSING_FIELD), fresh(OTHER_FIELD), next));
        validator.stopOnFirstFailure();
        expectErrorFields(validator, "a failure under another attribute", MISSING_FIELD);
        expectCalls("the list after a failure under another attribute", next.calls(), 0);
    }

    private static void passingRunRunsEverything(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting first = new ValidatorRules.Counting();
        ValidatorRules.Counting second = new ValidatorRules.Counting();
        ValidatorRules.Counting after = new ValidatorRules.Counting();
        Validator passing = make(factory, twoFields(),
                rules(fresh(FIELD), first, fresh(OTHER_FIELD), second));
        passing.stopOnFirstFailure();
        passing.after(after);
        Verify.isTrue(!passing.fails(), "a run with no failing rule failed");
        expectCalls("the first list of a passing run", first.calls(), 1);
        expectCalls("the second list of a passing run", second.calls(), 1);
        expectCalls("the after rule of a passing run", after.calls(), 1);

        ValidatorStopRules.Declaring lastAfter = ValidatorStopRules.Declaring.bail();
        Validator unstopped = make(factory, twoFields(), rules(fresh(FIELD), failing()));
        unstopped.after(failingUnder(AFTER_ATTRIBUTE));
        unstopped.after(lastAfter);
        expectErrorFields(unstopped, "a failed run without the run stop", FIELD,
                AFTER_ATTRIBUTE);
        expectCalls("the after rule behind a failed one without the run stop",
                lastAfter.calls(), 1);
    }

    private static void skipsAfterRules(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting after = new ValidatorRules.Counting();
        Validator failedField = make(factory, twoFields(), rules(fresh(FIELD), failing()));
        failedField.stopOnFirstFailure();
        failedField.after(after);
        expectErrorFields(failedField, "a field failure with the run stop", FIELD);
        expectCalls("the after rule behind a field failure", after.calls(), 0);

        ValidatorRules.Counting field = new ValidatorRules.Counting();
        ValidatorRules.Counting second = new ValidatorRules.Counting();
        Validator failedAfter = make(factory, twoFields(), rules(fresh(FIELD), field));
        failedAfter.stopOnFirstFailure();
        failedAfter.after(failingUnder(AFTER_ATTRIBUTE));
        failedAfter.after(second);
        expectErrorFields(failedAfter, "an after rule failure with the run stop",
                AFTER_ATTRIBUTE);
        expectCalls("the field rule before the after rules", field.calls(), 1);
        expectCalls("the after rule behind a failed one", second.calls(), 0);

        ValidatorRules.Counting kept = new ValidatorRules.Counting();
        Validator unstopped = make(factory, twoFields(), rules(fresh(FIELD), failing()));
        unstopped.after(failingUnder(AFTER_ATTRIBUTE));
        unstopped.after(kept);
        expectErrorFields(unstopped, "two after rules without the run stop", FIELD,
                AFTER_ATTRIBUTE);
        expectCalls("the after rule behind a failed one without the run stop", kept.calls(), 1);
    }

    private static void refusedOnceRun(Supplier<? extends Factory> factory) {
        ValidatorStopRules.LateStop during = new ValidatorStopRules.LateStop();
        Validator validator = make(factory, twoFields(), rules(fresh(FIELD), during));
        during.attach(validator);
        Verify.isTrue(validator.stopOnFirstFailure() == validator
                        && validator.stopOnFirstFailure() == validator,
                "stopOnFirstFailure before the run did not return the same validator");
        validator.fails();
        expectCalls("the rule that asks during the run", during.calls(), 1);
        Verify.noProblems(during.problems());
        expectRefused(validator);

        ValidatorRules.Throwing thrower = ValidatorRules.Throwing.fault();
        Validator thrown = make(factory, twoFields(), rules(fresh(FIELD), thrower));
        Verify.expectSame(thrower.thrown(), thrown::fails);
        expectRefused(thrown);
    }

    private static void expectRefused(Validator validator) {
        Verify.expectCoded(DiwanContractsValidationAlreadyRunException.class,
                DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                validator::stopOnFirstFailure);
    }

    private static Map<String, Object> twoFields() {
        return data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(PLAIN_INPUT));
    }

    private static ValidatorRules.Failing failing() {
        return new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
    }

    private static ValidatorRules.Failing failingUnder(String attribute) {
        return ValidatorRules.Failing.under(FAILING_NAME, fresh(attribute), fresh(FAIL_TEXT));
    }
}

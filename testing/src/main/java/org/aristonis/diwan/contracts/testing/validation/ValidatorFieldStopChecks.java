// --- about start ---
// desc: The checks of which rules of a path a validator skips: an allowed null, a rule that stops
//   on failure and the implicit rules that run first.
// outline: ValidatorFieldStopChecks, of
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
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of the rules of a path that a validator leaves out. A present null that a rule allows
 * reaches only the implicit rules. A rule that stops on failure ends its path at the first failure
 * there. The implicit rules that are not type rules run before the others, and the first one that
 * fails ends the path. Each behaviour holds across every rule list that reaches the path.
 *
 * <p>Check names have the shape {@code validator.<group>.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorFieldStopChecks {

    private static final String FIELD = "n";
    private static final String OTHER_FIELD = "m";
    private static final String THIRD_FIELD = "p";
    private static final String OTHER_ATTRIBUTE = "x";
    private static final String LIST_FIELD = "items";
    private static final String CAST_INPUT = "25";
    private static final Integer CAST_VALUE = Integer.valueOf(25);
    private static final String BAD_INPUT = "abc";
    private static final String PLAIN_INPUT = "plain";
    private static final String MARKER = "marker";
    private static final String FAILING_NAME = "kit_failing";
    private static final String FAIL_TEXT = "the kit rule failed";

    private ValidatorFieldStopChecks() {}

    /**
     * Builds the checks of the three groups, {@code allowsNull}, {@code stopsOnFailure} and
     * {@code implicit}.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.allowsNull.presentNullRunsOnlyImplicit",
                () -> presentNullRunsOnlyImplicit(factory)));
        checks.add(new ContractCheck("validator.allowsNull.implicitStillRuns",
                () -> implicitStillRuns(factory)));
        checks.add(new ContractCheck("validator.allowsNull.falsyValuesReachRules",
                () -> falsyValuesReachRules(factory)));
        checks.add(new ContractCheck("validator.allowsNull.castNullDoesNotSkip",
                () -> castNullDoesNotSkip(factory)));
        checks.add(new ContractCheck("validator.allowsNull.appliesAcrossLists",
                () -> nullAllowedAcrossLists(factory)));
        checks.add(new ContractCheck("validator.stopsOnFailure.skipsRestOfPath",
                () -> skipsRestOfPath(factory)));
        checks.add(new ContractCheck("validator.stopsOnFailure.failOnOtherAttributeStops",
                () -> failOnOtherAttributeStops(factory)));
        checks.add(new ContractCheck("validator.stopsOnFailure.placeInListDoesNotMatter",
                () -> placeInListDoesNotMatter(factory)));
        checks.add(new ContractCheck("validator.stopsOnFailure.appliesAcrossLists",
                () -> stopsAcrossLists(factory)));
        checks.add(new ContractCheck("validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                () -> failedCastStopsOnlyItsPath(factory)));
        checks.add(new ContractCheck("validator.implicit.runsFirstWithInputValue",
                () -> runsFirstWithInputValue(factory)));
        checks.add(new ContractCheck("validator.implicit.failureSkipsRestOfPath",
                () -> failureSkipsRestOfPath(factory)));
        checks.add(new ContractCheck("validator.implicit.runsFirstAcrossLists",
                () -> runsFirstAcrossLists(factory)));
        checks.add(new ContractCheck("validator.implicit.typeRuleKeepsItsPlace",
                () -> typeRuleKeepsItsPlace(factory)));
        return checks;
    }

    private static void presentNullRunsOnlyImplicit(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Declaring first = ValidatorStopRules.Declaring.nullable();
        ValidatorStopRules.Declaring last = ValidatorStopRules.Declaring.nullable();
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorRules.Casting laterCast = new ValidatorRules.Casting();
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        Validator validator = make(factory,
                data(fresh(FIELD), null, fresh(OTHER_FIELD), fresh(PLAIN_INPUT),
                        fresh(THIRD_FIELD), null),
                rules(fresh(FIELD), first, failing(), cast,
                        fresh(OTHER_FIELD), failing(),
                        fresh(THIRD_FIELD), count, laterCast, last));
        Verify.isTrue(validator.fails(), "the rule of a field that is not null did not fail");
        expectCalls("the type rule of a present null that a rule allows", cast.calls(), 0);
        expectCalls("the type rule before the declaring rule", laterCast.calls(), 0);
        expectCalls("the rule before the declaring rule", count.calls(), 0);
        expectCalls("the declaring rule", first.calls() + last.calls(), 0);
        expectErrorFields(validator, "a present null that a rule allows", OTHER_FIELD);
    }

    private static void implicitStillRuns(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        ValidatorRules.Marking marking = new ValidatorRules.Marking(MARKER, true);
        ValidatorStopRules.Asking asking = new ValidatorStopRules.Asking(FIELD);
        Validator validator = make(factory, data(fresh(FIELD), null),
                rules(fresh(FIELD), ValidatorStopRules.Declaring.nullable(), implicit, marking));
        validator.after(asking);
        Map<String, Object> validated = validator.validated();
        expectCalls("the implicit rule on an allowed null", implicit.calls(), 1);
        expectCalls("the implicit type rule on an allowed null", marking.calls(), 1);
        Verify.isTrue(data(FIELD, MARKER).equals(validated),
                "validated() does not hold the cast of the implicit type rule on an allowed null");
        Verify.isTrue(list(Boolean.TRUE, MARKER).equals(asking.found()),
                "the cast values do not give the cast of the implicit type rule on an allowed"
                        + " null");
    }

    private static void falsyValuesReachRules(Supplier<? extends Factory> factory) {
        String[] fields = {"c", "d", "e", "f", "g"};
        Object[] values = {"", Integer.valueOf(0), Boolean.FALSE, list(), data()};
        List<Object> fieldRules = new ArrayList<>();
        List<ValidatorRules.Counting> counts = new ArrayList<>();
        Map<String, Object> input = data(fresh("c"), "", fresh("d"), 0, fresh("e"), false,
                fresh("f"), list(), fresh("g"), data());
        for (String field : fields) {
            ValidatorRules.Counting count = new ValidatorRules.Counting();
            counts.add(count);
            fieldRules.add(fresh(field));
            fieldRules.add(ValidatorStopRules.Declaring.nullable());
            fieldRules.add(count);
        }
        ValidatorRules.Counting missing = new ValidatorRules.Counting();
        fieldRules.add(fresh("h"));
        fieldRules.add(ValidatorStopRules.Declaring.nullable());
        fieldRules.add(missing);
        Validator validator = make(factory, input, rules(fieldRules.toArray()));
        Map<String, Object> validated = validator.validated();
        for (int i = 0; i < fields.length; i++) {
            ValidatorRules.Counting count = counts.get(i);
            expectCalls("the rule on the falsy field " + fields[i], count.calls(), 1);
            Verify.isTrue(values[i].equals(count.values().get(0)),
                    "the rule on the falsy field " + fields[i] + " did not get its own value");
        }
        expectCalls("the plain rule on a missing field", missing.calls(), 0);
        Verify.isTrue(data("c", "", "d", 0, "e", false, "f", list(), "g", data())
                        .equals(validated),
                "validated() does not keep the falsy values and leave the missing field out");
    }

    private static void castNullDoesNotSkip(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), ValidatorRules.Casting.nullable(),
                        ValidatorStopRules.Declaring.nullable(), count));
        Verify.isTrue(!validator.fails(), "a cast that returned null failed the validator");
        expectCalls("the rule after a cast that returned null", count.calls(), 1);
        Verify.isTrue(count.values().get(0) == null,
                "the rule after a cast that returned null did not get null");
    }

    private static void nullAllowedAcrossLists(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        ValidatorRules.Counting control = new ValidatorRules.Counting();
        ValidatorRules.Counting item = new ValidatorRules.Counting();
        ValidatorRules.Marking marking = new ValidatorRules.Marking(MARKER, false);
        Validator validator = make(factory,
                data(fresh(FIELD), null, fresh(THIRD_FIELD), null,
                        fresh(OTHER_FIELD), fresh(PLAIN_INPUT),
                        fresh(LIST_FIELD), list((Object) null)),
                rules(fresh(FIELD), count, fresh(THIRD_FIELD), marking,
                        fresh(OTHER_FIELD), control, fresh(LIST_FIELD + ".*"), item));
        addAlways(validator, FIELD, ValidatorStopRules.Declaring.nullable());
        addAlways(validator, THIRD_FIELD, ValidatorStopRules.Declaring.nullable());
        addAlways(validator, LIST_FIELD + ".0", ValidatorStopRules.Declaring.nullable());
        Map<String, Object> validated = validator.validated();
        expectCalls("the rule of a list beside one that allows null", count.calls(), 0);
        expectCalls("the type rule of a list beside one that allows null", marking.calls(), 0);
        expectCalls("the wildcard rule beside a list that allows null", item.calls(), 0);
        expectCalls("the rule on the field that is not null", control.calls(), 1);
        Verify.isTrue(data(FIELD, null, THIRD_FIELD, null, OTHER_FIELD, PLAIN_INPUT,
                        LIST_FIELD, list((Object) null)).equals(validated),
                "validated() does not keep null where a rule of another list allows it");
    }

    private static void skipsRestOfPath(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting skipped = new ValidatorRules.Counting();
        ValidatorRules.Counting other = new ValidatorRules.Counting();
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), ValidatorStopRules.Declaring.bail(), failing(), skipped,
                        fresh(OTHER_FIELD), failing(), other));
        Verify.isTrue(validator.fails(), "a failing rule did not make the validator fail");
        expectCalls("the rule after a failure on a path that stops", skipped.calls(), 0);
        expectCalls("the rule of a path that does not stop", other.calls(), 1);
        expectErrorFields(validator, "one path that stops", FIELD, OTHER_FIELD);

        ValidatorRules.Counting kept = new ValidatorRules.Counting();
        Validator reported = make(factory,
                data(fresh(OTHER_FIELD), fresh(PLAIN_INPUT), fresh(FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(OTHER_FIELD), failingUnder(FIELD),
                        fresh(FIELD), ValidatorStopRules.Declaring.bail(), kept));
        expectErrorFields(reported, "a failure reported from another path", FIELD);
        expectCalls("the rule of a path named by another path's failure", kept.calls(), 1);
    }

    private static void failOnOtherAttributeStops(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting skipped = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), ValidatorStopRules.Declaring.bail(),
                        failingUnder(OTHER_ATTRIBUTE), skipped));
        expectErrorFields(validator, "a failure under another attribute", OTHER_ATTRIBUTE);
        expectCalls("the rule after a failure under another attribute", skipped.calls(), 0);
    }

    private static void placeInListDoesNotMatter(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting skipped = new ValidatorRules.Counting();
        ValidatorStopRules.Declaring bail = ValidatorStopRules.Declaring.bail();
        Validator validator = make(factory, data(fresh(FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), failing(), skipped, bail));
        expectErrorFields(validator, "a declaring rule placed last", FIELD);
        Verify.isTrue(validator.errors().count() == 1,
                "a declaring rule placed last: " + validator.errors().count()
                        + " errors, expected 1");
        expectCalls("the rule before the declaring rule", skipped.calls(), 0);
        expectCalls("the declaring rule placed last", bail.calls(), 0);
    }

    private static void stopsAcrossLists(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting made = new ValidatorRules.Counting();
        ValidatorRules.Counting added = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), failing(), made));
        addAlways(validator, FIELD, ValidatorStopRules.Declaring.bail(), added);
        expectErrorFields(validator, "a declaration in a later list", FIELD);
        expectCalls("the rule of the list before the declaring list", made.calls(), 0);
        expectCalls("the rule of the declaring list", added.calls(), 0);
    }

    private static void failedCastStopsOnlyItsPath(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting items = new ValidatorRules.Counting();
        ValidatorRules.Counting added = new ValidatorRules.Counting();
        Validator validator = make(factory,
                data(fresh(LIST_FIELD), list(fresh(BAD_INPUT), fresh("2"))),
                rules(fresh(LIST_FIELD + ".*"), ValidatorStopRules.Declaring.bail(),
                        new ValidatorRules.Casting(), items));
        addAlways(validator, LIST_FIELD + ".0", added);
        expectErrorFields(validator, "a failed cast on a path that stops", LIST_FIELD + ".0");
        Verify.isTrue(list(LIST_FIELD + ".1").equals(items.attributes()),
                "the rule of the list did not run for the item whose cast passed only");
        expectCalls("the later list's rule on the path of the failed cast", added.calls(), 0);

        ValidatorRules.Counting afterImplicit = new ValidatorRules.Counting();
        Validator implicitCast = make(factory, data(fresh(FIELD), null),
                rules(fresh(FIELD), new ValidatorStopRules.FailingCast()));
        addAlways(implicitCast, FIELD, afterImplicit);
        expectErrorFields(implicitCast, "a failed implicit type rule", FIELD);
        expectCalls("the later list's rule after a failed implicit type rule",
                afterImplicit.calls(), 0);
    }

    private static void runsFirstWithInputValue(Supplier<? extends Factory> factory) {
        List<String> log = new ArrayList<>();
        ValidatorRules.Counting count = new ValidatorRules.Counting(false, log);
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, log);
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), new ValidatorRules.Casting(log), count, implicit));
        validator.fails();
        Verify.isTrue(list("kit_implicit:n", "kit_cast:n", "kit_count:n").equals(log),
                "the implicit rule, the type rule and the other rule did not run in that order: "
                        + log.size() + " calls were made");
        Verify.isTrue(list(CAST_INPUT).equals(implicit.values()),
                "the implicit rule did not get the input value");
        Verify.isTrue(list(CAST_VALUE).equals(count.values()),
                "the other rule did not get the cast value");
    }

    private static void failureSkipsRestOfPath(Supplier<? extends Factory> factory) {
        for (String input : new String[] {null, CAST_INPUT}) {
            String what = input == null ? "a failed implicit rule on a present null"
                    : "a failed implicit rule on a present value";
            ValidatorRules.Casting cast = new ValidatorRules.Casting();
            ValidatorRules.Counting count = new ValidatorRules.Counting();
            ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
            ValidatorRules.Counting other = new ValidatorRules.Counting();
            Validator validator = make(factory,
                    data(fresh(FIELD), input == null ? null : fresh(input),
                            fresh(OTHER_FIELD), fresh(PLAIN_INPUT)),
                    rules(fresh(FIELD), cast, count, failing().implicitly(), implicit,
                            fresh(OTHER_FIELD), other));
            expectErrorFields(validator, what, FIELD);
            Verify.isTrue(validator.errors().count() == 1,
                    what + ": " + validator.errors().count() + " errors, expected 1");
            expectCalls(what + ": the type rule", cast.calls(), 0);
            expectCalls(what + ": the other rule", count.calls(), 0);
            expectCalls(what + ": the next implicit rule", implicit.calls(), 0);
            expectCalls(what + ": the rule of another field", other.calls(), 1);
        }
    }

    private static void runsFirstAcrossLists(Supplier<? extends Factory> factory) {
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory, data(fresh(FIELD), null),
                rules(fresh(FIELD), cast));
        addAlways(validator, FIELD, failing().implicitly());
        expectErrorFields(validator, "a failed implicit rule of a later list", FIELD);
        Verify.isTrue(validator.errors().count() == 1,
                "a failed implicit rule of a later list: " + validator.errors().count()
                        + " errors, expected 1");
        expectCalls("the type rule of the earlier list", cast.calls(), 0);

        List<String> log = new ArrayList<>();
        Validator ordered = make(factory, data(fresh(FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), new ValidatorRules.Counting(false, log)));
        addAlways(ordered, FIELD, new ValidatorRules.Counting(true, log));
        ordered.fails();
        Verify.isTrue(list("kit_implicit:n", "kit_count:n").equals(log),
                "the implicit rule of a later list did not run once, before the rule of the"
                        + " earlier list: " + log.size() + " calls were made");
    }

    private static void typeRuleKeepsItsPlace(Supplier<? extends Factory> factory) {
        List<String> log = new ArrayList<>();
        ValidatorRules.Marking marking = new ValidatorRules.Marking(MARKER, true, log);
        ValidatorRules.Counting count = new ValidatorRules.Counting(false, log);
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, log);
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), marking, count, implicit));
        validator.fails();
        Verify.isTrue(list("kit_implicit:n", "kit_mark:n", "kit_count:n").equals(log),
                "the implicit rule, the implicit type rule and the other rule did not run in that"
                        + " order: " + log.size() + " calls were made");
        Verify.isTrue(list(CAST_INPUT).equals(implicit.values()),
                "the implicit rule that is not a type rule did not get the input value");
        Verify.isTrue(list(MARKER).equals(count.values()),
                "the other rule did not get the cast of the implicit type rule");
    }

    private static ValidatorRules.Failing failing() {
        return new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
    }

    private static ValidatorRules.Failing failingUnder(String attribute) {
        return ValidatorRules.Failing.under(FAILING_NAME, fresh(attribute), fresh(FAIL_TEXT));
    }
}

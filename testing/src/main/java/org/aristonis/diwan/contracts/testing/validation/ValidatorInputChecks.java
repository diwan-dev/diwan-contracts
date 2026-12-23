// --- about start ---
// desc: The checks of which input reaches a rule and of the copy make takes of data and rules.
// outline: ValidatorInputChecks, of, Scenario
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of which data reaches a rule: a missing input runs only the implicit rules, a present
 * null runs every rule when no rule of the path allows null and none of them fails, and falsy
 * values such as an empty text, zero, false and empty collections reach their rules unchanged. An
 * implicit rule that is not a type rule is called through {@code validateMissing} for a missing
 * field and through {@code validate} for every present one, with its data and cast views set in
 * both cases. It also holds the check that {@code make} copies the data and the rules, so a change
 * the caller makes afterwards never reaches the run.
 *
 * <p>Check names have the shape {@code validator.<group>.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorInputChecks {

    private static final String FIELD = "a";
    private static final String TEXT_FIELD = "c";
    private static final String NUMBER_FIELD = "d";
    private static final String FLAG_FIELD = "e";
    private static final String LIST_FIELD = "f";
    private static final String MAP_FIELD = "g";
    private static final String TAGS_FIELD = "tags";
    private static final String NAME_FIELD = "name";
    private static final String ADDED_FIELD = "added";
    private static final String FAILING_NAME = "kit_failing";
    private static final String FAIL_TEXT = "the kit rule failed";
    private static final String NESTED_FIELD = "g.b";
    private static final String ITEMS_FIELD = "items";
    private static final String ITEM_NAMES = "items.*.name";
    private static final String DIGITS = "12";

    private ValidatorInputChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.input.missingOnlyImplicit",
                () -> missingOnlyImplicit(factory)));
        checks.add(new ContractCheck("validator.input.presentNullReachesEveryRule",
                () -> presentNullReachesEveryRule(factory)));
        checks.add(new ContractCheck("validator.input.presentFalsyValuesReachRules",
                () -> presentFalsyValuesReachRules(factory)));
        checks.add(new ContractCheck("validator.input.missingCallsValidateMissing",
                () -> missingCallsValidateMissing(factory)));
        checks.add(new ContractCheck("validator.input.missingRuleGetsViews",
                () -> missingRuleGetsViews(factory)));
        checks.add(new ContractCheck("validator.make.copiesDataAndRules",
                () -> copiesDataAndRules(factory)));
        return checks;
    }

    private static void missingOnlyImplicit(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting plain = new ValidatorRules.Counting();
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        Validator validator = make(factory, data(), rules(fresh(FIELD), plain, implicit));
        validator.fails();
        Verify.isTrue(plain.calls() == 0,
                "a rule that is not implicit ran " + plain.calls()
                        + " times on a missing input, expected never");
        expectOneNullCall(implicit, "the implicit rule on a missing input");
    }

    private static void presentNullReachesEveryRule(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting plain = new ValidatorRules.Counting();
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        Validator validator = make(factory, data(fresh(FIELD), null),
                rules(fresh(FIELD), plain, implicit));
        validator.fails();
        expectOneNullCall(plain, "the rule that is not implicit on a present null");
        expectOneNullCall(implicit, "the implicit rule on a present null");
    }

    private static void expectOneNullCall(ValidatorRules.Counting rule, String what) {
        Verify.isTrue(rule.calls() == 1,
                what + " ran " + rule.calls() + " times, expected once");
        Verify.isTrue(rule.values().get(0) == null, what + " did not get null as the value");
        Verify.isTrue(FIELD.equals(rule.attributes().get(0)),
                what + " did not get the attribute of its field");
    }

    private static void presentFalsyValuesReachRules(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh(TEXT_FIELD), "", fresh(NUMBER_FIELD), 0,
                fresh(FLAG_FIELD), false, fresh(LIST_FIELD), list(),
                fresh(MAP_FIELD), data());
        ValidatorRules.Counting text = new ValidatorRules.Counting();
        ValidatorRules.Counting number = new ValidatorRules.Counting();
        ValidatorRules.Counting flag = new ValidatorRules.Counting();
        ValidatorRules.Counting items = new ValidatorRules.Counting();
        ValidatorRules.Counting entries = new ValidatorRules.Counting();
        Validator validator = make(factory, input,
                rules(fresh(TEXT_FIELD), text, fresh(NUMBER_FIELD), number,
                        fresh(FLAG_FIELD), flag, fresh(LIST_FIELD), items,
                        fresh(MAP_FIELD), entries));
        Map<String, Object> validated = validator.validated();
        expectOneValue(text, TEXT_FIELD, "String");
        Verify.isTrue(valueOf(text) instanceof String && ((String) valueOf(text)).isEmpty(),
                "the rule on the empty text did not get a String of length 0");
        expectOneValue(number, NUMBER_FIELD, "Integer");
        Verify.isTrue(valueOf(number) != null && valueOf(number).getClass() == Integer.class,
                "the rule on zero did not get an Integer");
        expectOneValue(flag, FLAG_FIELD, "Boolean");
        Verify.isTrue(valueOf(flag) != null && valueOf(flag).getClass() == Boolean.class,
                "the rule on false did not get a Boolean");
        expectOneValue(items, LIST_FIELD, "List");
        Verify.isTrue(valueOf(items) instanceof List && ((List<?>) valueOf(items)).isEmpty(),
                "the rule on the empty list did not get an empty List");
        expectOneValue(entries, MAP_FIELD, "Map");
        Verify.isTrue(valueOf(entries) instanceof Map && ((Map<?, ?>) valueOf(entries)).isEmpty(),
                "the rule on the empty map did not get an empty Map");
        ValidatorEquality.assertSame(input, validated, "validated");
    }

    private static void expectOneValue(
            ValidatorRules.Counting rule, String field, String type) {
        Verify.isTrue(rule.calls() == 1,
                "the rule on the " + type + " field " + field + " ran " + rule.calls()
                        + " times, expected once");
        Verify.isTrue(field.equals(rule.attributes().get(0)),
                "the rule on the " + type + " field got another attribute");
    }

    private static Object valueOf(ValidatorRules.Counting rule) {
        return rule.values().get(0);
    }

    private static void missingCallsValidateMissing(Supplier<? extends Factory> factory) {
        missingFieldsCallValidateMissing(factory);
        presentFieldsCallValidate(factory);
        otherRulesKeepTheirCall(factory);
    }

    private static void missingFieldsCallValidateMissing(Supplier<? extends Factory> factory) {
        expectCalls(recordedRun(factory, data(), FIELD), "a missing field",
                list(), list(FIELD));
        Map<String, Object> nested = data(fresh(MAP_FIELD), data(fresh(TEXT_FIELD), fresh("v")));
        expectCalls(recordedRun(factory, nested, NESTED_FIELD),
                "a missing field under a present map", list(), list(NESTED_FIELD));
        Map<String, Object> items = data(fresh(ITEMS_FIELD),
                list(data(fresh(NAME_FIELD), fresh("v")), data()));
        expectCalls(recordedRun(factory, items, ITEM_NAMES),
                "two items, the second without the key",
                list("items.0.name"), list("items.1.name"));
    }

    private static void presentFieldsCallValidate(Supplier<? extends Factory> factory) {
        expectCalls(recordedRun(factory, data(fresh(FIELD), null), FIELD), "a present null",
                list(FIELD), list());
        ValidatorRules.Recording nullable = new ValidatorRules.Recording(true);
        make(factory, data(fresh(FIELD), null),
                rules(fresh(FIELD), ValidatorStopRules.Declaring.nullable(), nullable)).fails();
        expectCalls(nullable, "a present null that a rule of the path allows",
                list(FIELD), list());
        expectCalls(recordedRun(factory, data(fresh(FIELD), fresh("v")), FIELD),
                "a present value", list(FIELD), list());
    }

    private static void otherRulesKeepTheirCall(Supplier<? extends Factory> factory) {
        ValidatorRules.Recording plain = new ValidatorRules.Recording(false);
        make(factory, data(), rules(fresh(FIELD), plain)).fails();
        expectCalls(plain, "a rule that is not implicit on a missing field", list(), list());
        ValidatorRules.Marking type = new ValidatorRules.Marking(fresh("m"), true);
        make(factory, data(), rules(fresh(FIELD), type)).fails();
        Verify.isTrue(type.calls() == 1 && type.missingCalls() == 0,
                "an implicit type rule on a missing field got " + type.calls()
                        + " cast calls and " + type.missingCalls()
                        + " validateMissing calls, expected one cast and no validateMissing");
        ValidatorRules.Recording after = new ValidatorRules.Recording(true);
        Validator validator = make(factory, data(), rules());
        validator.after(after);
        validator.fails();
        expectCalls(after, "an implicit after rule", list(""), list());
    }

    private static ValidatorRules.Recording recordedRun(
            Supplier<? extends Factory> factory, Map<String, Object> input, String key) {
        ValidatorRules.Recording rule = new ValidatorRules.Recording(true);
        make(factory, input, rules(fresh(key), rule)).fails();
        return rule;
    }

    private static void expectCalls(ValidatorRules.Recording rule, String what,
            List<Object> validated, List<Object> missing) {
        Verify.isTrue(validated.equals(rule.validated()) && missing.equals(rule.missing()),
                what + ": validate got " + rule.validated().size()
                        + " calls and validateMissing " + rule.missing().size() + ", expected "
                        + validated.size() + " and " + missing.size()
                        + ", each with the concrete field path");
    }

    private static void missingRuleGetsViews(Supplier<? extends Factory> factory) {
        ValidatorCastRules.Peeking peeking = new ValidatorCastRules.Peeking(fresh(NUMBER_FIELD));
        make(factory, data(fresh(NUMBER_FIELD), fresh(DIGITS)),
                rules(fresh(FIELD), peeking,
                        fresh(NUMBER_FIELD), new ValidatorRules.Casting())).fails();
        Verify.isTrue(peeking.calls() == 1, "an implicit rule on a missing field got "
                + peeking.calls() + " validateMissing calls, expected one");
        Verify.isTrue(peeking.hadData(), "no data view was set before validateMissing");
        Verify.isTrue(peeking.hadCasts(), "no cast values were set before validateMissing");
        Verify.isTrue(DIGITS.equals(peeking.input()),
                "in validateMissing the data view did not hold the input value of another field");
        Verify.isTrue(Integer.valueOf(DIGITS).equals(peeking.cast()),
                "in validateMissing the cast values did not give the cast value of another field");
    }

    private static void copiesDataAndRules(Supplier<? extends Factory> factory) {
        Scenario failingTwin = new Scenario(factory, true);
        Map<String, Object> baseline = snapshot(failingTwin.validator);
        Verify.isTrue(failingTwin.validator.errors().has(NAME_FIELD),
                "the validator on untouched copies holds no error for the failing field");
        Scenario failing = new Scenario(factory, true);
        failing.mutate();
        failing.validator.fails();
        ValidatorEquality.assertSame(baseline, snapshot(failing.validator),
                "the errors after a change following make");
        failing.mutate();
        ValidatorEquality.assertSame(baseline, snapshot(failing.validator),
                "the errors after a change following the first result call");
        Map<String, Object> validatedBaseline = new Scenario(factory, false).validator.validated();
        Scenario passing = new Scenario(factory, false);
        passing.mutate();
        passing.validator.fails();
        ValidatorEquality.assertSame(validatedBaseline, passing.validator.validated(),
                "validated after a change following make");
        passing.mutate();
        ValidatorEquality.assertSame(validatedBaseline, passing.validator.validated(),
                "validated after a change following the first result call");
    }

    private static Map<String, Object> snapshot(Validator validator) {
        Map<String, Object> errors = new LinkedHashMap<>();
        for (String field : validator.errors().fields()) {
            FieldErrors forField = validator.errors().field(field);
            List<Object> texts = list();
            for (ValidationError error : forField.all()) {
                texts.add(error.message());
            }
            errors.put(field, data("rules", new ArrayList<Object>(forField.rules()),
                    "texts", texts));
        }
        Map<String, Object> failed = new LinkedHashMap<>();
        for (Map.Entry<String, List<ValidationRule>> entry : validator.failed().entrySet()) {
            List<Object> names = list();
            for (ValidationRule rule : entry.getValue()) {
                names.add(rule.ruleName());
            }
            failed.put(entry.getKey(), names);
        }
        return data("errors", errors, "failed", failed);
    }

    /**
     * One validator made from data and rules the caller keeps and can change afterwards; the
     * failing form fails the rule on the name field, the passing form fails nothing.
     */
    private static final class Scenario {

        private final Map<String, Object> input;
        private final Map<String, List<ValidationRule>> ruleMap;
        private final List<Object> tags;
        private final Validator validator;

        Scenario(Supplier<? extends Factory> factory, boolean isFailing) {
            tags = list(fresh("x"), fresh("y"));
            input = data(fresh(TAGS_FIELD), tags, fresh(NAME_FIELD), fresh("v"));
            ValidationRule nameRule = isFailing
                    ? new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT))
                    : new ValidatorRules.Counting();
            ruleMap = rules(fresh(NAME_FIELD), nameRule,
                    fresh(TAGS_FIELD), new ValidatorRules.Counting());
            validator = make(factory, input, ruleMap);
        }

        void mutate() {
            tags.add(fresh("z"));
            input.put(fresh(ADDED_FIELD), 1);
            ruleMap.get(NAME_FIELD).add(
                    new ValidatorRules.Failing(FAILING_NAME + "_more", fresh(FAIL_TEXT)));
            ruleMap.put(fresh(ADDED_FIELD),
                    new ArrayList<ValidationRule>(rules(fresh("k"),
                            new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT)))
                            .get("k")));
        }
    }
}

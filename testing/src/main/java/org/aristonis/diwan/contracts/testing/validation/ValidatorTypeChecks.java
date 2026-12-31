// --- about start ---
// desc: The checks of the type rule of a validator: it runs before the rules of its list that are
//   not implicit, a failed cast skips the other rules of that list, those rules and the validated
//   data hold the cast value, the input stays unchanged, a field missing from the input stays out
//   of the result, the last list in run order keeps its cast, and a list with two type rules is
//   refused.
// outline: ValidatorTypeChecks, of, runsFirst, failedCastSkipsListRules, otherRulesGetCastValue,
//   validatedHoldsCastValue, inputUnchanged, nullCastKept, duplicateRejectedAtMake,
//   duplicateRejectedAtSometimes, missingFieldStaysAbsent, lastListCastWins
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

/**
 * The checks of the type rule: a rule that casts the input of a field to the type the other rules
 * of its list check. The type rule runs before the other rules of its list that are not implicit,
 * a failed cast skips the other rules of that list at that path only, those rules and the
 * validated data hold the cast value, and the input stays as it was given. A field missing from
 * the input stays out of the result even when an implicit type rule ran for it, and when two lists
 * reach one path the cast of the last list wins. A list with two type rules is refused by
 * {@code make} and by {@code sometimes}.
 *
 * <p>Check names have the shape {@code validator.type.<rule>} and never change once shipped. Every
 * check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorTypeChecks {

    private static final String FIELD = "n";
    private static final String OTHER_FIELD = "m";
    private static final String LIST_FIELD = "items";
    private static final String CAST_INPUT = "25";
    private static final Integer CAST_VALUE = Integer.valueOf(25);
    private static final String BAD_INPUT = "abc";
    private static final String PLAIN_INPUT = "plain";
    private static final String MARKER = "marker";
    private static final int TWO_PATHS = 2;

    private ValidatorTypeChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the ten checks of this group, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.type.runsFirst",
                () -> runsFirst(factory)));
        checks.add(new ContractCheck("validator.type.failedCastSkipsListRules",
                () -> failedCastSkipsListRules(factory)));
        checks.add(new ContractCheck("validator.type.otherRulesGetCastValue",
                () -> otherRulesGetCastValue(factory)));
        checks.add(new ContractCheck("validator.type.validatedHoldsCastValue",
                () -> validatedHoldsCastValue(factory)));
        checks.add(new ContractCheck("validator.type.inputUnchanged",
                () -> inputUnchanged(factory)));
        checks.add(new ContractCheck("validator.type.nullCastKept",
                () -> nullCastKept(factory)));
        checks.add(new ContractCheck("validator.type.duplicateRejectedAtMake",
                () -> duplicateRejectedAtMake(factory)));
        checks.add(new ContractCheck("validator.type.duplicateRejectedAtSometimes",
                () -> duplicateRejectedAtSometimes(factory)));
        checks.add(new ContractCheck("validator.type.missingFieldStaysAbsent",
                () -> missingFieldStaysAbsent(factory)));
        checks.add(new ContractCheck("validator.type.lastListCastWins",
                () -> lastListCastWins(factory)));
        return checks;
    }

    private static void runsFirst(Supplier<? extends Factory> factory) {
        List<String> log = new ArrayList<>();
        ValidationRule first = new ValidatorRules.Counting(false, log);
        ValidationRule second = new ValidatorRules.Counting(false, log);
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), first, second, new ValidatorRules.Casting(log)));
        validator.fails();
        List<String> expected = new ArrayList<>();
        expected.add("kit_cast:" + FIELD);
        expected.add("kit_count:" + FIELD);
        expected.add("kit_count:" + FIELD);
        Verify.isTrue(expected.equals(log),
                "the type rule did not run first in its list: " + log.size()
                        + " calls were made, expected the type rule and then the other rules in"
                        + " list order");
    }

    private static void failedCastSkipsListRules(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting skipped = new ValidatorRules.Counting();
        ValidatorRules.Counting otherField = new ValidatorRules.Counting();
        ValidatorRules.Counting items = new ValidatorRules.Counting();
        ValidatorRules.Casting badCast = new ValidatorRules.Casting();
        ValidatorRules.Casting goodCast = new ValidatorRules.Casting();
        ValidatorRules.Casting itemCast = new ValidatorRules.Casting();
        List<Object> input = new ArrayList<>();
        input.add(fresh("12"));
        input.add(fresh(BAD_INPUT));
        input.add(fresh("30"));
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(BAD_INPUT), fresh(OTHER_FIELD), fresh("7"),
                        fresh(LIST_FIELD), input),
                rules(fresh(FIELD), skipped, badCast,
                        fresh(OTHER_FIELD), goodCast, otherField,
                        fresh(LIST_FIELD + ".*"), items, itemCast));
        Verify.isTrue(validator.fails(), "a failed cast did not make the validator fail");
        Verify.isTrue(skipped.calls() == 0,
                "a failed cast did not skip the other rules of its list: one ran "
                        + skipped.calls() + " times");
        Verify.isTrue(otherField.calls() == 1,
                "the rules of another field ran " + otherField.calls()
                        + " times after a failed cast, expected once");
        List<String> itemPaths = items.attributes();
        Verify.isTrue(itemPaths.size() == TWO_PATHS
                && (LIST_FIELD + ".0").equals(itemPaths.get(0))
                && (LIST_FIELD + ".2").equals(itemPaths.get(1)),
                "a failed cast skipped the other rules at more than its own path in the list");
        List<String> failedFields = new ArrayList<>(validator.errors().fields());
        List<String> expected = new ArrayList<>();
        expected.add(FIELD);
        expected.add(LIST_FIELD + ".1");
        Verify.isTrue(expected.equals(failedFields),
                "the failed casts are not reported under exactly their own paths");
        for (String path : expected) {
            Optional<ValidationError> error = validator.errors().field(path).first();
            Verify.isTrue(error.isPresent()
                    && ValidatorRules.CAST_NAME.equals(error.get().rule().ruleName())
                    && ValidatorRules.CAST_TEXT.equals(error.get().message()),
                    "the error of a failed cast does not carry the type rule's name and text");
        }
    }

    private static void otherRulesGetCastValue(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting other = new ValidatorRules.Counting();
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), other, cast));
        validator.fails();
        List<Object> received = other.values();
        Verify.isTrue(received.size() == 1,
                "the other rule ran " + received.size() + " times, expected once");
        Verify.isTrue(CAST_VALUE.equals(received.get(0)),
                "the other rule did not get the cast value of its type rule");
        List<Object> seen = cast.values();
        Verify.isTrue(seen.size() == 1 && CAST_INPUT.equals(seen.get(0)),
                "the type rule did not get the input value");
    }

    private static void validatedHoldsCastValue(Supplier<? extends Factory> factory) {
        List<String> keys = new ArrayList<>();
        keys.add(FIELD);
        keys.add(OTHER_FIELD);
        for (boolean viaValidate : new boolean[] {true, false}) {
            String call = viaValidate ? "validate()" : "validated()";
            Validator validator = make(factory,
                    data(fresh(FIELD), fresh(CAST_INPUT), fresh(OTHER_FIELD), fresh(PLAIN_INPUT)),
                    rules(fresh(FIELD), new ValidatorRules.Casting(),
                            fresh(OTHER_FIELD), new ValidatorRules.Counting()));
            Map<String, Object> result =
                    viaValidate ? validator.validate() : validator.validated();
            Verify.isTrue(data(FIELD, CAST_VALUE, OTHER_FIELD, PLAIN_INPUT).equals(result),
                    call + " does not hold the cast value for the type rule field and the"
                            + " input value for the other field");
            Verify.isTrue(result.get(FIELD) instanceof Integer,
                    call + " does not hold the cast value as the type the rule produced");
            Verify.isTrue(keys.equals(new ArrayList<>(result.keySet())),
                    call + " changed the order of the keys");
        }
    }

    private static void inputUnchanged(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh(FIELD), fresh(CAST_INPUT));
        ValidatorRules.Viewing viewing = new ValidatorRules.Viewing();
        ValidatorRules.Counting afterRule = new ValidatorRules.Counting();
        Validator validator = make(factory, input,
                rules(fresh(FIELD), viewing, new ValidatorRules.Casting()));
        validator.after(afterRule);
        validator.fails();
        Verify.isTrue(afterRule.calls() == 1,
                "the after rule ran " + afterRule.calls() + " times, expected once");
        Verify.isTrue(input.size() == 1 && CAST_INPUT.equals(input.get(FIELD)),
                "the type rule changed the input map of the caller");
        Map<String, Object> view = viewing.view();
        Verify.isTrue(view != null && CAST_INPUT.equals(view.get(FIELD)),
                "get did not give a field-aware rule the input value of the cast field");
        Object afterData = afterRule.values().get(0);
        Verify.isTrue(afterData instanceof Map
                && CAST_INPUT.equals(((Map<?, ?>) afterData).get(FIELD)),
                "the data given to the after rule does not hold the input value of the cast"
                        + " field");
    }

    private static void nullCastKept(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting other = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                rules(fresh(FIELD), ValidatorRules.Casting.nullable(), other));
        Verify.isTrue(!validator.fails(), "a cast that returned null failed the validator");
        List<Object> received = other.values();
        Verify.isTrue(received.size() == 1 && received.get(0) == null,
                "the other rule did not get the null cast value");
        Map<String, Object> validated = validator.validated();
        Verify.isTrue(validated.size() == 1 && validated.containsKey(FIELD)
                && validated.get(FIELD) == null,
                "validated() does not keep the key of a null cast with the value null");
    }

    private static void duplicateRejectedAtMake(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting other = new ValidatorRules.Counting();
        Verify.expectCoded(DiwanContractsValidationTypeRuleDuplicateException.class,
                DiwanContractsErrorCode.VALIDATION_TYPE_RULE_DUPLICATE,
                () -> make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                        rules(fresh(FIELD), new ValidatorRules.Casting(), other,
                                new ValidatorRules.Casting())));
        Verify.isTrue(other.calls() == 0, "make ran a rule of a list with two type rules");
    }

    private static void duplicateRejectedAtSometimes(Supplier<? extends Factory> factory) {
        for (boolean conditionHolds : new boolean[] {true, false}) {
            for (boolean singleAttribute : new boolean[] {true, false}) {
                Validator validator = make(factory, data(fresh(FIELD), fresh(CAST_INPUT)),
                        rules(fresh(FIELD), new ValidatorRules.Counting()));
                List<ValidationRule> twoCasts = new ArrayList<>();
                twoCasts.add(new ValidatorRules.Casting());
                twoCasts.add(new ValidatorRules.Casting());
                Verify.expectCoded(DiwanContractsValidationTypeRuleDuplicateException.class,
                        DiwanContractsErrorCode.VALIDATION_TYPE_RULE_DUPLICATE,
                        () -> {
                            if (singleAttribute) {
                                validator.sometimes(fresh(FIELD), twoCasts,
                                        input -> conditionHolds);
                            } else {
                                validator.sometimes(Collections.singletonList(fresh(FIELD)),
                                        twoCasts, input -> conditionHolds);
                            }
                        });
            }
        }
    }

    private static void missingFieldStaysAbsent(Supplier<? extends Factory> factory) {
        for (boolean viaValidate : new boolean[] {true, false}) {
            String call = viaValidate ? "validate()" : "validated()";
            ValidatorRules.Marking marking = new ValidatorRules.Marking(MARKER, true);
            Validator validator = make(factory, data(fresh(OTHER_FIELD), fresh(PLAIN_INPUT)),
                    rules(fresh(FIELD), marking,
                            fresh(OTHER_FIELD), new ValidatorRules.Counting()));
            Map<String, Object> result =
                    viaValidate ? validator.validate() : validator.validated();
            List<Object> seen = marking.values();
            Verify.isTrue(seen.size() == 1 && seen.get(0) == null,
                    "the implicit type rule did not run once with null for the missing field");
            Verify.isTrue(data(OTHER_FIELD, PLAIN_INPUT).equals(result)
                    && !result.containsKey(FIELD),
                    call + " holds a key for a field missing from the input after an implicit"
                            + " type rule ran for it");
        }
    }

    private static void lastListCastWins(Supplier<? extends Factory> factory) {
        List<Object> input = new ArrayList<>();
        input.add(fresh("1"));
        input.add(fresh("2"));
        Validator validator = make(factory, data(fresh(LIST_FIELD), input),
                rules(fresh(LIST_FIELD + ".*"), new ValidatorRules.Casting(),
                        fresh(LIST_FIELD + ".0"), new ValidatorRules.Marking(MARKER, false)));
        List<Object> expected = new ArrayList<>();
        expected.add(MARKER);
        expected.add(Integer.valueOf(2));
        Verify.isTrue(data(LIST_FIELD, expected).equals(validator.validated()),
                "validated() does not hold the cast of the last list in run order for a path"
                        + " that two lists with type rules reach");
    }
}

// --- about start ---
// desc: The checks of the calls a field-aware rule gets, of the rule key and the input values its
//   view gives, and of the paths the view refuses.
// outline: ValidatorFieldChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.MARKER;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.keyed;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;

/**
 * The checks of the calls a field-aware rule gets and of what its view answers: the values and
 * failures of those calls, a missing field told from a present null, input values, the item each
 * star stands for, the rule key, refused paths and read-only values.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class ValidatorFieldChecks {

    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "b";
    private static final String NULL_FIELD = "n";
    private static final String MISSING_FIELD = "m";
    private static final String ITEMS_FIELD = "items";
    private static final String TYPE_PATH = "items.*.type";
    private static final String CODE_PATH = "items.*.code";
    private static final String PRICES_FIELD = "prices";
    private static final String PRICE_ITEMS = "prices.*";

    private ValidatorFieldChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.fields.callsCarryTheView",
                () -> callsCarryTheView(factory)));
        checks.add(new ContractCheck("validator.fields.presentNullToldFromMissing",
                () -> presentNullToldFromMissing(factory)));
        checks.add(new ContractCheck("validator.fields.inputValuesNotCast",
                () -> inputValuesNotCast(factory)));
        checks.add(new ContractCheck("validator.fields.starReadsTheSameItem",
                () -> starReadsTheSameItem(factory)));
        checks.add(new ContractCheck("validator.fields.starKeepsADottedKey",
                () -> starKeepsADottedKey(factory)));
        checks.add(new ContractCheck("validator.fields.starFollowsTheHoldingList",
                () -> starFollowsTheHoldingList(factory)));
        checks.add(new ContractCheck("validator.fields.listAndMapNamedByText",
                () -> listAndMapNamedByText(factory)));
        checks.add(new ContractCheck("validator.fields.mistakenPathThrows",
                () -> mistakenPathThrows(factory)));
        checks.add(new ContractCheck("validator.fields.afterRuleReadsPlainNames",
                () -> afterRuleReadsPlainNames(factory)));
        checks.add(new ContractCheck("validator.fields.valuesAreReadOnly",
                () -> valuesAreReadOnly(factory)));
        checks.add(new ContractCheck("validator.fields.typeRuleStillCast",
                () -> typeRuleStillCast(factory)));
        checks.add(new ContractCheck("validator.fields.ruleKeyNamesTheHoldingList",
                () -> ruleKeyNamesTheHoldingList(factory)));
        return checks;
    }

    private static void callsCarryTheView(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading present = new ValidatorFieldRules.Reading(false);
        ValidatorFieldRules.Reading missing = new ValidatorFieldRules.Reading(true);
        ValidatorFieldRules.Reading skipped = new ValidatorFieldRules.Reading(false);
        make(factory, data(fresh(FIELD), fresh("v"), fresh(NULL_FIELD), null),
                rules(fresh(FIELD), present, fresh(NULL_FIELD), present,
                        fresh(MISSING_FIELD), missing, fresh(OTHER_FIELD), skipped)).fails();
        Verify.isTrue(Arrays.asList("validate:a", "validate:n").equals(present.calls()),
                "a present field and a present null did not each call validate with the view");
        Verify.isTrue(Arrays.asList("missing:m").equals(missing.calls()),
                "a missing field of an implicit rule did not call validateMissing with the view");
        Verify.isTrue(skipped.calls().isEmpty(),
                "a rule that is not implicit was called for a missing field");
        failuresReachTheErrors(factory);
    }

    private static void failuresReachTheErrors(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Failing failing = new ValidatorFieldRules.Failing();
        Validator validator = make(factory, data(fresh(FIELD), fresh("v")),
                rules(fresh(FIELD), failing, fresh(MISSING_FIELD), failing));
        Verify.isTrue(validator.fails(), "a failure of a field-aware rule did not fail the run");
        List<String> found = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            found.add(error.field() + ":" + error.rule().ruleName());
        }
        for (String field : Arrays.asList(FIELD, MISSING_FIELD)) {
            Verify.isTrue(found.contains(field + ":" + ValidatorFieldRules.FAILING_NAME),
                    "the failure of a field-aware rule is not an error of the field " + field);
        }
    }

    private static void presentNullToldFromMissing(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading rule =
                new ValidatorFieldRules.Reading(false, NULL_FIELD, MISSING_FIELD);
        make(factory, data(fresh(FIELD), fresh("v"), fresh(NULL_FIELD), null),
                rules(fresh(FIELD), rule)).fails();
        expectAnswers(rule, "a present null and a missing field", true, null, false, null);
    }

    private static void inputValuesNotCast(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading rule =
                new ValidatorFieldRules.Reading(false, NULL_FIELD, OTHER_FIELD);
        ValidatorFieldRules.Reading typed =
                new ValidatorFieldRules.Reading(false, NULL_FIELD);
        make(factory,
                data(fresh(NULL_FIELD), fresh("7"), fresh(OTHER_FIELD), fresh("x"),
                        fresh(FIELD), fresh("v")),
                rules(fresh(NULL_FIELD), new ValidatorRules.Casting(), typed,
                        fresh(OTHER_FIELD), new ValidatorRules.Casting(),
                        fresh(FIELD), rule)).fails();
        expectAnswers(rule, "a cast field and a field whose cast failed", true, "7", true, "x");
        Verify.isTrue(Arrays.asList(7).equals(typed.values()),
                "a field-aware rule next to a type rule did not get the cast value");
        expectAnswers(typed, "the field of the rule, next to its type rule", true, "7");
        ownFieldAgainstAnother(factory);
    }

    private static void ownFieldAgainstAnother(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading typed =
                new ValidatorFieldRules.Reading(false, "~", OTHER_FIELD);
        make(factory, data(fresh(FIELD), fresh("5"), fresh(OTHER_FIELD), fresh("5")),
                rules(fresh(FIELD), new ValidatorRules.Casting(), typed,
                        fresh(OTHER_FIELD), new ValidatorRules.Casting())).fails();
        Verify.isTrue(Arrays.asList(5).equals(typed.values()),
                "a field-aware rule next to a type rule did not get the cast value");
        expectAnswers(typed, "get of the rule key against get of an equal field",
                true, "5", true, "5");
    }

    private static void starReadsTheSameItem(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(
                fresh(ITEMS_FIELD), list(item("c0", "t0"), item("c1", "t1")),
                "rows", list(
                        data("id", "r5", "cells", list(data("t", "00"), data("t", "01"))),
                        data("id", "r6", "cells", list(data("t", "10")))));
        ValidatorFieldRules.Reading oneStar =
                new ValidatorFieldRules.Reading(false, TYPE_PATH, "items.*.meta.type");
        ValidatorFieldRules.Reading shallower =
                new ValidatorFieldRules.Reading(false, CODE_PATH);
        ValidatorFieldRules.Reading twoStars =
                new ValidatorFieldRules.Reading(true, "rows.*.cells.*.t", "rows.*.id");
        make(factory, input, rules(CODE_PATH, oneStar, "items.*.meta.type", shallower,
                "rows.*.cells.*.v", twoStars)).fails();
        expectAnswers(oneStar, "one star, to the same and to a greater depth",
                true, "t0", true, "t0", true, "t1", true, "t1");
        expectAnswers(shallower, "one star from a deeper key", true, "c0", true, "c1");
        expectAnswers(twoStars, "two stars, and one star of a key with two",
                true, "00", true, "r5", true, "01", true, "r5", true, "10", true, "r6");
    }

    private static Map<String, Object> item(String code, String type) {
        return data("code", code, "type", type, "meta", data("type", type));
    }

    private static void starKeepsADottedKey(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh(ITEMS_FIELD),
                data("a.b", data("type", "dotted", "code_confirmation", "own"),
                        "a", data("b", data("type", "nested", "code_confirmation", "twin"))));
        ValidatorFieldRules.Reading rule =
                new ValidatorFieldRules.Reading(true, TYPE_PATH, "~_confirmation");
        make(factory, input, rules(CODE_PATH, rule)).fails();
        expectAnswers(rule, "an item key with a dot beside a nested twin, by a star path and by"
                        + " a sibling of the rule key",
                true, "dotted", true, "own", false, null, false, null);
        integerAndNullKeys(factory);
    }

    private static void integerAndNullKeys(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading rule = new ValidatorFieldRules.Reading(true, TYPE_PATH);
        make(factory,
                data(fresh(ITEMS_FIELD), keyed(Integer.valueOf(1), data("type", "integer"),
                        null, data("type", "none"))),
                rules(CODE_PATH, rule)).fails();
        expectAnswers(rule, "an Integer item key and a null one", true, "integer", true, "none");
    }

    private static void starFollowsTheHoldingList(Supplier<? extends Factory> factory) {
        // Both keys reach items.0.code: "*" is position 0 in one and "items" in the other.
        ValidatorFieldRules.Reading rule =
                new ValidatorFieldRules.Reading(true, CODE_PATH, "*.0.code");
        make(factory, data(fresh(ITEMS_FIELD), list(data("code", "c"))),
                rules(CODE_PATH, rule, "*.0.code", rule)).fails();
        expectAnswers(rule, "one rule in two lists with different keys on one path",
                true, "c", false, null, false, null, true, "c");
    }

    private static void listAndMapNamedByText(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(
                "left", list("x"), "right", data("0", "zero"),
                "from", data("0", "x"), "to", list("first"));
        ValidatorFieldRules.Reading fromList =
                new ValidatorFieldRules.Reading(false, "right.*", "left.00", "left.+0");
        ValidatorFieldRules.Reading fromMap = new ValidatorFieldRules.Reading(false, "to.*");
        make(factory, input, rules("left.*", fromList, "from.*", fromMap)).fails();
        expectAnswers(fromList, "a list position asked of a map, and no list index",
                true, "zero", false, null, false, null);
        expectAnswers(fromMap, "a map key asked of a list", true, "first");
        integerKeyAskedOfList(factory);
    }

    // The text of the key would name the second price, which the key itself does not.
    private static void integerKeyAskedOfList(Supplier<? extends Factory> factory) {
        ValidatorCastRules.BothKinds asking = new ValidatorCastRules.BothKinds(PRICE_ITEMS);
        make(factory,
                data(fresh(ITEMS_FIELD), keyed(Integer.valueOf(1), "x"),
                        fresh(PRICES_FIELD), list(fresh("25"), fresh("41"))),
                rules("items.*", asking, PRICE_ITEMS, new ValidatorRules.Casting())).fails();
        Verify.isTrue(Arrays.asList(false, null, false, null).equals(asking.found()),
                "an Integer item key asked of a list read a list item");
    }

    private static void mistakenPathThrows(Supplier<? extends Factory> factory) {
        Class<?> misplaced = DiwanContractsValidationRuleMisplacedException.class;
        Class<?> illegal = IllegalArgumentException.class;
        expectRefused(factory, "items.*", "prices.*.*", misplaced);
        expectRefused(factory, ITEMS_FIELD, PRICE_ITEMS, misplaced);
        expectRefused(factory, "items.*", "", illegal);
        expectRefused(factory, "items.*", "prices..x", illegal);
        expectRefused(factory, "items.*", "prices.", illegal);
        expectRefused(factory, "items.*", ".prices", illegal);
        expectRefused(factory, ITEMS_FIELD, null, NullPointerException.class);
    }

    private static void expectRefused(Supplier<? extends Factory> factory, String ruleKey,
            String path, Class<?> expected) {
        List<Consumer<FieldValues>> asks = new ArrayList<>();
        asks.add(view -> view.has(path));
        asks.add(view -> view.get(path));
        asks.add(view -> view.hasCast(path));
        asks.add(view -> view.getCast(path));
        for (Consumer<FieldValues> ask : asks) {
            ValidatorRules.Casting cast = new ValidatorRules.Casting();
            Validator validator = make(factory,
                    data(fresh(ITEMS_FIELD), data(fresh(MARKER), fresh(MARKER)),
                            fresh(PRICES_FIELD), list(fresh("25"))),
                    rules(ruleKey, new ValidatorFieldRules.Acting(ask), PRICE_ITEMS, cast));
            Throwable first = thrownBy(validator);
            String what = "the path " + (path == null ? "null" : "\"" + path + "\"")
                    + " under the rule key " + ruleKey;
            Verify.isTrue(first != null && first == thrownBy(validator),
                    what + " did not end the run with one throwable on every result call");
            expectThrown(first, expected, what);
            Verify.isTrue(cast.calls() == 0, what + " ran a cast before it was refused");
        }
    }

    // A subclass passes; the coded error is not an IllegalArgumentException, so the two stay apart.
    private static void expectThrown(Throwable thrown, Class<?> expected, String what) {
        Verify.isTrue(expected.isInstance(thrown),
                what + " did not end the run with a " + expected.getSimpleName());
        if (thrown instanceof DiwanContractsValidationRuleMisplacedException) {
            Verify.isTrue(((DiwanContractsValidationRuleMisplacedException) thrown).errorCode()
                            == DiwanContractsErrorCode.VALIDATION_RULE_MISPLACED,
                    what + " did not give the code of a misplaced rule");
        }
        Verify.isTrue(!String.valueOf(thrown.getMessage()).contains(MARKER),
                what + " gave an exception that names a key or a value of the input");
    }

    private static Throwable thrownBy(Validator validator) {
        try {
            validator.fails();
            return null;
        } catch (RuntimeException thrown) {
            return thrown;
        }
    }

    private static void afterRuleReadsPlainNames(Supplier<? extends Factory> factory) {
        Map<String, Object> input =
                data(fresh(FIELD), data(fresh(OTHER_FIELD), fresh("v")),
                        fresh(ITEMS_FIELD), list("x"), fresh(NULL_FIELD), fresh("25"));
        ValidatorFieldRules.Reading plain =
                new ValidatorFieldRules.Reading(false, "a.b", NULL_FIELD);
        ValidatorStopRules.Asking untyped = new ValidatorStopRules.Asking(fresh("a.b"));
        ValidatorStopRules.Asking typed = new ValidatorStopRules.Asking(fresh(NULL_FIELD));
        // A field list with a star runs first, so a star or a key left over would be found.
        make(factory, input, rules("items.*", new ValidatorRules.Counting(),
                        fresh(NULL_FIELD), new ValidatorRules.Casting()))
                .after(plain).after(untyped).after(typed).fails();
        expectAnswers(plain, "plain names asked by an after rule", true, "v", true, "25");
        Verify.isTrue(Arrays.asList("").equals(plain.keys()),
                "the rule key of an after rule is not empty");
        Verify.isTrue(Arrays.asList(true, "v").equals(untyped.found()),
                "an after rule did not read an untyped field through hasCast and getCast");
        Verify.isTrue(Arrays.asList(true, 25).equals(typed.found()),
                "an after rule did not read a cast value through hasCast and getCast");
        Class<?> misplaced = DiwanContractsValidationRuleMisplacedException.class;
        expectAfterRefused(factory, input, view -> view.has("a.*"), misplaced);
        expectAfterRefused(factory, input, view -> view.getCast("a.*"), misplaced);
        expectAfterRefused(factory, input, view -> view.get(""), IllegalArgumentException.class);
    }

    private static void expectAfterRefused(Supplier<? extends Factory> factory,
            Map<String, Object> input, Consumer<FieldValues> ask, Class<?> expected) {
        Validator validator = make(factory, input,
                rules("items.*", new ValidatorRules.Counting()))
                .after(new ValidatorFieldRules.Acting(ask));
        expectThrown(thrownBy(validator), expected, "a mistaken path of an after rule");
    }

    private static void valuesAreReadOnly(Supplier<? extends Factory> factory) {
        List<Boolean> refused = new ArrayList<>();
        Consumer<FieldValues> change = view -> {
            Map<?, ?> outer = (Map<?, ?>) view.get(FIELD);
            List<?> inner = (List<?>) outer.get(OTHER_FIELD);
            Map<?, ?> deepest = (Map<?, ?>) inner.get(0);
            refused.add(refuses(outer::clear));
            refused.add(refuses(inner::clear));
            refused.add(refuses(deepest::clear));
        };
        make(factory, data(fresh(FIELD), data(fresh(OTHER_FIELD), list(data("c", "d")))),
                rules(fresh(MISSING_FIELD), new ValidatorFieldRules.Acting(change))).fails();
        Verify.isTrue(Arrays.asList(true, true, true).equals(refused),
                "a map or list of the view could be changed at some depth");
    }

    private static boolean refuses(Runnable change) {
        try {
            change.run();
            return false;
        } catch (UnsupportedOperationException expected) {
            return true;
        }
    }

    private static void typeRuleStillCast(Supplier<? extends Factory> factory) {
        String marker = fresh("m");
        ValidatorFieldRules.TypeAndReading plain =
                new ValidatorFieldRules.TypeAndReading(marker, false);
        ValidatorFieldRules.TypeAndReading implicit =
                new ValidatorFieldRules.TypeAndReading(marker, true);
        Map<String, Object> validated = make(factory, data(fresh(FIELD), fresh("v")),
                rules(fresh(FIELD), plain, fresh(MISSING_FIELD), implicit)).validated();
        Verify.isTrue(plain.casts() == 1 && implicit.casts() == 1,
                "a field-aware type rule was not cast once for its field");
        Verify.isTrue(plain.otherCalls() == 0 && implicit.otherCalls() == 0,
                "a field-aware type rule was called through a method other than cast");
        Verify.isTrue(marker.equals(validated.get(FIELD)),
                "the validated data does not hold the cast value of a field-aware type rule");
    }

    private static void ruleKeyNamesTheHoldingList(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.Reading own =
                new ValidatorFieldRules.Reading(false, "~", "~_confirmation");
        ValidatorFieldRules.Reading plain = new ValidatorFieldRules.Reading(false);
        ValidatorFieldRules.Reading ahead = new ValidatorFieldRules.Reading(true);
        ValidatorFieldRules.Reading missing = new ValidatorFieldRules.Reading(true);
        ValidatorFieldRules.Reading added = new ValidatorFieldRules.Reading(false);
        ValidatorFieldRules.Reading after = new ValidatorFieldRules.Reading(false);
        // The implicit rules of the later lists run ahead of their own lists.
        Validator validator = make(factory,
                data(fresh(FIELD), fresh("v"), fresh("a_confirmation"), fresh("w"),
                        fresh(ITEMS_FIELD), list(data("a", "i0"))),
                rules(fresh(FIELD), own, "items.*.a", plain, "items.0.a", ahead,
                        "items.*.m", new ValidatorRules.Counting(), "items.0.m", missing));
        ValidatorStopRules.addAlways(validator, FIELD, added);
        validator.after(after).fails();
        expectAnswers(own, "the field of the rule key and its sibling", true, "v", true, "w");
        expectKey(own, FIELD, "a rule of a plain list");
        expectKey(plain, "items.*.a", "a rule of a list with a star");
        expectKey(ahead, "items.0.a", "an implicit rule run ahead of its list");
        expectKey(missing, "items.0.m", "validateMissing run ahead of its list");
        expectKey(added, FIELD, "a rule added by sometimes");
        expectKey(after, "", "an after rule");
    }

    private static void expectKey(ValidatorFieldRules.Reading rule, String key, String what) {
        Verify.isTrue(Arrays.asList(key).equals(rule.keys()),
                what + ": ruleKey did not give the key of the list that holds the rule");
    }

    private static void expectAnswers(
            ValidatorFieldRules.Reading rule, String what, Object... answers) {
        Verify.isTrue(Arrays.asList(answers).equals(rule.answers()),
                what + ": the view gave a wrong answer of has or get");
    }
}

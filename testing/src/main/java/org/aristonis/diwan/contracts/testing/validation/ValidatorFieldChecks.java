// --- about start ---
// desc: The checks of the view of the input fields that a field-aware rule gets.
// outline: ValidatorFieldChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.MARKER;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.InputValues;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of the calls a field-aware rule gets and of what its view of the input answers: the
 * values and failures of those calls, a missing field told from a present null, input values, the
 * item each star stands for, refused paths and read-only values.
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
        checks.add(new ContractCheck("validator.fields.otherViewsStillReachTheRule",
                () -> otherViewsStillReachTheRule(factory)));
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
                data("a.b", data("type", "dotted"),
                        "a", data("b", data("type", "nested"))));
        ValidatorFieldRules.Reading rule = new ValidatorFieldRules.Reading(true, TYPE_PATH);
        make(factory, input, rules(CODE_PATH, rule)).fails();
        expectAnswers(rule, "an item key with a dot beside a nested twin",
                true, "dotted", false, null);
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
    }

    private static void mistakenPathThrows(Supplier<? extends Factory> factory) {
        expectRefused(factory, "items.*", "items.*.*");
        expectRefused(factory, ITEMS_FIELD, "items.*");
        expectRefused(factory, "items.*", "");
        expectRefused(factory, "items.*", "items..x");
        expectRefused(factory, "items.*", "items.");
        Throwable thrown = thrownByAsking(factory, ITEMS_FIELD, view -> view.has(null));
        Verify.isTrue(thrown instanceof NullPointerException,
                "a null path did not end the run with a NullPointerException");
    }

    private static void expectRefused(
            Supplier<? extends Factory> factory, String ruleKey, String path) {
        List<Consumer<InputValues>> asks = new ArrayList<>();
        asks.add(view -> view.has(path));
        asks.add(view -> view.get(path));
        for (Consumer<InputValues> ask : asks) {
            Throwable thrown = thrownByAsking(factory, ruleKey, ask);
            String what = "the path \"" + path + "\" under the rule key " + ruleKey;
            Verify.isTrue(thrown instanceof IllegalArgumentException,
                    what + " did not end the run with an IllegalArgumentException");
            Verify.isTrue(!String.valueOf(thrown.getMessage()).contains(MARKER),
                    what + " gave an exception that names a key or a value of the input");
        }
    }

    /** Returns what two result calls throw, or null unless both throw the same object. */
    private static Throwable thrownByAsking(
            Supplier<? extends Factory> factory, String ruleKey, Consumer<InputValues> ask) {
        Validator validator = make(factory,
                data(fresh(ITEMS_FIELD), data(fresh(MARKER), fresh(MARKER))),
                rules(ruleKey, new ValidatorFieldRules.Acting(ask)));
        Throwable first = thrownBy(validator);
        return first == thrownBy(validator) ? first : null;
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
                        fresh(ITEMS_FIELD), list("x"));
        ValidatorFieldRules.Reading plain = new ValidatorFieldRules.Reading(false, "a.b");
        make(factory, input, rules()).after(plain).fails();
        expectAnswers(plain, "a plain name asked by an after rule", true, "v");
        // A field list with a star runs first, so a star left over from it would be found.
        Validator starred = make(factory, input,
                rules("items.*", new ValidatorRules.Counting()))
                .after(new ValidatorFieldRules.Acting(view -> view.has("a.*")));
        Verify.isTrue(thrownBy(starred) instanceof IllegalArgumentException,
                "a star in an after rule did not end the run with an IllegalArgumentException");
    }

    private static void valuesAreReadOnly(Supplier<? extends Factory> factory) {
        List<Boolean> refused = new ArrayList<>();
        Consumer<InputValues> change = view -> {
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

    private static void otherViewsStillReachTheRule(Supplier<? extends Factory> factory) {
        ValidatorFieldRules.EveryView rule = new ValidatorFieldRules.EveryView(NULL_FIELD);
        make(factory, data(fresh(NULL_FIELD), fresh("7"), fresh(FIELD), fresh("v")),
                rules(fresh(NULL_FIELD), new ValidatorRules.Casting(),
                        fresh(FIELD), rule, fresh(MISSING_FIELD), rule)).fails();
        Verify.isTrue(Arrays.asList("7", 7, "7", "7", 7, "7").equals(rule.seen()),
                "a rule that is also data-aware and cast-aware was not given every view before "
                        + "its call, for a present and for a missing field");
    }

    private static void expectAnswers(
            ValidatorFieldRules.Reading rule, String what, Object... answers) {
        Verify.isTrue(Arrays.asList(answers).equals(rule.answers()),
                what + ": the view gave a wrong answer of has or get");
    }
}

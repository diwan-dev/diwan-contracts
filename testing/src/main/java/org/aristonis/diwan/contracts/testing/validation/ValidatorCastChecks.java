// --- about start ---
// desc: The checks of the cast values a field-aware rule reads: when a field is cast, what
//   hasCast and getCast answer, and what becomes of errors and throws.
// outline: ValidatorCastChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorCastRules.expectRead;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.FACTORY;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.MARKER;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.addAlways;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.expectCalls;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.expectErrorFields;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of the cast values of {@code FieldValues}: a field is cast once, on demand or at its
 * turn, missing, failed, null and untyped fields stay apart, the errors and throws of a cast made
 * on demand reach the run, and the values handed out are read-only. The paths that name a cast
 * value are checked in {@link ValidatorCastPathChecks}.
 *
 * <p>Check names have the shape {@code validator.casts.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorCastChecks {

    private static final String ASKER = "asker";
    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "b";
    private static final String LATER_FIELD = "c";
    private static final String CAST_FIELD = "d";
    private static final String START = "start";
    private static final String END = "end";
    private static final String PLAIN_INPUT = "plain";
    private static final String DIGITS = "25";
    private static final String BAD_INPUT = "abc";
    private static final String LATE = "late";
    private static final String FAILING_NAME = "kit_failing";
    private static final String FAIL_TEXT = "the kit rule failed";

    private ValidatorCastChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.casts.castsOtherFieldOnce",
                () -> castsOtherFieldOnce(factory)));
        checks.add(new ContractCheck("validator.casts.pathWithoutTypeRuleGivesInput",
                () -> pathWithoutTypeRuleGivesInput(factory)));
        checks.add(new ContractCheck("validator.casts.missingAndFailedHaveNoValue",
                () -> missingAndFailedHaveNoValue(factory)));
        checks.add(new ContractCheck("validator.casts.allowsNullIsNotCast",
                () -> allowsNullIsNotCast(factory)));
        checks.add(new ContractCheck("validator.casts.lastListDecides",
                () -> lastListDecides(factory)));
        checks.add(new ContractCheck("validator.casts.errorsRecordedAtFieldTurn",
                () -> errorsRecordedAtFieldTurn(factory)));
        checks.add(new ContractCheck("validator.casts.errorsDiscardedWhenRunStops",
                () -> errorsDiscardedWhenRunStops(factory)));
        checks.add(new ContractCheck("validator.casts.castThrowEndsRun",
                () -> castThrowEndsRun(factory)));
        checks.add(new ContractCheck("validator.casts.valuesAreReadOnly",
                () -> valuesAreReadOnly(factory)));
        checks.add(new ContractCheck("validator.casts.typeRuleGetsNoView",
                () -> typeRuleGetsNoView(factory)));
        return checks;
    }

    private static void castsOtherFieldOnce(Supplier<? extends Factory> factory) {
        askedBeforeTheTurn(factory);
        askedAfterTheTurnAndByOwnList(factory);
        failedCastAskedTwice(factory);
        sharedRulesOverTwoValidators(factory);
        ownFieldAskedByImplicitRule(factory);
        twoFieldsAskingEachOther(factory);
    }

    private static void ownFieldAskedByImplicitRule(Supplier<? extends Factory> factory) {
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorStopRules.Asking own = ValidatorStopRules.Asking.ownKey();
        Validator validator = make(factory, data(fresh(START), fresh(DIGITS)),
                rules(fresh(START), cast, own));
        Verify.isTrue(!validator.fails(), "a run that asks for its rule key failed");
        expectRead("the rule key asked by an implicit rule", own, true, 25);
        expectCalls("the type rule of a field asked by its implicit rule", cast.calls(), 1);
    }

    private static void twoFieldsAskingEachOther(Supplier<? extends Factory> factory) {
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorCastRules.CrossAsking asking =
                new ValidatorCastRules.CrossAsking("1", "pair.x", "pair.y");
        Validator validator = make(factory,
                data(fresh("pair"), data(fresh("x"), fresh("1"), fresh("y"), fresh("2"))),
                rules(fresh("pair.*"), cast, asking));
        Verify.isTrue(!validator.fails(), "a run of two fields that ask each other failed");
        Verify.isTrue(list(2, 1).equals(asking.found()),
                "two fields that ask each other did not get each other's cast value");
        expectCalls("the type rule of two fields that ask each other", cast.calls(), 2);
    }

    private static void askedBeforeTheTurn(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking first = asking(START);
        ValidatorStopRules.Asking second = asking(START);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(END), fresh("30"), fresh(START),
                fresh(DIGITS)),
                rules(fresh(END), first, second, new ValidatorRules.Casting(),
                        fresh(START), cast, count));
        Verify.isTrue(!validator.fails(), "a run that asks for a field of digits failed");
        expectRead("a field asked before its turn", first, true, 25);
        expectRead("a field asked a second time", second, true, 25);
        expectCalls("the type rule of a field asked before its turn", cast.calls(), 1);
        Verify.isTrue(list(25).equals(count.values()),
                "the rule after the type rule did not get the value cast on demand");
    }

    private static void askedAfterTheTurnAndByOwnList(Supplier<? extends Factory> factory) {
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorStopRules.Asking later = asking(START);
        Validator after = make(factory,
                data(fresh(START), fresh(DIGITS), fresh(END), fresh(PLAIN_INPUT)),
                rules(fresh(START), cast, fresh(END), later));
        Verify.isTrue(!after.fails(), "a run that asks for an earlier field failed");
        expectRead("a field asked after its turn", later, true, 25);
        expectCalls("the type rule of a field asked after its turn", cast.calls(), 1);

        ValidatorRules.Casting own = new ValidatorRules.Casting();
        ValidatorStopRules.Asking sibling = asking(START);
        Validator sameList = make(factory, data(fresh(START), fresh(DIGITS)),
                rules(fresh(START), own, sibling));
        Verify.isTrue(!sameList.fails(), "a run that asks for its own field failed");
        expectRead("a field asked by a rule of its own list", sibling, true, 25);
        expectCalls("the type rule of a field asked by its own list", own.calls(), 1);
    }

    private static void failedCastAskedTwice(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking first = asking(START);
        ValidatorStopRules.Asking second = asking(START);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(END), fresh(PLAIN_INPUT), fresh(START), fresh(BAD_INPUT)),
                rules(fresh(END), first, second, fresh(START), cast));
        expectErrorFields(validator, "a failed cast asked for twice", START);
        expectCalls("a type rule that failed on demand", cast.calls(), 1);
        expectRead("a failed cast", first, false, null);
        expectRead("a failed cast asked again", second, false, null);
        Verify.isTrue(validator.errors().all().size() == 1,
                "a failed cast asked for twice did not record exactly one error");
    }

    private static void sharedRulesOverTwoValidators(Supplier<? extends Factory> factory) {
        Factory built = Verify.built(factory, FACTORY);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        ValidatorRules.Counting count = new ValidatorRules.Counting();
        for (String digits : new String[] {DIGITS, "41"}) {
            // The asking rule keeps what it read, so each validator gets its own.
            ValidatorStopRules.Asking asking = asking(START);
            Validator validator = make(() -> built,
                    data(fresh(END), fresh(PLAIN_INPUT), fresh(START), fresh(digits)),
                    rules(fresh(END), asking, fresh(START), cast, count));
            Verify.isTrue(!validator.fails(), "a run over shared rule instances failed");
            expectRead("a type rule shared by two validators", asking, true,
                    Integer.valueOf(digits));
        }
        expectCalls("a type rule shared by two validators", cast.calls(), 2);
        Verify.isTrue(list(25, 41).equals(count.values()),
                "a rule shared by two validators did not get each one's own cast value");
    }

    private static void pathWithoutTypeRuleGivesInput(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking parent = asking("p");
        ValidatorStopRules.Asking typed = asking("p.c");
        ValidatorStopRules.Asking big = asking("big");
        ValidatorStopRules.Asking small = asking("small");
        ValidatorStopRules.Asking none = asking("none");
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("p"), data(fresh("c"), fresh("2")),
                        fresh("big"), Long.valueOf(5L), fresh("small"), Integer.valueOf(6),
                        fresh("none"), null),
                rules(fresh(ASKER), parent, typed, big, small, none, fresh("p.c"), cast,
                        fresh("big"), new ValidatorRules.Counting()));
        Verify.isTrue(!validator.fails(), "a run that asks for untyped paths failed");
        expectRead("an untyped parent of a typed path", parent, true, data("c", "2"));
        expectRead("the typed path under it", typed, true, 2);
        expectRead("an untyped ruled Long", big, true, 5L);
        expectRead("an unruled Integer", small, true, 6);
        expectRead("an untyped present null", none, true, null);
        expectCalls("the type rule under an untyped parent", cast.calls(), 1);
        childOfCastParentReadsInput(factory);
    }

    private static void childOfCastParentReadsInput(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking child = asking("p.b");
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("p"), data(fresh("b"), fresh("1"))),
                rules(fresh(ASKER), child, fresh("p"),
                        new ValidatorRules.Marking(data("b", 9), false)));
        Verify.isTrue(!validator.fails(), "a run that asks under a cast parent failed");
        expectRead("a child of a cast parent, read from the input", child, true, "1");
    }

    private static void missingAndFailedHaveNoValue(Supplier<? extends Factory> factory) {
        missingOrFailed(factory);
        nullAndEmptyCastsHaveValues(factory);
    }

    private static void missingOrFailed(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking missing = asking("gone");
        ValidatorStopRules.Asking first = asking(OTHER_FIELD);
        ValidatorStopRules.Asking second = asking(OTHER_FIELD);
        ValidatorRules.Casting missingCast = new ValidatorRules.Casting();
        ValidatorRules.Casting badCast = new ValidatorRules.Casting();
        ValidatorFieldRules.Reading input =
                new ValidatorFieldRules.Reading(false, OTHER_FIELD, "gone");
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(BAD_INPUT)),
                rules(fresh(ASKER), missing, first, second, input, fresh("gone"), missingCast,
                        fresh(OTHER_FIELD), badCast));
        expectErrorFields(validator, "a failed cast beside a missing field", OTHER_FIELD);
        expectCalls("a type rule that failed and was asked twice", badCast.calls(), 1);
        expectCalls("the type rule of a missing field", missingCast.calls(), 0);
        expectRead("a missing field", missing, false, null);
        expectRead("a failed cast", first, false, null);
        expectRead("a failed cast asked again", second, false, null);
        Verify.isTrue(list(true, BAD_INPUT, false, null).equals(input.answers()),
                "has and get did not tell a failed cast from a missing field");
    }

    private static void nullAndEmptyCastsHaveValues(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking ghost = asking("ghost");
        ValidatorStopRules.Asking text = asking("e");
        ValidatorStopRules.Asking zero = asking("z");
        ValidatorStopRules.Asking flag = asking("f");
        ValidatorStopRules.Asking empty = asking("l");
        ValidatorStopRules.Asking first = asking("n");
        ValidatorStopRules.Asking second = asking("n");
        ValidatorRules.Marking ghostCast = new ValidatorRules.Marking(MARKER, true);
        ValidatorRules.Casting nullCast = ValidatorRules.Casting.nullable();
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("e"), fresh("in"), fresh("z"),
                        fresh("in"), fresh("f"), fresh("in"), fresh("l"), fresh("in"),
                        fresh("n"), fresh(DIGITS)),
                rules(fresh(ASKER), ghost, text, zero, flag, empty, first, second,
                        fresh("ghost"), ghostCast,
                        fresh("e"), new ValidatorRules.Marking("", false),
                        fresh("z"), new ValidatorRules.Marking(0, false),
                        fresh("f"), new ValidatorRules.Marking(Boolean.FALSE, false),
                        fresh("l"), new ValidatorRules.Marking(list(), false),
                        fresh("n"), nullCast));
        Map<String, Object> validated = validator.validated();
        expectCalls("a type rule with a null cast asked twice", nullCast.calls(), 1);
        expectCalls("an implicit type rule on a missing field", ghostCast.calls(), 1);
        expectRead("a missing field with an implicit type rule", ghost, false, null);
        expectRead("a cast to an empty text", text, true, "");
        expectRead("a cast to zero", zero, true, 0);
        expectRead("a cast to false", flag, true, false);
        expectRead("a cast to an empty list", empty, true, list());
        expectRead("a cast to null", first, true, null);
        expectRead("a cast to null asked again", second, true, null);
        Verify.isTrue(data(ASKER, PLAIN_INPUT, "e", "", "z", 0, "f", false, "l", list(),
                        "n", null).equals(validated),
                "validated() does not hold the null and empty casts without the missing field");
    }

    private static void allowsNullIsNotCast(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking before = asking("n");
        ValidatorStopRules.Asking after = asking("n");
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("n"), null),
                rules(fresh(ASKER), before, fresh("n"), ValidatorStopRules.Declaring.nullable(),
                        cast));
        validator.after(after);
        Map<String, Object> validated = validator.validated();
        expectCalls("the type rule on an allowed null", cast.calls(), 0);
        expectRead("an allowed null asked before its turn", before, true, null);
        expectRead("an allowed null asked after the run of the fields", after, true, null);
        Verify.isTrue(data(ASKER, PLAIN_INPUT, "n", null).equals(validated),
                "validated() does not keep an allowed null");
    }

    private static void lastListDecides(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking first = asking("items.0");
        ValidatorStopRules.Asking second = asking("items.1");
        ValidatorRules.Casting each = new ValidatorRules.Casting();
        ValidatorRules.Marking one = new ValidatorRules.Marking(MARKER, false);
        ValidatorRules.Marking added = new ValidatorRules.Marking(LATE, false);
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("items"),
                        list(fresh("1"), fresh("2"))),
                rules(fresh(ASKER), first, second, fresh("items.*"), each, fresh("items.0"), one));
        addAlways(validator, "items.1", added);
        Verify.isTrue(!validator.fails(), "a run with two typed lists on a path failed");
        expectRead("a path with a later typed list", first, true, MARKER);
        expectRead("a path with a typed list added by sometimes", second, true, LATE);
        expectCalls("the type rule of the earlier list", each.calls(), 2);
        expectCalls("the type rule of the later list", one.calls(), 1);
        expectCalls("the type rule added by sometimes", added.calls(), 1);
    }

    private static void errorsRecordedAtFieldTurn(Supplier<? extends Factory> factory) {
        errorsKeepTheFieldOrder(factory);
        heldErrorsStopNothingEarly(factory);
        replayedErrorsStopTheirPath(factory);
        heldErrorsOfSkippedPathDropped(factory);
    }

    private static void errorsKeepTheFieldOrder(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking asking = asking(CAST_FIELD);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(LATER_FIELD), fresh(PLAIN_INPUT),
                        fresh(CAST_FIELD), fresh(BAD_INPUT)),
                rules(fresh(FIELD), asking, fresh(LATER_FIELD), failing(),
                        fresh(CAST_FIELD), cast));
        expectErrorFields(validator, "a cast asked for before an earlier failure", LATER_FIELD,
                CAST_FIELD);
        expectCalls("the type rule asked for before its turn", cast.calls(), 1);
        expectRead("a failed cast", asking, false, null);
        List<String> recorded = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            recorded.add(error.field() + ":" + error.rule().ruleName());
        }
        Verify.isTrue(Arrays.asList(LATER_FIELD + ":" + FAILING_NAME,
                        CAST_FIELD + ":" + ValidatorRules.CAST_NAME).equals(recorded),
                "the error of a cast made on demand is not recorded once under the type rule at"
                        + " the field's turn");
    }

    private static void heldErrorsStopNothingEarly(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking asking = asking(CAST_FIELD);
        ValidatorRules.Counting beside = new ValidatorRules.Counting();
        ValidatorRules.Counting between = new ValidatorRules.Counting();
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(LATER_FIELD), fresh(PLAIN_INPUT),
                        fresh(CAST_FIELD), fresh(BAD_INPUT)),
                rules(fresh(FIELD), ValidatorStopRules.Declaring.bail(), asking, beside,
                        fresh(LATER_FIELD), between,
                        fresh(CAST_FIELD), new ValidatorRules.Casting()));
        validator.stopOnFirstFailure();
        expectErrorFields(validator, "a held cast error with the run stop", CAST_FIELD);
        expectCalls("the rule beside the asking rule", beside.calls(), 1);
        expectCalls("the list before the turn of the failed field", between.calls(), 1);
        expectRead("a failed cast", asking, false, null);
    }

    private static void replayedErrorsStopTheirPath(Supplier<? extends Factory> factory) {
        for (boolean stopsRun : new boolean[] {false, true}) {
            ValidatorStopRules.Asking asking = asking(CAST_FIELD);
            ValidatorRules.Counting skipped = new ValidatorRules.Counting();
            ValidatorRules.Counting next = new ValidatorRules.Counting();
            Validator validator = make(factory,
                    data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(CAST_FIELD), fresh(BAD_INPUT),
                            fresh(LATER_FIELD), fresh(PLAIN_INPUT)),
                    rules(fresh(FIELD), asking,
                            fresh(CAST_FIELD), ValidatorStopRules.Declaring.bail(),
                            new ValidatorRules.Casting(),
                            fresh(LATER_FIELD), next));
            addAlways(validator, CAST_FIELD, skipped);
            if (stopsRun) {
                validator.stopOnFirstFailure();
            }
            expectErrorFields(validator, "a replayed cast error", CAST_FIELD);
            expectCalls("the later list of the failed path", skipped.calls(), 0);
            expectCalls("the field after the failed cast", next.calls(), stopsRun ? 0 : 1);
            expectRead("a failed cast", asking, false, null);
        }
    }

    private static void heldErrorsOfSkippedPathDropped(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking before = asking(OTHER_FIELD);
        ValidatorStopRules.Asking after = asking(OTHER_FIELD);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(BAD_INPUT)),
                rules(fresh(FIELD), before, fresh(OTHER_FIELD), cast, failing().implicitly()));
        validator.after(after);
        expectErrorFields(validator, "a cast on demand of a skipped path", OTHER_FIELD);
        expectCalls("the type rule of a skipped path", cast.calls(), 1);
        expectRead("a failed cast of a skipped path", before, false, null);
        expectRead("a failed cast asked by an after rule", after, false, null);
        List<ValidationError> errors = validator.errors().all();
        Verify.isTrue(errors.size() == 1
                        && FAILING_NAME.equals(errors.get(0).rule().ruleName()),
                "the error of a cast whose turn never came was recorded");
    }

    private static void errorsDiscardedWhenRunStops(Supplier<? extends Factory> factory) {
        ValidatorStopRules.Asking asking = asking(OTHER_FIELD);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(BAD_INPUT)),
                rules(fresh(FIELD), asking, failing(), fresh(OTHER_FIELD), cast));
        validator.stopOnFirstFailure();
        expectErrorFields(validator, "a cast whose turn the run stop prevents", FIELD);
        expectCalls("the type rule asked for before the run stopped", cast.calls(), 1);
        expectRead("a failed cast", asking, false, null);
        Verify.isTrue(validator.errors().all().size() == 1,
                "a run stop did not discard the held cast error");
        Verify.isTrue(list(FIELD).equals(new ArrayList<>(validator.failed().keySet())),
                "failed() holds a cast whose turn never came");
        Verify.isTrue(list(FIELD).equals(new ArrayList<>(validator.getMessageBag().keys())),
                "the message bag holds a cast whose turn never came");
    }

    private static void castThrowEndsRun(Supplier<? extends Factory> factory) {
        endsWithTheThrowUnderStar(factory, ValidatorRules.Throwing.fault());
        endsWithTheThrowUnderStar(factory, ValidatorRules.Throwing.error());
        for (boolean isMissing : new boolean[] {false, true}) {
            for (boolean throwsAfter : new boolean[] {true, false}) {
                endsWithTheCastThrow(
                        factory, ValidatorRules.Throwing.fault(), throwsAfter, isMissing);
                endsWithTheCastThrow(
                        factory, ValidatorRules.Throwing.error(), throwsAfter, isMissing);
            }
        }
    }

    private static void endsWithTheThrowUnderStar(Supplier<? extends Factory> factory,
            ValidatorRules.Throwing thrower) {
        ValidatorCastRules.Swallowing swallowing =
                new ValidatorCastRules.Swallowing("prices.*", "prices.*", false).implicitly();
        Validator validator = make(factory,
                data(fresh("items"), list(fresh("x")), fresh("prices"), list(fresh(DIGITS))),
                rules(fresh("items.*"), swallowing,
                        fresh("prices.*"), new ValidatorCastRules.ThrowingCast(thrower)));
        for (ResultCall call : ResultCall.values()) {
            Verify.expectSame(thrower.thrown(), () -> call.call(validator));
        }
        expectCalls("the type rule that threw under a star", thrower.calls(), 1);
        Verify.isTrue(swallowing.refused() == 3,
                "hasCast and getCast did not all throw after a cast under a star threw");
    }

    private static void endsWithTheCastThrow(Supplier<? extends Factory> factory,
            ValidatorRules.Throwing thrower, boolean throwsAfter, boolean isMissing) {
        ValidatorCastRules.Swallowing asking =
                new ValidatorCastRules.Swallowing(fresh(OTHER_FIELD), fresh(LATER_FIELD),
                        throwsAfter);
        ValidatorCastRules.Swallowing swallowing = isMissing ? asking.implicitly() : asking;
        // Only an implicit rule runs behind the asking one when its field is missing.
        ValidatorRules.Counting next = new ValidatorRules.Counting(isMissing, null);
        ValidatorRules.Counting after = new ValidatorRules.Counting();
        ValidatorRules.Casting later = new ValidatorRules.Casting();
        Map<String, Object> input =
                data(fresh(OTHER_FIELD), fresh(PLAIN_INPUT), fresh(LATER_FIELD), fresh(DIGITS));
        if (!isMissing) {
            input.put(fresh(FIELD), fresh(PLAIN_INPUT));
        }
        Validator validator = make(factory, input,
                rules(fresh(FIELD), swallowing, next,
                        fresh(OTHER_FIELD), new ValidatorCastRules.ThrowingCast(thrower),
                        fresh(LATER_FIELD), later));
        validator.after(after);
        for (ResultCall call : ResultCall.values()) {
            Verify.expectSame(thrower.thrown(), () -> call.call(validator));
        }
        expectCalls("the type rule that threw", thrower.calls(), 1);
        Verify.isTrue(swallowing.refused() == 3,
                "hasCast and getCast did not all throw to the asking rule after the cast threw");
        expectCalls("the type rule asked for after another one threw", later.calls(), 0);
        expectCalls("the rule behind the asking rule", next.calls(), 0);
        expectCalls("the after rule of a run a cast ended", after.calls(), 0);
    }

    private static void valuesAreReadOnly(Supplier<? extends Factory> factory) {
        List<Object> inner = list("one", null);
        Map<String, Object> keptMap = data("inner", inner, "none", null);
        Map<String, Object> nested = data("k", "v");
        List<Object> keptList = list(nested, null);
        ValidatorStopRules.Asking castMap = asking("m");
        ValidatorStopRules.Asking castList = asking("l");
        ValidatorStopRules.Asking rawMap = asking("rm");
        ValidatorStopRules.Asking rawList = asking("rl");
        Validator validator = make(factory,
                data(fresh(ASKER), fresh(PLAIN_INPUT), fresh("m"), fresh("in"), fresh("l"),
                        fresh("in"), fresh("rm"), data("inner", list("raw", null), "none", null),
                        fresh("rl"), list(data("k", "raw"), null)),
                rules(fresh(ASKER), castMap, castList, rawMap, rawList,
                        fresh("m"), new ValidatorRules.Marking(keptMap, false),
                        fresh("l"), new ValidatorRules.Marking(keptList, false)));
        Verify.isTrue(!validator.fails(), "a run that asks for maps and lists failed");
        probe("a cast map", castMap, data("inner", list("one", null), "none", null));
        probe("a cast list", castList, list(data("k", "v"), null));
        probe("an input map", rawMap, data("inner", list("raw", null), "none", null));
        probe("an input list", rawList, list(data("k", "raw"), null));

        inner.add(LATE);
        keptMap.put(LATE, LATE);
        nested.put(LATE, LATE);
        keptList.add(LATE);
        expectRead("a cast map changed by its type rule later", castMap, true,
                data("inner", list("one", null), "none", null));
        expectRead("a cast list changed by its type rule later", castList, true,
                list(data("k", "v"), null));
    }

    private static void probe(String what, ValidatorStopRules.Asking asking, Object expected) {
        expectRead(what, asking, true, expected);
        ReadOnlyProbe.assertReadOnly(asking.found().get(1), what);
    }

    private static void typeRuleGetsNoView(Supplier<? extends Factory> factory) {
        ValidatorCastRules.AwareCast aware = new ValidatorCastRules.AwareCast(MARKER);
        ValidatorStopRules.Asking before = asking(OTHER_FIELD);
        ValidatorStopRules.Asking after = asking(OTHER_FIELD);
        Validator validator = make(factory,
                data(fresh(FIELD), fresh(PLAIN_INPUT), fresh(OTHER_FIELD), fresh(PLAIN_INPUT)),
                rules(fresh(FIELD), before, fresh(OTHER_FIELD), aware));
        validator.after(after);
        Verify.isTrue(!validator.fails(), "a run with a field-aware type rule failed");
        expectCalls("the field-aware type rule asked for before its turn", aware.calls(), 1);
        Verify.isTrue(aware.views() == 0, "a type rule was called through a method with a view");
        expectRead("a field rule asking a field-aware type rule", before, true, MARKER);
        expectRead("an after rule asking a field-aware type rule", after, true, MARKER);
    }

    private static ValidatorStopRules.Asking asking(String path) {
        return new ValidatorStopRules.Asking(fresh(path));
    }

    private static ValidatorRules.Failing failing() {
        return new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT));
    }
}

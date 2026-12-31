// --- about start ---
// desc: The checks of the order, the read-only form and the value safety of the results a
// validator hands back.
// outline: ValidatorResultChecks, of, validatedAndFailed, errorsAndFieldResults, exceptionErrors,
// errorTexts, fullTraceAndFieldPath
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
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.MARKER;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitTrace;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.testing.validation.ValidatorRules.Counting;
import org.aristonis.diwan.contracts.testing.validation.ValidatorRules.Failing;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * The checks of the order and the read-only form of the results a validator hands back: the
 * fields of the errors, of the failed rules and of the message bag follow the order in which the
 * fields failed, the failed rules are the very rule objects that failed, and the results reject
 * every change and do not follow the data or rules the caller changes later. No text of a result
 * or of a failure prints an input value.
 *
 * <p>Check names have the shape {@code validator.order.<rule>},
 * {@code validator.readOnly.<rule>} or {@code validator.leak.<rule>} and never change once
 * shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorResultChecks {

    private static final String FIELD_A = "a";
    private static final String FIELD_B = "b";
    private static final String FIELD_C = "c";
    private static final String RULE_NAME = "kit_fail";
    private static final String ORDER_TEXT = "the kit rule failed for an order check";
    private static final String OTHER_RULE_NAME = "kit_other";
    private static final int TWO_RULES = 2;
    private static final int THREE_ERRORS = 3;
    private static final String NEWLINE_PATH = "us\ner";
    private static final int FRAGMENT_LENGTH = 8;
    private static final int NUMBER_VALUE = 987654321;

    private ValidatorResultChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.order.errorsFailedBagInRecordedOrder",
                () -> errorsFailedBagInRecordedOrder(factory)));
        checks.add(new ContractCheck("validator.order.failedIdentityAndTwoFields",
                () -> failedIdentityAndTwoFields(factory)));
        checks.add(new ContractCheck("validator.order.failedUsesIdentityNotEquals",
                () -> failedUsesIdentityNotEquals(factory)));
        checks.add(new ContractCheck("validator.readOnly.validatedAndFailed",
                () -> validatedAndFailed(factory)));
        checks.add(new ContractCheck("validator.readOnly.errorsAndFieldResults",
                () -> errorsAndFieldResults(factory)));
        checks.add(new ContractCheck("validator.readOnly.exceptionErrors",
                () -> exceptionErrors(factory)));
        checks.add(new ContractCheck("validator.leak.errorTexts",
                () -> errorTexts(factory)));
        checks.add(new ContractCheck("validator.leak.fullTraceAndFieldPath",
                () -> fullTraceAndFieldPath(factory)));
        return checks;
    }

    private static void errorsFailedBagInRecordedOrder(Supplier<? extends Factory> factory) {
        Validator validator = make(factory,
                data(fresh(FIELD_C), 1, fresh(FIELD_A), 1, fresh(FIELD_B), 1),
                rules(fresh(FIELD_C), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)),
                        fresh(FIELD_A), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)),
                        fresh(FIELD_B), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT))));
        List<String> expected = new ArrayList<>();
        expected.add(FIELD_C);
        expected.add(FIELD_A);
        expected.add(FIELD_B);
        Verify.isTrue(validator.fails(), "three failing rules left fails() false");
        Verify.isTrue(expected.equals(new ArrayList<>(validator.errors().fields())),
                "errors().fields() is not in the order the fields failed");
        Verify.isTrue(expected.equals(new ArrayList<>(validator.failed().keySet())),
                "failed().keySet() is not in the order the fields failed");
        MessageBag bag = validator.getMessageBag();
        Verify.isTrue(bag != null, "getMessageBag() returned null for a failing validator");
        Verify.isTrue(expected.equals(new ArrayList<>(bag.keys())),
                "the keys of the message bag are not in the order the fields failed");
        interleavedFieldsKeepFirstFailureOrder(factory);
    }

    private static void interleavedFieldsKeepFirstFailureOrder(
            Supplier<? extends Factory> factory) {
        Validator validator = make(factory,
                data(fresh(FIELD_A), 1, fresh(FIELD_B), 1),
                rules(fresh(FIELD_A), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)),
                        fresh(FIELD_B), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)),
                        fresh(FIELD_A),
                        new Failing(fresh(OTHER_RULE_NAME), fresh(ORDER_TEXT))));
        List<String> expected = new ArrayList<>();
        expected.add(FIELD_A);
        expected.add(FIELD_B);
        Verify.isTrue(expected.equals(new ArrayList<>(validator.errors().fields())),
                "errors().fields() is not in first-failure order when a field fails twice");
        Verify.isTrue(expected.equals(new ArrayList<>(validator.failed().keySet())),
                "failed().keySet() is not in first-failure order when a field fails twice");
        MessageBag bag = validator.getMessageBag();
        Verify.isTrue(bag != null, "getMessageBag() returned null for a failing validator");
        Verify.isTrue(expected.equals(new ArrayList<>(bag.keys())),
                "the keys of the message bag are not in first-failure order when a field "
                        + "fails twice");
    }

    private static void failedIdentityAndTwoFields(Supplier<? extends Factory> factory) {
        Failing shared = new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT));
        Validator validator = make(factory, data(fresh(FIELD_A), 1, fresh(FIELD_B), 1),
                rules(fresh(FIELD_A), shared, fresh(FIELD_B), shared));
        Map<String, List<ValidationRule>> failed = validator.failed();
        List<ValidationRule> underA = failed.get(fresh(FIELD_A));
        List<ValidationRule> underB = failed.get(fresh(FIELD_B));
        Verify.isTrue(underA != null && underA.size() == 1,
                "failed() holds no single rule under the first field of a shared rule");
        Verify.isTrue(underB != null && underB.size() == 1,
                "failed() holds no single rule under the second field of a shared rule");
        Verify.isTrue(underA.get(0) == shared,
                "failed() does not hold the rule object itself under the first field");
        Verify.isTrue(underB.get(0) == shared,
                "failed() does not hold the rule object itself under the second field");
    }

    private static void failedUsesIdentityNotEquals(Supplier<? extends Factory> factory) {
        Failing first = new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT));
        Failing second = new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT));
        Verify.isTrue(first != second && first.equals(second),
                "the kit built two rules that are not distinct and equal");
        Validator validator = make(factory, data(fresh(FIELD_A), 1),
                rules(fresh(FIELD_A), first, second));
        List<ValidationRule> under = validator.failed().get(fresh(FIELD_A));
        Verify.isTrue(under != null && under.size() == TWO_RULES,
                "failed() collapsed two equal rule objects of one field into "
                        + (under == null ? "no entry" : under.size() + " entry"));
        Verify.isTrue(under.get(0) == first,
                "failed() does not hold the first rule object itself");
        Verify.isTrue(under.get(1) == second,
                "failed() does not hold the second rule object itself");
    }

    private static Map<String, Object> nested() {
        return data(fresh("x"), list(1, data(fresh("y"), list(2, 3))),
                fresh("z"), data(fresh("k"), 1));
    }

    private static void validatedAndFailed(Supplier<? extends Factory> factory) {
        List<Object> inner = list(1);
        Map<String, Object> source = data(fresh("x"), inner, fresh("z"), nested());
        Validator passing = make(factory, data(fresh(FIELD_A), source),
                rules(fresh(FIELD_A), new Counting()));
        Verify.isTrue(!passing.fails(), "a rule that never fails left fails() true");
        Map<String, Object> validated = passing.validated();
        ReadOnlyProbe.assertReadOnly(validated, "validated()");
        inner.add(9);
        source.put(fresh("w"), 1);
        ValidatorEquality.assertSame(data(fresh(FIELD_A),
                data(fresh("x"), list(1), fresh("z"), nested())), validated,
                "validated() after the caller changed its data");

        Failing failing = new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT));
        Map<String, List<ValidationRule>> ruleMap = rules(fresh(FIELD_A), failing);
        Validator failingValidator = make(factory, data(fresh(FIELD_A), nested()), ruleMap);
        Map<String, List<ValidationRule>> failed = failingValidator.failed();
        ReadOnlyProbe.assertReadOnly(failed, "failed()");
        ruleMap.get(fresh(FIELD_A)).add(new Failing(fresh(OTHER_RULE_NAME), fresh(ORDER_TEXT)));
        ruleMap.put(fresh(FIELD_B), new ArrayList<>());
        Map<String, List<ValidationRule>> expected = new LinkedHashMap<>();
        List<ValidationRule> expectedUnderA = new ArrayList<>();
        expectedUnderA.add(failing);
        expected.put(FIELD_A, expectedUnderA);
        ValidatorEquality.assertSame(expected, failed,
                "failed() after the caller changed its rules");
    }

    private static Map<String, Object> errorShape(ValidationErrors errors) {
        List<String> messages = new ArrayList<>();
        for (ValidationError error : errors.all()) {
            messages.add(error.field() + "|" + error.message());
        }
        return data("fields", new ArrayList<>(errors.fields()), "messages", messages,
                "rules", new ArrayList<>(errors.field(FIELD_A).rules()));
    }

    private static void probeErrors(ValidationErrors errors, String what) {
        ReadOnlyProbe.assertReadOnly(errors.all(), what + ".all()");
        ReadOnlyProbe.assertReadOnly(errors.fields(), what + ".fields()");
        ReadOnlyProbe.assertReadOnly(errors.toMap(), what + ".toMap()");
        ReadOnlyProbe.assertReadOnly(errors.field(fresh(FIELD_A)).all(),
                what + ".field(x).all()");
        ReadOnlyProbe.assertReadOnly(errors.field(fresh(FIELD_A)).rules(),
                what + ".field(x).rules()");
    }

    private static Map<String, List<ValidationRule>> threeFailures() {
        return rules(fresh(FIELD_A), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)),
                fresh(FIELD_A), new Failing(fresh(OTHER_RULE_NAME), fresh(ORDER_TEXT)),
                fresh(FIELD_B), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT)));
    }

    private static void errorsAndFieldResults(Supplier<? extends Factory> factory) {
        Map<String, List<ValidationRule>> ruleMap = threeFailures();
        Map<String, Object> input = data(fresh(FIELD_A), 1, fresh(FIELD_B), 1);
        Validator validator = make(factory, input, ruleMap);
        ValidationErrors errors = validator.errors();
        Verify.isTrue(errors.count() == THREE_ERRORS,
                "three failing rules did not leave three errors");
        Map<String, Object> before = errorShape(errors);
        probeErrors(errors, "errors()");
        ruleMap.get(fresh(FIELD_A)).add(new Failing(fresh("kit_late"), fresh(ORDER_TEXT)));
        ruleMap.put(fresh(FIELD_C), new ArrayList<>());
        input.put(fresh(FIELD_C), 1);
        ValidatorEquality.assertSame(before, errorShape(validator.errors()),
                "errors() after the caller changed its data and rules");
    }

    private static void exceptionErrors(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(FIELD_A), 1, fresh(FIELD_B), 1),
                threeFailures());
        DiwanContractsValidationFailedException error =
                Verify.expectCoded(DiwanContractsValidationFailedException.class,
                        DiwanContractsErrorCode.VALIDATION_FAILED, validator::validate);
        probeErrors(error.errors(), "exception errors()");
        ReadOnlyProbe.assertReadOnly(error.context(), "exception context()");
    }

    private static List<String> probes() {
        List<String> probes = new ArrayList<>();
        probes.add(MARKER);
        probes.add(fresh(MARKER.substring(0, FRAGMENT_LENGTH)));
        probes.add(String.valueOf(NUMBER_VALUE));
        return probes;
    }

    private static List<Object> leakValues() {
        Map<String, Object> inner = data(fresh("deep"), fresh(MARKER));
        List<Object> values = new ArrayList<>();
        values.add(fresh(MARKER));
        values.add(NUMBER_VALUE);
        values.add(data(fresh("inner"), inner));
        return values;
    }

    private static void assertFree(String what, Object text) {
        if (text == null) {
            return;
        }
        String printed = String.valueOf(text);
        for (String probe : probes()) {
            if (printed.contains(probe)) {
                Verify.fail(what + " prints an input value");
            }
        }
    }

    private static void assertTraceFree(String what, Throwable failure) {
        for (String probe : probes()) {
            KitTrace.markerFree(what, failure, probe);
        }
    }

    private static void assertErrorsFree(ValidationErrors errors, String what) {
        assertFree(what + " toString()", errors);
        assertFree(what + " field() toString()", errors.field(fresh(FIELD_A)));
        for (ValidationError error : errors.all()) {
            assertFree(what + " error message()", error.message());
            assertFree(what + " error toString()", error);
        }
    }

    private static Validator leakValidator(
            Supplier<? extends Factory> factory, String path, Object value) {
        return make(factory, data(fresh(path), value),
                rules(fresh(path), new Failing(fresh(RULE_NAME), fresh(ORDER_TEXT))));
    }

    private static void errorTexts(Supplier<? extends Factory> factory) {
        for (Object value : leakValues()) {
            Validator validator = leakValidator(factory, FIELD_A, value);
            Verify.isTrue(validator.fails(), "a failing rule left fails() false");
            assertErrorsFree(validator.errors(), "errors()");
            MessageBag bag = validator.getMessageBag();
            Verify.isTrue(bag != null, "getMessageBag() returned null for a failing validator");
            for (String text : bag.all()) {
                assertFree("a message of the bag", text);
            }
            assertFree("the message bag toString()", bag);
        }
    }

    private static void fullTraceAndFieldPath(Supplier<? extends Factory> factory) {
        for (Object value : leakValues()) {
            Validator validator = leakValidator(factory, NEWLINE_PATH, value);
            assertErrorsFree(validator.errors(), "errors() with a newline in the path");
            DiwanContractsValidationFailedException error =
                    Verify.expectCoded(DiwanContractsValidationFailedException.class,
                            DiwanContractsErrorCode.VALIDATION_FAILED, validator::validate);
            assertErrorsFree(error.errors(), "exception errors()");
            assertFree("the exception message", error.getMessage());
            assertFree("the exception toString()", error);
            for (Object context : error.context().values()) {
                assertFree("a context value of the exception", context);
            }
            assertTraceFree("the exception trace", error);
        }
        throwingRuleTrace(factory);
    }

    private static void throwingRuleTrace(Supplier<? extends Factory> factory) {
        for (Object value : leakValues()) {
            for (boolean isError : new boolean[] {false, true}) {
                ValidatorRules.Throwing thrower = isError
                        ? ValidatorRules.Throwing.error() : ValidatorRules.Throwing.fault();
                Validator validator = make(factory, data(fresh(FIELD_A), value),
                        rules(fresh(FIELD_A), thrower));
                Throwable thrown = Verify.thrownBy(validator::validate);
                Verify.isTrue(
                        thrown != null, "the result call did not throw the rule's throwable");
                assertFree("the rethrown message", thrown.getMessage());
                assertFree("the rethrown toString()", thrown);
                assertTraceFree("the rethrown trace", thrown);
            }
        }
    }
}

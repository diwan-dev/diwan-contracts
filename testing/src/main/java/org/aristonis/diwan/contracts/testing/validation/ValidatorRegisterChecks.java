// --- about start ---
// desc: The checks of rules added to a validator's run list after make: sometimes and after.
// outline: ValidatorRegisterChecks, of, Overload, ViewProbe
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;

/**
 * The checks of rules added to a validator after {@code make}: the {@code sometimes} calls, both
 * overloads, in the order they are stored, with the condition called at the call on a read-only
 * view, with the caller's lists copied, and refused once the run has happened; and the
 * {@code after} rules, run once after the field rules, given an empty attribute and a read-only
 * view of the input, with their errors filed under the rule's own name.
 *
 * <p>Check names have the shape {@code validator.sometimes.<rule>} or
 * {@code validator.after.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorRegisterChecks {

    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "b";
    private static final String FAIL_TEXT = "the kit rule failed";
    private static final String FAILING_NAME = "kit_fail";

    private ValidatorRegisterChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.sometimes.trueAddsFalseSkips",
                () -> trueAddsFalseSkips(factory)));
        checks.add(new ContractCheck("validator.sometimes.addsAtEndInCallOrder",
                () -> addsAtEndInCallOrder(factory)));
        checks.add(new ContractCheck("validator.sometimes.conditionAtCallOnReadOnlyView",
                () -> conditionAtCallOnReadOnlyView(factory)));
        checks.add(new ContractCheck("validator.sometimes.copiesListsAtCall",
                () -> copiesListsAtCall(factory)));
        checks.add(new ContractCheck("validator.sometimes.throwingConditionPropagates",
                () -> throwingConditionPropagates(factory)));
        checks.add(new ContractCheck("validator.sometimes.afterRunThrowsAlreadyRun",
                () -> afterRunThrowsAlreadyRun(factory)));
        checks.add(new ContractCheck("validator.after.runsOnceAfterFieldRulesInOrder",
                () -> afterRunsOnceAfterFieldRulesInOrder(factory)));
        checks.add(new ContractCheck("validator.after.attributeEmptyAndInputView",
                () -> afterAttributeEmptyAndInputView(factory)));
        checks.add(new ContractCheck("validator.after.errorsCarryRuleNameAndAttribute",
                () -> afterErrorsCarryRuleNameAndAttribute(factory)));
        return checks;
    }

    private static void trueAddsFalseSkips(Supplier<? extends Factory> factory) {
        for (Overload overload : Overload.values()) {
            ValidatorRules.Counting added = new ValidatorRules.Counting();
            ValidatorRules.Counting skipped = new ValidatorRules.Counting();
            Validator validator = make(factory, inputData(), rules());
            overload.call(validator, names(fresh(FIELD)), list(added), condition -> true);
            overload.call(validator, names(fresh(OTHER_FIELD)), list(skipped),
                    condition -> false);
            validator.fails();
            Verify.isTrue(added.calls() == 1,
                    overload.label() + ": the rule of a true condition ran " + added.calls()
                            + " times, expected once");
            Verify.isTrue(added.attributes().equals(names(FIELD)),
                    overload.label() + ": the rule of a true condition ran for another attribute");
            Verify.isTrue(skipped.calls() == 0,
                    overload.label() + ": the rule of a false condition ran " + skipped.calls()
                            + " times, expected none");
        }
    }

    private static void addsAtEndInCallOrder(Supplier<? extends Factory> factory) {
        for (Overload overload : Overload.values()) {
            List<String> log = new ArrayList<>();
            ValidatorRules.Counting made = new ValidatorRules.Counting(false, log);
            ValidatorRules.Counting first = new ValidatorRules.Counting(false, log);
            ValidatorRules.Counting second = new ValidatorRules.Counting(false, log);
            Validator validator = make(factory, inputData(), rules(fresh(FIELD), made));
            overload.call(validator, names(fresh(OTHER_FIELD)), list(first), condition -> true);
            overload.call(validator, names(fresh(FIELD)), list(second), condition -> true);
            validator.fails();
            List<String> expected = names("kit_count:" + FIELD, "kit_count:" + OTHER_FIELD,
                    "kit_count:" + FIELD);
            Verify.isTrue(expected.equals(log),
                    overload.label() + ": the rules did not run in the order made rules first,"
                            + " then each sometimes call in call order; ran " + log.size()
                            + " rules");
        }
    }

    private static void conditionAtCallOnReadOnlyView(Supplier<? extends Factory> factory) {
        for (Overload overload : Overload.values()) {
            boolean isCollection = overload == Overload.COLLECTION;
            int expectedRuns = isCollection ? 2 : 1;
            ViewProbe probe = new ViewProbe();
            ValidatorRules.Counting added = new ValidatorRules.Counting();
            Validator validator = make(factory, inputData(), rules());
            List<String> attributes = isCollection
                    ? names(fresh(FIELD), fresh(OTHER_FIELD)) : names(fresh(FIELD));
            overload.call(validator, attributes, list(added), probe);
            Verify.isTrue(probe.calls == 1,
                    overload.label() + ": the condition ran " + probe.calls
                            + " times right after the sometimes call, expected once");
            validator.fails();
            Verify.isTrue(added.calls() == expectedRuns,
                    overload.label() + ": the rule ran " + added.calls() + " times, expected "
                            + expectedRuns + " (once per attribute)");
            Verify.isTrue(probe.calls == 1,
                    overload.label() + ": the condition ran " + probe.calls
                            + " times after the run, expected once");
            Verify.noProblems(probe.problems);
        }
    }

    private static void copiesListsAtCall(Supplier<? extends Factory> factory) {
        for (Overload overload : Overload.values()) {
            ValidatorRules.Counting original = new ValidatorRules.Counting();
            List<ValidationRule> callerRules = list(original);
            List<String> callerAttributes = names(fresh(FIELD));
            Validator validator = make(factory, inputData(), rules());
            overload.call(validator, callerAttributes, callerRules, condition -> true);
            callerRules.add(new ValidatorRules.Failing(FAILING_NAME, fresh(FAIL_TEXT)));
            callerAttributes.clear();
            boolean fails = validator.fails();
            Verify.isTrue(original.calls() == 1,
                    overload.label() + ": the stored rule ran " + original.calls()
                            + " times after the caller changed its lists, expected once");
            Verify.isTrue(!fails && validator.errors().isEmpty(),
                    overload.label() + ": a rule the caller added after the call took part in"
                            + " the run");
        }
    }

    private static void throwingConditionPropagates(Supplier<? extends Factory> factory) {
        for (Overload overload : Overload.values()) {
            ValidatorRules.KitFault fault = new ValidatorRules.KitFault();
            ValidatorRules.Counting stored = new ValidatorRules.Counting();
            ValidatorRules.Counting field = new ValidatorRules.Counting();
            Validator validator = make(factory, inputData(), rules(fresh(FIELD), field));
            Verify.expectSame(fault, () -> overload.call(validator, names(fresh(FIELD)),
                    list(stored), condition -> {
                        throw fault;
                    }));
            boolean fails = validator.fails();
            Verify.isTrue(field.calls() == 1 && !fails,
                    overload.label() + ": the validator did not answer normally after the"
                            + " condition threw");
            Verify.isTrue(stored.calls() == 0,
                    overload.label() + ": the rules of a throwing condition were stored and ran "
                            + stored.calls() + " times");
        }
    }

    private static void afterRunThrowsAlreadyRun(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, inputData(),
                rules(fresh(FIELD), new ValidatorRules.Counting()));
        validator.fails();
        for (Overload overload : Overload.values()) {
            Verify.expectCoded(DiwanContractsValidationAlreadyRunException.class,
                    DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                    () -> overload.call(validator, names(fresh(FIELD)),
                            list(new ValidatorRules.Counting()), condition -> true));
        }
        Verify.expectCoded(DiwanContractsValidationAlreadyRunException.class,
                DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                () -> validator.after(new ValidatorRules.Counting()));
    }

    private static void afterRunsOnceAfterFieldRulesInOrder(Supplier<? extends Factory> factory) {
        List<String> log = new ArrayList<>();
        ValidatorRules.Counting fieldA = new ValidatorRules.Counting(false, log);
        ValidatorRules.Counting fieldB = new ValidatorRules.Counting(false, log);
        ValidatorRules.Counting first = new ValidatorRules.Counting(false, log);
        ValidatorRules.Counting second = new ValidatorRules.Counting(true, log);
        Validator validator = make(factory, inputData(),
                rules(fresh(FIELD), fieldA, fresh(OTHER_FIELD), fieldB));
        validator.after(first);
        validator.after(second);
        validator.fails();
        List<String> expected = names(fieldA.ruleName() + ":" + FIELD,
                fieldB.ruleName() + ":" + OTHER_FIELD, first.ruleName() + ":",
                second.ruleName() + ":");
        Verify.isTrue(fieldA.calls() == 1 && fieldB.calls() == 1,
                "a field rule ran " + fieldA.calls() + " and " + fieldB.calls()
                        + " times, expected once each");
        Verify.isTrue(first.calls() == 1 && second.calls() == 1,
                "the after rules ran " + first.calls() + " and " + second.calls()
                        + " times, expected once each");
        Verify.isTrue(expected.equals(log),
                "the rules did not run as all field rules, then each after rule in call order;"
                        + " ran " + log.size() + " rules");
    }

    private static void afterAttributeEmptyAndInputView(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting after = new ValidatorRules.Counting();
        Validator validator = make(factory, inputData(), rules());
        validator.after(after);
        validator.fails();
        Verify.isTrue(after.calls() == 1,
                "the after rule ran " + after.calls() + " times, expected once");
        Verify.isTrue(after.attributes().equals(names("")),
                "the after rule was given an attribute other than the empty text");
        Object value = after.values().get(0);
        Verify.isTrue(value instanceof Map,
                "the after rule was not given the input as a map");
        ValidatorEquality.assertSame(inputData(), value, "the input view of an after rule");
        ReadOnlyProbe.assertReadOnly(value, "the input view of an after rule");
    }

    private static void afterErrorsCarryRuleNameAndAttribute(
            Supplier<? extends Factory> factory) {
        String ownText = fresh("own");
        String namedText = fresh("named");
        String namedField = fresh("x");
        Validator validator = make(factory, inputData(), rules());
        validator.after(new ValidatorRules.Failing(FAILING_NAME, ownText)
                .and(namedField, namedText));
        validator.fails();
        ValidationError own = firstError(validator, "");
        Verify.isTrue(FAILING_NAME.equals(own.rule().ruleName()),
                "the error under the empty attribute carries another rule name");
        Verify.isTrue(ownText.equals(own.message()),
                "the error under the empty attribute carries another text");
        ValidationError named = firstError(validator, namedField);
        Verify.isTrue(FAILING_NAME.equals(named.rule().ruleName()),
                "the error under the given attribute carries another rule name");
        Verify.isTrue(namedText.equals(named.message()),
                "the error under the given attribute carries another text");
    }

    private static ValidationError firstError(Validator validator, String attribute) {
        Optional<ValidationError> first = validator.errors().field(attribute).first();
        Verify.isTrue(first.isPresent(),
                "the after rule left no error under the expected attribute");
        return first.get();
    }

    private static Map<String, Object> inputData() {
        return data(fresh(FIELD), 1, fresh(OTHER_FIELD), 2);
    }

    private static List<String> names(String... values) {
        List<String> result = new ArrayList<>();
        for (String value : values) {
            result.add(value);
        }
        return result;
    }

    private static List<ValidationRule> list(ValidationRule... values) {
        List<ValidationRule> result = new ArrayList<>();
        for (ValidationRule value : values) {
            result.add(value);
        }
        return result;
    }

    /** The two {@code sometimes} overloads, so a check runs the same steps through each. */
    private enum Overload {

        STRING("sometimes(String)") {
            @Override
            Validator call(Validator validator, List<String> attributes,
                    List<ValidationRule> rules, Predicate<Map<String, Object>> condition) {
                return validator.sometimes(attributes.get(0), rules, condition);
            }
        },

        COLLECTION("sometimes(Collection)") {
            @Override
            Validator call(Validator validator, List<String> attributes,
                    List<ValidationRule> rules, Predicate<Map<String, Object>> condition) {
                Collection<String> collection = attributes;
                return validator.sometimes(collection, rules, condition);
            }
        };

        private final String label;

        Overload(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        abstract Validator call(Validator validator, List<String> attributes,
                List<ValidationRule> rules, Predicate<Map<String, Object>> condition);
    }

    /** A condition that counts its calls and probes the data view it is given. */
    private static final class ViewProbe implements Predicate<Map<String, Object>> {

        private final List<String> problems = new ArrayList<>();
        private int calls;

        @Override
        public boolean test(Map<String, Object> view) {
            calls++;
            if (view == null) {
                problems.add("the condition was given no data view");
                return true;
            }
            try {
                ReadOnlyProbe.assertReadOnly(view, "the condition data view");
            } catch (AssertionError notReadOnly) {
                problems.add(String.valueOf(notReadOnly.getMessage()));
            }
            return true;
        }
    }
}

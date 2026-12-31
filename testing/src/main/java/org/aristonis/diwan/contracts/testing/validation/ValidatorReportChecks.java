// --- about start ---
// desc: The checks of what a rule's reports become in the errors of a validator, with their
//   message key, parameters and rule key.
// outline: ValidatorReportChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.testing.validation.ValidatorRules.Failing;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of what a rule's reports become in the errors of a validator: a passing rule leaves
 * no error, a report lands under the rule's attribute or under the attribute it names, an error
 * holds the message key, parameters and rule key of its report, and the errors are looked up by
 * rule name, by field and by count.
 *
 * <p>Check names have the shape {@code validator.report.<rule>} or
 * {@code validator.errors.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorReportChecks {

    private static final String FIELD = "name";
    private static final String PASSING_FIELD = "a";
    private static final String GIVEN_FIELD = "x";
    private static final String REPORT_NAME = "kit_report";
    private static final String FIRST_TEXT = "the kit rule reported one";
    private static final String SECOND_TEXT = "the kit rule reported two";
    private static final String GIVEN_TEXT = "the kit rule reported under a given field";
    private static final String REQ_NAME = "kit_req";
    private static final String MAX_NAME = "kit_max";
    private static final String LOOKUP_TEXT = "the kit rule failed for a lookup";
    private static final String UNKNOWN_FIELD = "age";
    private static final String MISSING_FIELD = "m";
    private static final String PRESENT_FIELD = "n";
    private static final String NEWLINE = "\n";
    private static final String CASE_UPPER = "Name";
    private static final String CASE_LOWER = "name";
    private static final String DOTLESS_KEY = "k\u0131";
    private static final String DOTTED_KEY = "ki";
    private static final int PRESENT_VALUE = 42;
    private static final int TWO_ERRORS = 2;
    private static final int THREE_ERRORS = 3;

    private ValidatorReportChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.report.passingRuleLeavesNoError",
                () -> passingRuleLeavesNoError(factory)));
        checks.add(new ContractCheck("validator.report.failUnderRuleAttribute",
                () -> failUnderRuleAttribute(factory)));
        checks.add(new ContractCheck("validator.report.failUnderGivenAttribute",
                () -> failUnderGivenAttribute(factory)));
        // Here, so the report checks stay together in the order of the kit.
        checks.addAll(ValidatorMessageKeyChecks.of(factory));
        checks.add(new ContractCheck("validator.errors.lookupByRuleName",
                () -> lookupByRuleName(factory)));
        checks.add(new ContractCheck("validator.errors.unknownFieldIsEmpty",
                () -> unknownFieldIsEmpty(factory)));
        checks.add(new ContractCheck("validator.errors.countCountsErrorsNotFields",
                () -> countCountsErrorsNotFields(factory)));
        checks.add(new ContractCheck("validator.errors.missingInputIsNull",
                () -> missingInputIsNull(factory)));
        return checks;
    }

    private static void passingRuleLeavesNoError(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting passing = new ValidatorRules.Counting();
        Validator validator = make(factory, data(fresh(PASSING_FIELD), 1),
                rules(fresh(PASSING_FIELD), passing));
        Verify.isTrue(!validator.fails(), "a passing rule made fails() true");
        Verify.isTrue(passing.calls() == 1,
                "the passing rule ran " + passing.calls() + " times, expected once");
        Verify.isTrue(validator.errors().isEmpty(), "a passing rule left an error");
        Verify.isTrue(!validator.errors().has(fresh(PASSING_FIELD)),
                "errors reports an error for the field of a passing rule");
    }

    private static void failUnderRuleAttribute(Supplier<? extends Factory> factory) {
        Failing twice = new Failing(fresh(REPORT_NAME), fresh(FIRST_TEXT))
                .and(fresh(SECOND_TEXT));
        Validator first = make(factory, data(fresh(FIELD), 1), rules(fresh(FIELD), twice));
        List<ValidationError> reported = first.errors().field(fresh(FIELD)).all();
        Verify.isTrue(reported.size() == 2,
                "two reports under the rule's attribute gave " + reported.size()
                        + " errors, expected 2");
        Verify.isTrue(FIRST_TEXT.equals(reported.get(0).message()),
                "the first report is not the first error under the rule's attribute");
        Verify.isTrue(SECOND_TEXT.equals(reported.get(1).message()),
                "the second report is not the second error under the rule's attribute");

        Failing once = new Failing(fresh(REPORT_NAME), fresh(FIRST_TEXT));
        Validator second = make(factory, data(fresh(FIELD), 1), rules(fresh(FIELD), once));
        int onceCount = second.errors().field(fresh(FIELD)).all().size();
        Verify.isTrue(onceCount == 1,
                "one report under the rule's attribute gave " + onceCount
                        + " errors, expected 1");

        Validator third = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), new ValidatorRules.Counting()));
        int noneCount = third.errors().field(fresh(FIELD)).all().size();
        Verify.isTrue(noneCount == 0 && !third.errors().has(fresh(FIELD)),
                "a rule that reported nothing left an error under its attribute");
    }

    private static void failUnderGivenAttribute(Supplier<? extends Factory> factory) {
        Failing given = Failing.under(fresh(REPORT_NAME), fresh(GIVEN_FIELD),
                fresh(GIVEN_TEXT));
        Validator validator = make(factory, data(fresh(FIELD), 1), rules(fresh(FIELD), given));
        List<ValidationError> reported = validator.errors().field(fresh(GIVEN_FIELD)).all();
        Verify.isTrue(reported.size() == 1,
                "a report under a given attribute gave " + reported.size()
                        + " errors under it, expected 1");
        Verify.isTrue(GIVEN_TEXT.equals(reported.get(0).message()),
                "the error under the given attribute does not hold the reported text");
        Verify.isTrue(!validator.errors().has(fresh(FIELD)),
                "a report under a given attribute also landed under the rule's attribute");
    }

    private static void lookupByRuleName(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(PASSING_FIELD), 1),
                rules(fresh(PASSING_FIELD),
                        new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT)),
                        new Failing(fresh(MAX_NAME), fresh(LOOKUP_TEXT))));
        FieldErrors field = validator.errors().field(fresh(PASSING_FIELD));
        Optional<ValidationError> max = field.rule(fresh(MAX_NAME));
        Verify.isTrue(max.isPresent(), "rule(name) found no error for a rule that failed");
        Verify.isTrue(MAX_NAME.equals(max.get().rule().ruleName()),
                "rule(name) found the error of another rule");
        Verify.isTrue(field.all().size() == TWO_ERRORS
                && MAX_NAME.equals(field.all().get(1).rule().ruleName()),
                "rule(name) did not find the second of two rules of the same class");
        List<String> names = new ArrayList<>();
        names.add(REQ_NAME);
        names.add(MAX_NAME);
        Verify.isTrue(names.equals(field.rules()),
                "rules() is not the rule names of the errors in the order they failed");
        Verify.isTrue(!field.rule(Failing.class.getName()).isPresent(),
                "rule(name) found an error by the class name of the rule");
        caseAndDotlessKeysStayApart(factory);
    }

    private static void unknownFieldIsEmpty(Supplier<? extends Factory> factory) {
        Validator validator = make(factory,
                data(fresh(UNKNOWN_FIELD), 1, fresh(PASSING_FIELD), 1),
                rules(fresh(UNKNOWN_FIELD), new ValidatorRules.Counting(),
                        fresh(PASSING_FIELD),
                        new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT))));
        ValidationErrors errors = validator.errors();
        Verify.isTrue(errors.has(fresh(PASSING_FIELD)),
                "has(name) is false for a field that failed in the same run");
        FieldErrors field = errors.field(fresh(UNKNOWN_FIELD));
        Verify.isTrue(field != null, "field(name) returned null for a field that never failed");
        Verify.isTrue(field.all().isEmpty(),
                "field(name).all() is not empty for a field that never failed");
        Verify.isTrue(!errors.has(fresh(UNKNOWN_FIELD)),
                "has(name) is true for a field that never failed");
        Verify.isTrue(!field.first().isPresent(),
                "field(name).first() is present for a field that never failed");
        Verify.isTrue(!errors.toMap().containsKey(fresh(UNKNOWN_FIELD)),
                "toMap() holds a field that never failed");
        Verify.isTrue(!errors.has(fresh(UNKNOWN_FIELD + NEWLINE)),
                "has(name + newline) is true when only name failed");
        Verify.isTrue(errors.field(fresh(UNKNOWN_FIELD + NEWLINE)).all().isEmpty(),
                "field(name + newline) is not empty when only name failed");
    }

    private static void caseAndDotlessKeysStayApart(Supplier<? extends Factory> factory) {
        String upper = fresh(CASE_UPPER);
        String lower = fresh(CASE_LOWER);
        String dotless = fresh(DOTLESS_KEY);
        String dotted = fresh(DOTTED_KEY);
        Validator validator = make(factory,
                data(upper, 1, lower, 1, dotless, 1, dotted, 1),
                rules(upper, new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT)),
                        dotless, new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT))));
        ValidationErrors errors = validator.errors();
        Verify.isTrue(errors.has(upper) && !errors.has(lower),
                "has(name) mixed up two fields that differ only in case");
        Verify.isTrue(errors.field(lower).all().isEmpty(),
                "field(name) found the errors of a field that differs only in case");
        Verify.isTrue(errors.has(dotless) && !errors.has(dotted),
                "has(name) mixed up two fields that differ only in a dotless i");
        Verify.isTrue(errors.field(dotted).all().isEmpty(),
                "field(name) found the errors of a field that differs only in a dotless i");
    }

    private static void countCountsErrorsNotFields(Supplier<? extends Factory> factory) {
        Validator validator = make(factory,
                data(fresh(PASSING_FIELD), 1, fresh(GIVEN_FIELD), 1),
                rules(fresh(PASSING_FIELD),
                        new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT)),
                        new Failing(fresh(MAX_NAME), fresh(LOOKUP_TEXT)),
                        fresh(GIVEN_FIELD),
                        new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT))));
        ValidationErrors errors = validator.errors();
        Verify.isTrue(errors.count() == THREE_ERRORS,
                "count() is " + errors.count() + " for three errors in two fields, expected 3");
        Verify.isTrue(errors.fields().size() == TWO_ERRORS,
                "fields() holds " + errors.fields().size() + " fields, expected 2");
    }

    private static void missingInputIsNull(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(PRESENT_FIELD), PRESENT_VALUE),
                rules(fresh(MISSING_FIELD),
                        new Failing(fresh(REPORT_NAME), fresh(LOOKUP_TEXT)).implicitly(),
                        fresh(PRESENT_FIELD), new Failing(fresh(REQ_NAME), fresh(LOOKUP_TEXT))));
        ValidationErrors errors = validator.errors();
        Optional<ValidationError> missing = errors.field(fresh(MISSING_FIELD)).first();
        Verify.isTrue(missing.isPresent(), "an implicit rule on a missing input left no error");
        Verify.isTrue(missing.get().input() == null,
                "input() is not null for an error of a missing input");
        Optional<ValidationError> present = errors.field(fresh(PRESENT_FIELD)).first();
        Verify.isTrue(present.isPresent(), "a failing rule on a present input left no error");
        Object input = present.get().input();
        Verify.isTrue(input instanceof Integer && ((Integer) input).intValue() == PRESENT_VALUE,
                "input() is not the Integer given for the field of the error");
    }
}

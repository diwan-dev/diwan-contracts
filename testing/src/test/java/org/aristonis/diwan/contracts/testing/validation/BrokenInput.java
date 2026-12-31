// --- about start ---
// desc: Test-only broken validators for the report, errors, input, value and make checks.
// outline: BrokenInput, cases, RecordsPassingRule, DropsSecondFail, RecordsUnderRuleField,
// KeysByClassName, CaseFoldsKeys, UnknownFieldThrows, CountsFields, InputAsText,
// ErrorsView, MissingReachesAll, NullTreatedAsMissing, DropsFalsy, KeepsCallerNested,
// CoercesValues, KeysByIdentity, RuleNameByIdentity, KeepsCallerRules,
// RuleLookupFieldErrors
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferencePaths;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The broken variants of the reference validator that break how a failure is reported and how
 * the errors answer lookups, and how the input reaches the rules.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * a run or one answer of the errors result, and is built through a {@link ReferenceFactory};
 * the ones that skip the copy at make have a factory of their own.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenInput {

    private static final String PASSING_TEXT = "-";

    private BrokenInput() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "RecordsPassingRule",
                        new ReferenceFactory(RecordsPassingRule::new),
                        "validator.run.onceOverEveryResultCall",
                        "validator.progress.resultCallInFieldRuleRefused",
                        "validator.progress.resultCallInAfterRuleRefused",
                        "validator.sometimes.copiesListsAtCall",
                        "validator.sometimes.throwingConditionPropagates",
                        "validator.report.passingRuleLeavesNoError",
                        "validator.report.failUnderRuleAttribute",
                        "validator.errors.unknownFieldIsEmpty",
                        "validator.input.presentNullReachesEveryRule",
                        "validator.input.presentFalsyValuesReachRules",
                        "validator.wildcard.nonContainerItemIsMissing",
                        "validator.make.copiesDataAndRules",
                        "validator.messages.bagMirrorsErrors",
                        "validator.validated.onlyOwnRuleKeys",
                        "validator.validated.nestingNullAndMissing",
                        "validator.validated.parentAndChildInEitherOrder",
                        "validator.validated.parentBringsNoUncheckedChildren",
                        "validator.validated.parentMapWithNoRuledChildIsEmpty",
                        "validator.validated.parentListWithNoRuledChildIsEmpty",
                        "validator.validated.listStaysList",
                        "validator.readOnly.validatedAndFailed",
                        "validator.type.failedCastSkipsListRules",
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.missingFieldStaysAbsent",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.allowsNull.falsyValuesReachRules",
                        "validator.allowsNull.castNullDoesNotSkip",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.stopsOnFailure.skipsRestOfPath",
                        "validator.stopsOnFailure.failOnOtherAttributeStops",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.implicit.runsFirstWithInputValue",
                        "validator.implicit.failureSkipsRestOfPath",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.implicit.typeRuleKeepsItsPlace",
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.pathWithoutTypeRuleGivesInput",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.casts.allowsNullIsNotCast",
                        "validator.casts.lastListDecides",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops",
                        "validator.casts.valuesAreReadOnly",
                        "validator.casts.pathGrammar",
                        "validator.casts.typeRuleGetsNoView",
                        "validator.fields.starFollowsTheHoldingList",
                        "validator.fields.ruleKeyNamesTheHoldingList"));
        cases.add(
                new BrokenCase<>(
                        "DropsSecondFail",
                        new ReferenceFactory(DropsSecondFail::new),
                        "validator.report.failUnderRuleAttribute",
                        "validator.errors.lookupByRuleName",
                        "validator.errors.countCountsErrorsNotFields",
                        "validator.messages.bagMirrorsErrors",
                        "validator.messages.bagDedupsIdenticalTexts",
                        "validator.order.failedUsesIdentityNotEquals",
                        "validator.readOnly.errorsAndFieldResults"));
        cases.add(
                new BrokenCase<>(
                        "RecordsUnderRuleField",
                        new ReferenceFactory(RecordsUnderRuleField::new),
                        "validator.after.errorsCarryRuleNameAndAttribute",
                        "validator.report.failUnderGivenAttribute",
                        "validator.type.failedCastSkipsListRules",
                        "validator.stopsOnFailure.skipsRestOfPath",
                        "validator.stopsOnFailure.failOnOtherAttributeStops",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.stopOnFirstFailure.stopsBetweenPaths",
                        "validator.stopOnFirstFailure.failureOnOtherAttributeStops",
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.report.messageKeyAndParametersArrive",
                        "validator.report.plainFailHasNoMessageKey",
                        "validator.report.ruleKeyOfAnotherFieldIsThatField",
                        "validator.report.afterRuleKeyIsTheField",
                        "validator.report.heldCastFailureKeepsMessageKey"));
        cases.add(
                new BrokenCase<>(
                        "KeysByClassName",
                        new ReferenceFactory(KeysByClassName::new),
                        "validator.errors.lookupByRuleName"));
        cases.add(
                new BrokenCase<>(
                        "CaseFoldsKeys",
                        new ReferenceFactory(CaseFoldsKeys::new),
                        "validator.errors.lookupByRuleName"));
        cases.add(
                new BrokenCase<>(
                        "UnknownFieldThrows",
                        new ReferenceFactory(UnknownFieldThrows::new),
                        "validator.report.failUnderRuleAttribute",
                        "validator.errors.lookupByRuleName",
                        "validator.errors.unknownFieldIsEmpty",
                        "validator.leak.fullTraceAndFieldPath"));
        cases.add(
                new BrokenCase<>(
                        "CountsFields",
                        new ReferenceFactory(CountsFields::new),
                        "validator.errors.countCountsErrorsNotFields",
                        "validator.messages.bagMirrorsErrors",
                        "validator.readOnly.errorsAndFieldResults"));
        cases.add(
                new BrokenCase<>(
                        "InputAsText",
                        new ReferenceFactory(InputAsText::new),
                        "validator.errors.missingInputIsNull"));
        cases.add(
                new BrokenCase<>(
                        "MissingReachesAll",
                        new ReferenceFactory(MissingReachesAll::new),
                        "validator.input.missingOnlyImplicit",
                        "validator.wildcard.nonContainerItemIsMissing",
                        "validator.path.indexPlainDigitsOnly",
                        "validator.allowsNull.falsyValuesReachRules",
                        "validator.input.missingCallsValidateMissing",
                        "validator.fields.callsCarryTheView"));
        cases.add(
                new BrokenCase<>(
                        "NullTreatedAsMissing",
                        new ReferenceFactory(NullTreatedAsMissing::new),
                        "validator.input.presentNullReachesEveryRule",
                        "validator.fields.callsCarryTheView"));
        cases.add(
                new BrokenCase<>(
                        "DropsFalsy",
                        new ReferenceFactory(DropsFalsy::new),
                        "validator.input.presentFalsyValuesReachRules",
                        "validator.allowsNull.falsyValuesReachRules"));
        cases.add(
                new BrokenCase<>(
                        "KeepsCallerNested",
                        new KeepsCallerFactory(),
                        "validator.make.copiesDataAndRules",
                        "validator.type.duplicateRejectedAtMake"));
        cases.add(
                new BrokenCase<>(
                        "CoercesValues",
                        new ReferenceFactory(CoercesValues::new),
                        "validator.input.presentFalsyValuesReachRules",
                        "validator.type.otherRulesGetCastValue",
                        "validator.allowsNull.falsyValuesReachRules",
                        "validator.implicit.runsFirstWithInputValue",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.fields.inputValuesNotCast"));
        cases.add(
                new BrokenCase<>(
                        "KeysByIdentity",
                        new ReferenceFactory(KeysByIdentity::new),
                        "validator.run.sameResultOnLaterCalls",
                        "validator.progress.validatorUsableAfterRefusal",
                        "validator.report.failUnderRuleAttribute",
                        "validator.report.failUnderGivenAttribute",
                        "validator.errors.lookupByRuleName",
                        "validator.errors.unknownFieldIsEmpty",
                        "validator.errors.missingInputIsNull",
                        "validator.make.copiesDataAndRules",
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.messages.ruleTextUnchanged",
                        "validator.messages.bagDedupsIdenticalTexts",
                        "validator.readOnly.errorsAndFieldResults",
                        "validator.type.failedCastSkipsListRules"));
        cases.add(
                new BrokenCase<>(
                        "RuleNameByIdentity",
                        new ReferenceFactory(RuleNameByIdentity::new),
                        "validator.errors.lookupByRuleName"));
        cases.add(
                new BrokenCase<>(
                        "KeepsCallerRules",
                        new KeepsCallerRulesFactory(),
                        "validator.make.copiesDataAndRules",
                        "validator.type.duplicateRejectedAtMake"));
        return cases;
    }

    /** Records an error with a dash text for a rule that did not fail. */
    private static final class RecordsPassingRule extends ReferenceValidator {

        RecordsPassingRule(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            recordIfPassed(failures,
                    watching -> super.callFieldRule(rule, path, value, watching));
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            recordIfPassed(failures, watching -> super.callMissingRule(rule, path, watching));
        }

        private void recordIfPassed(Failures failures, Consumer<Failures> call) {
            boolean[] failed = {false};
            Failures watching =
                    new Failures() {
                        @Override
                        public void fail(String message) {
                            failed[0] = true;
                            failures.fail(message);
                        }

                        @Override
                        public void fail(String attribute, String message) {
                            failed[0] = true;
                            failures.fail(attribute, message);
                        }

                        @Override
                        public void fail(
                                String message,
                                String messageKey,
                                Map<String, String> parameters) {
                            failed[0] = true;
                            failures.fail(message, messageKey, parameters);
                        }

                        @Override
                        public void fail(
                                String attribute,
                                String message,
                                String messageKey,
                                Map<String, String> parameters) {
                            failed[0] = true;
                            failures.fail(attribute, message, messageKey, parameters);
                        }
                    };
            call.accept(watching);
            if (!failed[0]) {
                failures.fail(PASSING_TEXT);
            }
        }
    }

    /** Keeps only the first failure of each field. */
    private static final class DropsSecondFail extends ReferenceValidator {

        private final Set<String> seen = new LinkedHashSet<>();

        DropsSecondFail(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            if (seen.add(field)) {
                super.recordFailure(field, text, rule);
            }
        }
    }

    /** Records every failure under the field the rule was called with, never the given one. */
    private static final class RecordsUnderRuleField extends ReferenceValidator {

        private String ruleField = "";

        RecordsUnderRuleField(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            ruleField = path;
            super.callFieldRule(rule, path, value, failures);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            ruleField = path;
            super.callMissingRule(rule, path, failures);
        }

        @Override
        protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
            ruleField = "";
            super.callAfterRule(rule, value, failures);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(ruleField, text, rule);
        }
    }

    /** Looks a rule up by the class name of the rule, not by its rule name. */
    private static final class KeysByClassName extends ReferenceValidator {

        KeysByClassName(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public FieldErrors field(String name) {
                    return new RuleLookupFieldErrors(
                            super.field(name),
                            (rule, ruleName) -> rule.getClass().getName().equals(ruleName));
                }
            };
        }
    }

    /** Field errors that find a rule by a matcher of the variant instead of by its rule name. */
    private static final class RuleLookupFieldErrors implements FieldErrors {

        private final FieldErrors delegate;
        private final BiPredicate<ValidationRule, String> matches;

        RuleLookupFieldErrors(FieldErrors delegate, BiPredicate<ValidationRule, String> matches) {
            this.delegate = delegate;
            this.matches = matches;
        }

        @Override
        public Optional<ValidationError> rule(String ruleName) {
            for (ValidationError error : delegate.all()) {
                if (matches.test(error.rule(), ruleName)) {
                    return Optional.of(error);
                }
            }
            return Optional.empty();
        }

        @Override
        public List<String> rules() {
            return delegate.rules();
        }

        @Override
        public Optional<ValidationError> first() {
            return delegate.first();
        }

        @Override
        public List<ValidationError> all() {
            return delegate.all();
        }
    }

    /** Finds a field by its name ignoring case, so {@code Name} and {@code name} are one field. */
    private static final class CaseFoldsKeys extends ReferenceValidator {

        CaseFoldsKeys(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public boolean has(String name) {
                    return foldedField(name) != null;
                }

                @Override
                public FieldErrors field(String name) {
                    String folded = foldedField(name);
                    return super.field(folded == null ? name : folded);
                }

                private String foldedField(String name) {
                    for (String field : fields()) {
                        if (field.equalsIgnoreCase(name)) {
                            return field;
                        }
                    }
                    return null;
                }
            };
        }
    }

    /** Throws for a field with no errors instead of returning an empty result. */
    private static final class UnknownFieldThrows extends ReferenceValidator {

        UnknownFieldThrows(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public FieldErrors field(String name) {
                    if (!has(name)) {
                        throw new NoSuchElementException("no such field");
                    }
                    return super.field(name);
                }
            };
        }
    }

    /** Answers the number of fields with errors where the number of errors is due. */
    private static final class CountsFields extends ReferenceValidator {

        CountsFields(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public int count() {
                    return fields().size();
                }
            };
        }
    }

    /** Reports the input of every error as text; a missing input stays {@code null}. */
    private static final class InputAsText extends ReferenceValidator {

        InputAsText(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            List<ValidationError> texted = new ArrayList<>();
            for (ValidationError error : super.errors().all()) {
                texted.add(new TextInputError(error));
            }
            return ReferenceErrors.of(texted);
        }
    }

    /** An error whose input is the text of the real input. */
    private static final class TextInputError implements ValidationError {

        private final ValidationError delegate;

        TextInputError(ValidationError delegate) {
            this.delegate = delegate;
        }

        @Override
        public String field() {
            return delegate.field();
        }

        @Override
        public Object input() {
            Object input = delegate.input();
            return input == null ? null : String.valueOf(input);
        }

        @Override
        public String message() {
            return delegate.message();
        }

        @Override
        public ValidationRule rule() {
            return delegate.rule();
        }

        @Override
        public Optional<String> messageKey() {
            return delegate.messageKey();
        }

        @Override
        public Map<String, String> parameters() {
            return delegate.parameters();
        }

        @Override
        public String ruleKey() {
            return delegate.ruleKey();
        }

        @Override
        public String toString() {
            return "TextInputError{}";
        }
    }

    /** Lets a rule that is not implicit run on a key that is missing from the input. */
    private static final class MissingReachesAll extends ReferenceValidator {

        MissingReachesAll(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runAtPath(String path, ValidationRule rule) {
            if (present(path) || rule.implicit()) {
                super.runAtPath(path, rule);
                return;
            }
            callFieldRule(
                    rule,
                    path,
                    null,
                    new Failures() {
                        @Override
                        public void fail(String message) {
                            recordFailure(path, message, rule);
                        }

                        @Override
                        public void fail(String attribute, String message) {
                            recordFailure(attribute, message, rule);
                        }
                    });
        }
    }

    /** Skips a rule that is not implicit when the key is present with a null value. */
    private static final class NullTreatedAsMissing extends ReferenceValidator {

        NullTreatedAsMissing(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runAtPath(String path, ValidationRule rule) {
            if (present(path) && lookup(path) == null && !rule.implicit()) {
                return;
            }
            super.runAtPath(path, rule);
        }
    }

    /** Skips a rule when the value is an empty text, zero, false, or an empty list or map. */
    private static final class DropsFalsy extends ReferenceValidator {

        DropsFalsy(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runAtPath(String path, ValidationRule rule) {
            if (present(path) && isFalsy(lookup(path))) {
                return;
            }
            super.runAtPath(path, rule);
        }

        private static boolean isFalsy(Object value) {
            if (value instanceof CharSequence) {
                return ((CharSequence) value).length() == 0;
            }
            if (value instanceof Number) {
                return ((Number) value).doubleValue() == 0;
            }
            if (value instanceof Boolean) {
                return !((Boolean) value);
            }
            if (value instanceof Collection<?>) {
                return ((Collection<?>) value).isEmpty();
            }
            return value instanceof Map<?, ?> && ((Map<?, ?>) value).isEmpty();
        }
    }

    /** A factory that hands the caller's own data and rule lists to the validator. */
    private static final class KeepsCallerFactory implements Factory {

        @Override
        public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            return new KeepsCallerNested(data, rules);
        }
    }

    /** Reads the caller's own nested data on every call, so a later change shows in the run. */
    private static final class KeepsCallerNested extends ReferenceValidator {

        private final Map<String, Object> callerData;

        KeepsCallerNested(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.callerData = data;
        }

        @Override
        protected List<String> expand(String ruleKey) {
            return ReferencePaths.expand(callerData, ruleKey);
        }

        @Override
        protected boolean present(String path) {
            return ReferencePaths.present(callerData, path);
        }

        @Override
        protected Object lookup(String path) {
            return ReferencePaths.lookup(callerData, path);
        }
    }

    /**
     * Hands each rule a widened number and a missing value where the input holds an empty text.
     */
    private static final class CoercesValues extends ReferenceValidator {

        CoercesValues(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            super.callFieldRule(rule, path, coerced(value), failures);
        }

        private static Object coerced(Object value) {
            if (value instanceof Integer) {
                return Long.valueOf(((Integer) value).longValue());
            }
            if (value instanceof CharSequence && ((CharSequence) value).length() == 0) {
                return null;
            }
            return value;
        }
    }

    /** Finds a field in the errors by the identity of its name, not by what the name says. */
    private static final class KeysByIdentity extends ReferenceValidator {

        KeysByIdentity(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public boolean has(String name) {
                    return sameField(name) != null;
                }

                @Override
                public FieldErrors field(String name) {
                    String same = sameField(name);
                    return same == null ? ReferenceErrors.empty().field(name) : super.field(same);
                }

                private String sameField(String name) {
                    for (String field : fields()) {
                        if (field == name) {
                            return field;
                        }
                    }
                    return null;
                }
            };
        }
    }

    /** Finds a rule in the field errors by the identity of its rule name. */
    private static final class RuleNameByIdentity extends ReferenceValidator {

        RuleNameByIdentity(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new ErrorsView(super.errors()) {
                @Override
                public FieldErrors field(String name) {
                    return new RuleLookupFieldErrors(
                            super.field(name), (rule, ruleName) -> rule.ruleName() == ruleName);
                }
            };
        }
    }

    /** A factory that copies the data but hands the caller's own rule map to the validator. */
    private static final class KeepsCallerRulesFactory implements Factory {

        @Override
        public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            // The reference factory copies the data with its keys as given; it gets no rules, so
            // the caller's own reach the validator.
            return new ReferenceFactory((copied, none) -> new KeepsCallerRules(copied, rules))
                    .make(data, Collections.emptyMap());
        }
    }

    /** Reads the caller's own rule map at run time, so a rule added after make takes part. */
    private static final class KeepsCallerRules extends ReferenceValidator {

        private final Map<String, List<ValidationRule>> callerRules;
        private final List<String> knownKeys;

        KeepsCallerRules(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.callerRules = rules;
            this.knownKeys = new ArrayList<>(rules.keySet());
        }

        @Override
        protected void addSometimesRules() {
            super.addSometimesRules();
            for (Map.Entry<String, List<ValidationRule>> entry : callerRules.entrySet()) {
                if (knownKeys.contains(entry.getKey())) {
                    continue;
                }
                runRuleList(entry.getKey(), entry.getValue());
            }
        }
    }

    /** A {@link ValidationErrors} that forwards every call; a variant overrides one answer. */
    private static class ErrorsView implements ValidationErrors {

        private final ValidationErrors delegate;

        ErrorsView(ValidationErrors delegate) {
            this.delegate = delegate;
        }

        @Override
        public FieldErrors field(String name) {
            return delegate.field(name);
        }

        @Override
        public boolean has(String name) {
            return delegate.has(name);
        }

        @Override
        public Set<String> fields() {
            return delegate.fields();
        }

        @Override
        public List<ValidationError> all() {
            return delegate.all();
        }

        @Override
        public boolean isEmpty() {
            return delegate.isEmpty();
        }

        @Override
        public int count() {
            return delegate.count();
        }

        @Override
        public Map<String, List<ValidationError>> toMap() {
            return delegate.toMap();
        }
    }
}

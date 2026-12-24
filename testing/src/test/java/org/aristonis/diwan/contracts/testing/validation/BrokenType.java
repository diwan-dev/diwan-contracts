// --- about start ---
// desc: Test-only broken validators and factory for the type-rule checks: the cast runs in list
// order, a failed cast does not skip, the other rules or the result get the input value, the
// cast is written into the input, a null cast is dropped, a cast of a missing field is kept, the
// first list cast wins, and two type rules pass unchecked.
// outline: BrokenType, cases, TypeNotFirst, FailedCastDoesNotSkip, OtherRulesGetInput,
// ValidatedHoldsInput, WritesCastIntoInput, DropsNullCast, UncheckedAtMakeFactory,
// PlainValidator, NoDuplicateCheckAtSometimes, AbsentCastKept, FirstListCastWins
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The broken variants of the reference validator that break the type rule: it runs in list order
 * and not first, a failed cast does not skip the other rules, the other rules or the result get
 * the input value, the cast is written into the input, a null cast is dropped, the cast of a
 * field missing from the input is kept in the result, the first list cast wins over the last, and
 * a list with two type rules is accepted by {@code make} or by {@code sometimes}.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * a run and is built through a {@link ReferenceFactory}; the variant that breaks {@code make}
 * is a factory of its own.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenType {

    private BrokenType() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "TypeNotFirst",
                        new ReferenceFactory(TypeNotFirst::new),
                        "validator.type.runsFirst",
                        "validator.type.failedCastSkipsListRules",
                        "validator.type.otherRulesGetCastValue"));
        cases.add(
                new BrokenCase<>(
                        "FailedCastDoesNotSkip",
                        new ReferenceFactory(FailedCastDoesNotSkip::new),
                        "validator.type.failedCastSkipsListRules",
                        "validator.stopOnFirstFailure.stopsBetweenPaths"));
        cases.add(
                new BrokenCase<>(
                        "OtherRulesGetInput",
                        new ReferenceFactory(OtherRulesGetInput::new),
                        "validator.type.otherRulesGetCastValue",
                        "validator.type.nullCastKept",
                        "validator.allowsNull.castNullDoesNotSkip",
                        "validator.implicit.runsFirstWithInputValue",
                        "validator.implicit.typeRuleKeepsItsPlace",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.fields.inputValuesNotCast"));
        cases.add(
                new BrokenCase<>(
                        "ValidatedHoldsInput",
                        new ReferenceFactory(ValidatedHoldsInput::new),
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.lastListCastWins",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.fields.typeRuleStillCast"));
        cases.add(
                new BrokenCase<>(
                        "WritesCastIntoInput",
                        new ReferenceFactory(WritesCastIntoInput::new),
                        "validator.type.inputUnchanged",
                        "validator.after.attributeEmptyAndInputView",
                        "validator.fields.inputValuesNotCast",
                        "validator.fields.afterRuleReadsPlainNames"));
        cases.add(
                new BrokenCase<>(
                        "DropsNullCast",
                        new ReferenceFactory(DropsNullCast::new),
                        "validator.type.nullCastKept",
                        "validator.casts.missingAndFailedHaveNoValue"));
        cases.add(
                new BrokenCase<>(
                        "NoDuplicateCheckAtMake",
                        new UncheckedAtMakeFactory(),
                        "validator.type.duplicateRejectedAtMake"));
        cases.add(
                new BrokenCase<>(
                        "NoDuplicateCheckAtSometimes",
                        new ReferenceFactory(NoDuplicateCheckAtSometimes::new),
                        "validator.type.duplicateRejectedAtSometimes"));
        cases.add(
                new BrokenCase<>(
                        "AbsentCastKept",
                        new ReferenceFactory(AbsentCastKept::new),
                        "validator.type.missingFieldStaysAbsent",
                        "validator.casts.missingAndFailedHaveNoValue"));
        cases.add(
                new BrokenCase<>(
                        "FirstListCastWins",
                        new ReferenceFactory(FirstListCastWins::new),
                        "validator.type.lastListCastWins"));
        return cases;
    }

    /** Runs the type rule at its place in the list, so the rules before it get the input. */
    private static final class TypeNotFirst extends ReferenceValidator {

        TypeNotFirst(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<ValidationRule> orderAtPath(List<ValidationRule> rules) {
            List<ValidationRule> ordered = new ArrayList<>();
            for (ValidationRule rule : rules) {
                if (rule instanceof TypeRule<?> || !rule.implicit()) {
                    ordered.add(rule);
                }
            }
            return ordered;
        }
    }

    /** Forgets that a cast failed, so the other rules of the list still run at that path. */
    private static final class FailedCastDoesNotSkip extends ReferenceValidator {

        FailedCastDoesNotSkip(Map<String, Object> data,
                Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void castAtPath(String path, TypeRule<?> rule, Map<String, Object> listCasts,
                Set<String> failedPaths) {
            super.castAtPath(path, rule, listCasts, failedPaths);
            failedPaths.clear();
        }
    }

    /** Gives the other rules of a list the input value and not the cast value. */
    private static final class OtherRulesGetInput extends ReferenceValidator {

        OtherRulesGetInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object valueForRule(String path, Object cast) {
            return lookup(path);
        }
    }

    /** Puts the input value in the validated data, where the cast value belongs. */
    private static final class ValidatedHoldsInput extends ReferenceValidator {

        ValidatedHoldsInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object validatedValue(String path) {
            return lookup(path);
        }
    }

    /**
     * Shows the cast values in what {@code get} and an after rule give, as if the cast were
     * written into the input.
     */
    private static final class WritesCastIntoInput extends ReferenceValidator {

        private final Map<String, Object> input;
        private final Map<String, Object> casts = new LinkedHashMap<>();

        WritesCastIntoInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.input = data;
        }

        @Override
        protected void recordCast(String path, Object cast) {
            super.recordCast(path, cast);
            casts.put(path, cast);
        }

        @Override
        protected FieldValues fieldValues(ValidationRule rule, RulePlace place) {
            return new Forwarding(super.fieldValues(rule, place)) {
                @Override
                public Object get(String path) {
                    Object value = super.get(path);
                    return casts.containsKey(path) ? casts.get(path) : value;
                }
            };
        }

        @Override
        protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
            super.callAfterRule(rule, withCasts(), failures);
        }

        private Map<String, Object> withCasts() {
            Map<String, Object> merged = new LinkedHashMap<>(input);
            merged.putAll(casts);
            return merged;
        }
    }

    /** Drops a null cast, so the result falls back to the input value. */
    private static final class DropsNullCast extends ReferenceValidator {

        DropsNullCast(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordCast(String path, Object cast) {
            if (cast != null) {
                super.recordCast(path, cast);
            }
        }
    }

    /** Copies the inputs like the reference factory but accepts a list of two type rules. */
    private static final class UncheckedAtMakeFactory implements Factory {

        @Override
        public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            Objects.requireNonNull(data, "data");
            Objects.requireNonNull(rules, "rules");
            Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<ValidationRule>> entry : rules.entrySet()) {
                String key = Objects.requireNonNull(entry.getKey(), "rule key");
                List<ValidationRule> list = new ArrayList<>();
                for (ValidationRule rule : Objects.requireNonNull(entry.getValue(), "rules")) {
                    list.add(Objects.requireNonNull(rule, "rule"));
                }
                copy.put(key, list);
            }
            // The reference factory copies the data with its keys as given; it gets no rules to
            // check.
            return new ReferenceFactory((copied, none) -> new PlainValidator(copied, copy))
                    .make(data, Collections.emptyMap());
        }
    }

    /** A reference validator that the factory above can build from another package. */
    private static final class PlainValidator extends ReferenceValidator {

        PlainValidator(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }
    }

    /** Does not look for two type rules in a list that {@code sometimes} adds. */
    private static final class NoDuplicateCheckAtSometimes extends ReferenceValidator {

        NoDuplicateCheckAtSometimes(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void checkOneTypeRule(List<ValidationRule> rules) {
            // the defect: the list is accepted whatever it holds
        }
    }

    /** Adds the cast of a field that is missing from the input to the result. */
    private static final class AbsentCastKept extends ReferenceValidator {

        private final Map<String, Object> absentCasts = new LinkedHashMap<>();

        AbsentCastKept(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordCast(String path, Object cast) {
            super.recordCast(path, cast);
            if (!present(path)) {
                absentCasts.put(path, cast);
            }
        }

        @Override
        public Map<String, Object> validated() {
            Map<String, Object> result = new LinkedHashMap<>(super.validated());
            result.putAll(absentCasts);
            return Collections.unmodifiableMap(result);
        }
    }

    /** Keeps the cast of the first list that reaches a path and ignores later ones. */
    private static final class FirstListCastWins extends ReferenceValidator {

        private final Set<String> castPaths = new LinkedHashSet<>();

        FirstListCastWins(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordCast(String path, Object cast) {
            if (castPaths.add(path)) {
                super.recordCast(path, cast);
            }
        }
    }
}

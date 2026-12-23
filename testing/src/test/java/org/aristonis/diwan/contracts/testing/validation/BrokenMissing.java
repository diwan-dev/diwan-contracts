// --- about start ---
// desc: Test-only broken validators that get the call for a missing field wrong.
// outline: BrokenMissing, cases, MissingCallsValidate, NullCallsMissing, MissingWithoutViews,
// SwallowsMissingRuleThrow, SkipsMissingCastFault
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.DataAwareRule;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferencePaths;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * The broken variants of the reference validator that break which check method a rule gets for a
 * missing field and for a present null, and how the call for a missing field ends.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * a run, and is built through a {@link ReferenceFactory}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenMissing {

    private BrokenMissing() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "MissingCallsValidate",
                        new ReferenceFactory(MissingCallsValidate::new),
                        "validator.input.missingCallsValidateMissing",
                        "validator.input.missingRuleGetsViews",
                        "validator.fields.callsCarryTheView"));
        cases.add(
                new BrokenCase<>(
                        "NullCallsMissing",
                        new ReferenceFactory(NullCallsMissing::new),
                        "validator.input.missingCallsValidateMissing"));
        cases.add(
                new BrokenCase<>(
                        "MissingWithoutViews",
                        new ReferenceFactory(MissingWithoutViews::new),
                        "validator.input.missingRuleGetsViews",
                        "validator.casts.castThrowEndsRun",
                        "validator.fields.callsCarryTheView",
                        "validator.fields.starReadsTheSameItem",
                        "validator.fields.starKeepsADottedKey",
                        "validator.fields.valuesAreReadOnly",
                        "validator.fields.otherViewsStillReachTheRule"));
        cases.add(
                new BrokenCase<>(
                        "SwallowsMissingRuleThrow",
                        new ReferenceFactory(SwallowsMissingRuleThrow::new),
                        "validator.throwing.endsTheRun"));
        cases.add(
                new BrokenCase<>(
                        "SkipsMissingCastFault",
                        new ReferenceFactory(SkipsMissingCastFault::new),
                        "validator.casts.castThrowEndsRun"));
        return cases;
    }

    /** Calls {@code validate} with a null value for a missing field. */
    private static final class MissingCallsValidate extends ReferenceValidator {

        MissingCallsValidate(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            callFieldRule(rule, path, null, failures);
        }
    }

    /** Treats a present null as a missing field for an implicit rule. */
    private static final class NullCallsMissing extends ReferenceValidator {

        NullCallsMissing(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            if (rule.implicit() && lookup(path) == null) {
                callMissingRule(rule, path, failures);
                return;
            }
            super.callFieldRule(rule, path, value, failures);
        }
    }

    /** Calls a rule for a missing field without giving it the data and cast views first. */
    private static final class MissingWithoutViews extends ReferenceValidator {

        MissingWithoutViews(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            rule.validateMissing(path, failures);
            rethrowCastFault();
        }
    }

    /** Drops what a rule throws for a missing field, but still ends a run a cast fault ended. */
    private static final class SwallowsMissingRuleThrow extends ReferenceValidator {

        SwallowsMissingRuleThrow(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            try {
                super.callMissingRule(rule, path, failures);
            } catch (RuntimeException swallowed) {
                rethrowCastFault();
            }
        }
    }

    /** Gives a rule for a missing field its views, but drops the check for a cast fault. */
    private static final class SkipsMissingCastFault extends ReferenceValidator {

        private final Map<String, Object> input;

        SkipsMissingCastFault(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.input = ReferencePaths.unmodifiableDeep(data);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            if (rule instanceof FieldAwareRule) {
                super.callMissingRule(rule, path, failures);
                return;
            }
            if (rule instanceof DataAwareRule) {
                ((DataAwareRule) rule).setData(input);
            }
            attachCasts(rule);
            rule.validateMissing(path, failures);
        }
    }
}

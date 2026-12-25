// --- about start ---
// desc: Test-only broken validators for the message key, parameters and rule key of an error,
//   each with one defect.
// outline: BrokenKeys, cases, DropsKeyOfAnotherField, GivesPlainFailAKey, KeepsCallerMap,
//   MutableParameters, HashOrderParameters, FieldAsRuleKey, KeepsKeyForOtherFields,
//   EmptyAfterRuleKey, DropsHeldKey, ExceptionDropsKey, StrippedError
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * Broken variants of the reference validator whose defect is in the message key, the parameters
 * or the rule key of an error.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of a
 * report. A variant that would also break a failure held by a cast leaves type rules alone, so it
 * fails one check.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenKeys {

    private BrokenKeys() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(broken("DropsKeyOfAnotherField", DropsKeyOfAnotherField::new,
                "validator.report.messageKeyAndParametersArrive"));
        cases.add(broken("GivesPlainFailAKey", GivesPlainFailAKey::new,
                "validator.report.plainFailHasNoMessageKey"));
        cases.add(broken("KeepsCallerMap", KeepsCallerMap::new,
                "validator.report.parametersAreCopied"));
        cases.add(broken("MutableParameters", MutableParameters::new,
                "validator.report.parametersAreReadOnly"));
        cases.add(broken("HashOrderParameters", HashOrderParameters::new,
                "validator.report.parametersKeepOrder"));
        cases.add(broken("FieldAsRuleKey", FieldAsRuleKey::new,
                "validator.report.ruleKeyIsTheWrittenKey"));
        cases.add(broken("KeepsKeyForOtherFields", KeepsKeyForOtherFields::new,
                "validator.report.ruleKeyOfAnotherFieldIsThatField"));
        cases.add(broken("EmptyAfterRuleKey", EmptyAfterRuleKey::new,
                "validator.report.afterRuleKeyIsTheField"));
        cases.add(broken("DropsHeldKey", DropsHeldKey::new,
                "validator.report.heldCastFailureKeepsMessageKey"));
        cases.add(broken("ExceptionDropsKey", ExceptionDropsKey::new,
                "validator.report.exceptionKeepsMessageKey"));
        return cases;
    }

    private static BrokenCase<Factory> broken(
            String name, ReferenceFactory.Maker maker, String failed) {
        return new BrokenCase<>(name, new ReferenceFactory(maker), failed);
    }

    /** Keeps the key and the parameters only under the rule's own path. */
    private static final class DropsKeyOfAnotherField extends ReferenceValidator {

        DropsKeyOfAnotherField(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected String keptMessageKey(String messageKey, String path, String attribute,
                ValidationRule rule) {
            return isDropped(path, attribute, rule) ? null : messageKey;
        }

        @Override
        protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
                String attribute, ValidationRule rule) {
            return isDropped(path, attribute, rule)
                    ? Collections.emptyMap()
                    : super.keptParameters(parameters, path, attribute, rule);
        }

        private static boolean isDropped(String path, String attribute, ValidationRule rule) {
            return !(rule instanceof TypeRule<?>) && !path.equals(attribute);
        }
    }

    /** Gives a failure without a key the rule name as its key. */
    private static final class GivesPlainFailAKey extends ReferenceValidator {

        GivesPlainFailAKey(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected String keptMessageKey(String messageKey, String path, String attribute,
                ValidationRule rule) {
            return messageKey == null ? rule.ruleName() : messageKey;
        }
    }

    /** Wraps the rule's own map instead of a copy of it. */
    private static final class KeepsCallerMap extends ReferenceValidator {

        KeepsCallerMap(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
                String attribute, ValidationRule rule) {
            parameters.forEach((name, value) -> Objects.requireNonNull(value, "value"));
            return Collections.unmodifiableMap(parameters);
        }
    }

    /** Gives the parameters as a map that can be changed. */
    private static final class MutableParameters extends ReferenceValidator {

        MutableParameters(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
                String attribute, ValidationRule rule) {
            return new LinkedHashMap<>(
                    super.keptParameters(parameters, path, attribute, rule));
        }
    }

    /** Copies the parameters into a map that orders them by hash. */
    private static final class HashOrderParameters extends ReferenceValidator {

        HashOrderParameters(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
                String attribute, ValidationRule rule) {
            Map<String, String> kept =
                    super.keptParameters(parameters, path, attribute, rule);
            return rule instanceof TypeRule<?>
                    ? kept
                    : Collections.unmodifiableMap(new HashMap<>(kept));
        }
    }

    /**
     * Gives the field as the rule key, except in a run that {@code validated()} starts, so the
     * check of the exception still sees the written key.
     */
    private static final class FieldAsRuleKey extends ReferenceValidator {

        private boolean isValidating;

        FieldAsRuleKey(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            isValidating = true;
            return super.validated();
        }

        @Override
        protected String ruleKeyOf(String writtenKey, String path, String attribute,
                ValidationRule rule) {
            return isValidating
                    ? super.ruleKeyOf(writtenKey, path, attribute, rule)
                    : attribute;
        }
    }

    /** Gives the written key also for a failure under another path. */
    private static final class KeepsKeyForOtherFields extends ReferenceValidator {

        KeepsKeyForOtherFields(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected String ruleKeyOf(String writtenKey, String path, String attribute,
                ValidationRule rule) {
            return rule instanceof TypeRule<?> || writtenKey.isEmpty() ? attribute : writtenKey;
        }
    }

    /** Gives the empty key of an after rule as the rule key of its failures. */
    private static final class EmptyAfterRuleKey extends ReferenceValidator {

        EmptyAfterRuleKey(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected String ruleKeyOf(String writtenKey, String path, String attribute,
                ValidationRule rule) {
            return writtenKey.isEmpty()
                    ? writtenKey
                    : super.ruleKeyOf(writtenKey, path, attribute, rule);
        }
    }

    /** Records the failures of a type rule without their key and parameters. */
    private static final class DropsHeldKey extends ReferenceValidator {

        DropsHeldKey(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected String keptMessageKey(String messageKey, String path, String attribute,
                ValidationRule rule) {
            return rule instanceof TypeRule<?> ? null : messageKey;
        }

        @Override
        protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
                String attribute, ValidationRule rule) {
            return rule instanceof TypeRule<?>
                    ? Collections.emptyMap()
                    : super.keptParameters(parameters, path, attribute, rule);
        }
    }

    /** Throws the failed exception with errors that lost their key and parameters. */
    private static final class ExceptionDropsKey extends ReferenceValidator {

        ExceptionDropsKey(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            try {
                return super.validated();
            } catch (DiwanContractsValidationFailedException failure) {
                List<ValidationError> stripped = new ArrayList<>();
                for (ValidationError error : failure.errors().all()) {
                    stripped.add(new StrippedError(error));
                }
                throw new DiwanContractsValidationFailedException(ReferenceErrors.of(stripped));
            }
        }
    }

    private static final class StrippedError implements ValidationError {

        private final ValidationError source;

        StrippedError(ValidationError source) {
            this.source = source;
        }

        @Override
        public String field() {
            return source.field();
        }

        @Override
        public Object input() {
            return source.input();
        }

        @Override
        public String message() {
            return source.message();
        }

        @Override
        public ValidationRule rule() {
            return source.rule();
        }

        @Override
        public String ruleKey() {
            return source.ruleKey();
        }

        @Override
        public String toString() {
            return "StrippedError{}";
        }
    }
}

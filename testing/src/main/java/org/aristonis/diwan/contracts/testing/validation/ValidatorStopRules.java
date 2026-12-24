// --- about start ---
// desc: The sample rules and shared assertions of the checks of when a validator skips rules or
//   stops the run.
// outline: ValidatorStopRules, addAlways, expectErrorFields, expectCalls, Declaring, Logging,
//   FailingCast, Asking, LateStop
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;

/**
 * The sample rules that declare, skip and stop, with the assertions the checks of those behaviours
 * share. The rules that only count, fail, mark or cast are in {@link ValidatorRules}.
 *
 * <p>No rule keeps a {@link Failures} sink after its {@code validate} or {@code cast} method
 * returns, and every text a rule reports is a fixed English sentence that holds no input value.
 *
 * <p>Thread safety: not thread-safe; the rules keep plain counters and lists, and a check uses
 * each instance from one thread.
 */
final class ValidatorStopRules {

    private static final String NULLABLE_NAME = "kit_nullable";
    private static final String BAIL_NAME = "kit_bail";
    private static final String BAD_CAST_NAME = "kit_bad_cast";
    private static final String BAD_CAST_TEXT = "the kit cast rule failed";
    private static final String ASK_NAME = "kit_ask";
    private static final String LATE_NAME = "kit_late_stop";

    private ValidatorStopRules() {}

    /**
     * Adds rules for one attribute through {@code sometimes} with a condition that always holds.
     *
     * @param validator the validator to add to; not null
     * @param attribute the attribute the rules apply to; not null
     * @param rules the rules to add, in order; not null
     */
    static void addAlways(Validator validator, String attribute, ValidationRule... rules) {
        validator.sometimes(fresh(attribute), Arrays.asList(rules), input -> true);
    }

    /**
     * Fails the check unless the errors are under exactly the given fields, in that order.
     *
     * @param validator the validator to read; not null
     * @param what the case checked, named in the failure message; not null
     * @param fields the expected fields in order of first error
     * @throws AssertionError if the fields differ
     */
    static void expectErrorFields(Validator validator, String what, String... fields) {
        List<String> actual = new ArrayList<>(validator.errors().fields());
        Verify.isTrue(Arrays.asList(fields).equals(actual),
                what + ": the errors are under " + actual.size() + " fields, expected exactly "
                        + Arrays.toString(fields) + " in that order");
    }

    /**
     * Fails the check unless a rule ran the expected number of times.
     *
     * @param what the rule checked, named in the failure message; not null
     * @param calls the number of calls the rule counted
     * @param expected the number of calls the contract requires
     * @throws AssertionError if the numbers differ
     */
    static void expectCalls(String what, int calls, int expected) {
        Verify.isTrue(calls == expected,
                what + " ran " + calls + " times, expected " + expected);
    }

    /** A rule that never fails, counts its calls and declares one of the two stop behaviours. */
    static final class Declaring implements ValidationRule {

        private final boolean nullAllowed;
        private int calls;

        private Declaring(boolean nullAllowed) {
            this.nullAllowed = nullAllowed;
        }

        /**
         * Builds a rule that accepts a present null.
         *
         * @return the new rule; never null
         */
        static Declaring nullable() {
            return new Declaring(true);
        }

        /**
         * Builds a rule that stops its path on the first failure.
         *
         * @return the new rule; never null
         */
        static Declaring bail() {
            return new Declaring(false);
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
        }

        @Override
        public String ruleName() {
            return nullAllowed ? NULLABLE_NAME : BAIL_NAME;
        }

        @Override
        public boolean allowsNull() {
            return nullAllowed;
        }

        @Override
        public boolean stopsOnFailure() {
            return !nullAllowed;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}
         */
        int calls() {
            return calls;
        }
    }

    /** A rule that never fails and writes its own name and attribute to a shared log. */
    static final class Logging implements ValidationRule {

        private final String name;
        private final List<String> log;

        /**
         * Builds the logging rule.
         *
         * @param name the rule name, which the log entries start with; not null
         * @param log a shared list that receives {@code name:attribute} on every call; the list is
         *     kept, not copied; not null
         */
        Logging(String name, List<String> log) {
            this.name = Objects.requireNonNull(name, "name");
            this.log = Objects.requireNonNull(log, "log");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            log.add(name + ":" + attribute);
        }

        @Override
        public String ruleName() {
            return name;
        }
    }

    /** An implicit type rule whose cast always fails. */
    static final class FailingCast implements TypeRule<Object> {

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            fail.fail(BAD_CAST_TEXT);
            return null;
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return BAD_CAST_NAME;
        }
    }

    /** A field-aware rule that reads the cast value of one path each time it runs. */
    static final class Asking implements FieldAwareRule {

        // Null stands for the rule key of the list that holds the rule.
        private final String path;
        private final boolean implicit;
        private final List<Object> found = new ArrayList<>();

        /**
         * Builds the asking rule.
         *
         * @param path the path the rule reads; not null
         */
        Asking(String path) {
            this(Objects.requireNonNull(path, "path"), false);
        }

        private Asking(String path, boolean implicit) {
            this.path = path;
            this.implicit = implicit;
        }

        /**
         * Builds an implicit rule that reads the cast value at its own rule key.
         *
         * @return the new rule; never null
         */
        static Asking ownKey() {
            return new Asking(null, true);
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            String asked = path == null ? fields.ruleKey() : path;
            found.add(fields.hasCast(asked));
            found.add(fields.getCast(asked));
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        @Override
        public String ruleName() {
            return ASK_NAME;
        }

        /**
         * Lists what the rule read.
         *
         * @return a copy holding, for each call, the answer of {@code hasCast} and then the value
         *     of {@code getCast}; never null
         */
        List<Object> found() {
            return new ArrayList<>(found);
        }
    }

    /**
     * A rule that asks the validator running it to stop on the first failure and records a problem
     * unless that late request is refused with the already-run error.
     */
    static final class LateStop implements ValidationRule {

        private final List<String> problems = new ArrayList<>();
        private Validator validator;
        private int calls;

        /**
         * Gives the rule the validator it must call.
         *
         * @param validator the validator that runs this rule; not null
         */
        void attach(Validator validator) {
            this.validator = Objects.requireNonNull(validator, "validator");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
            if (validator == null) {
                problems.add("the rule was given no validator");
                return;
            }
            try {
                Verify.expectCoded(DiwanContractsValidationAlreadyRunException.class,
                        DiwanContractsErrorCode.VALIDATION_ALREADY_RUN,
                        validator::stopOnFirstFailure);
            } catch (AssertionError refused) {
                problems.add("stopOnFirstFailure during the run was not refused with the"
                        + " already-run error");
            } catch (Throwable escaped) {
                problems.add("stopOnFirstFailure during the run threw "
                        + escaped.getClass().getName());
            }
        }

        @Override
        public String ruleName() {
            return LATE_NAME;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code validate}
         */
        int calls() {
            return calls;
        }

        /**
         * Lists the late requests that were not refused as they should be.
         *
         * @return a copy of the problem texts, each free of input values; empty when none
         */
        List<String> problems() {
            return new ArrayList<>(problems);
        }
    }
}

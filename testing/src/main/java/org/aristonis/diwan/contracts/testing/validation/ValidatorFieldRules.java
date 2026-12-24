// --- about start ---
// desc: The sample field-aware rules of the checks of the view of the input fields.
// outline: ValidatorFieldRules, Reading, Failing, Acting, TypeAndReading
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.TypeRule;

/**
 * The sample rules of the field-aware checks. Only {@link Failing} fails a value.
 *
 * <p>No rule keeps a {@link FieldValues} view or a {@link Failures} sink after the method that
 * received it returns.
 *
 * <p>Thread safety: not thread-safe; a check uses each instance from one thread.
 */
final class ValidatorFieldRules {

    private static final String READING_NAME = "kit_reading";
    static final String FAILING_NAME = "kit_field_failing";
    private static final String FAIL_TEXT = "the kit field rule failed";
    private static final String ACTING_NAME = "kit_acting";
    private static final String TYPED_NAME = "kit_typed_reading";
    private static final String OWN_KEY = "~";

    private ValidatorFieldRules() {}

    /**
     * Records each call it gets with the rule key the view gave and, for each path it asks, the
     * input answers of the view. A leading {@code ~} of a path stands for that rule key.
     */
    static final class Reading implements FieldAwareRule {

        private final boolean implicit;
        private final String[] paths;
        private final List<String> calls = new ArrayList<>();
        private final List<Object> answers = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();
        private final List<String> keys = new ArrayList<>();

        /**
         * Builds the reading rule.
         *
         * @param implicit whether the rule also runs on a missing field
         * @param paths the paths the rule asks for in every call; not null
         */
        Reading(boolean implicit, String... paths) {
            this.implicit = implicit;
            this.paths = paths.clone();
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            calls.add("validate:" + attribute);
            values.add(value);
            read(fields);
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            calls.add("missing:" + attribute);
            read(fields);
        }

        private void read(FieldValues fields) {
            keys.add(fields.ruleKey());
            for (String path : paths) {
                String asked = path.startsWith(OWN_KEY)
                        ? fields.ruleKey() + path.substring(OWN_KEY.length())
                        : path;
                answers.add(fields.has(asked));
                answers.add(fields.get(asked));
            }
        }

        @Override
        public String ruleName() {
            return READING_NAME;
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Lists the calls, each as the method and the attribute.
         *
         * @return a copy of the calls in order; never null
         */
        List<String> calls() {
            return new ArrayList<>(calls);
        }

        /**
         * Lists the value of each call of {@code validate}.
         *
         * @return a copy of the values in call order; never null
         */
        List<Object> values() {
            return new ArrayList<>(values);
        }

        /**
         * Lists the rule key the view gave in each call.
         *
         * @return a copy of the keys in call order; never null
         */
        List<String> keys() {
            return new ArrayList<>(keys);
        }

        /**
         * Lists, for each asked path of each call, the answer of {@code has} and then the value
         * of {@code get}.
         *
         * @return a copy of the answers in order; never null
         */
        List<Object> answers() {
            return new ArrayList<>(answers);
        }
    }

    /** An implicit rule that fails every call, of a present and of a missing field. */
    static final class Failing implements FieldAwareRule {

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            fail.fail(FAIL_TEXT);
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            fail.fail(FAIL_TEXT);
        }

        @Override
        public String ruleName() {
            return FAILING_NAME;
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    /** An implicit rule that hands the view of each call to an action. */
    static final class Acting implements FieldAwareRule {

        private final Consumer<FieldValues> action;

        /**
         * Builds the acting rule.
         *
         * @param action what the rule does with the view; not null
         */
        Acting(Consumer<FieldValues> action) {
            this.action = Objects.requireNonNull(action, "action");
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            action.accept(fields);
        }

        @Override
        public String ruleName() {
            return ACTING_NAME;
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    /** A type rule that is also field-aware; it casts every value to a fixed marker. */
    static final class TypeAndReading implements TypeRule<Object>, FieldAwareRule {

        private final Object marker;
        private final boolean implicit;
        private int casts;
        private int otherCalls;

        /**
         * Builds the field-aware type rule.
         *
         * @param marker the value every cast returns; may be null
         * @param implicit whether the rule is implicit
         */
        TypeAndReading(Object marker, boolean implicit) {
            this.marker = marker;
            this.implicit = implicit;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            casts++;
            return marker;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            otherCalls++;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            otherCalls++;
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            otherCalls++;
        }

        @Override
        public String ruleName() {
            return TYPED_NAME;
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Tells how often the rule was cast.
         *
         * @return the number of calls to {@code cast}
         */
        int casts() {
            return casts;
        }

        /**
         * Tells how often a method other than {@code cast} was called.
         *
         * @return the number of such calls
         */
        int otherCalls() {
            return otherCalls;
        }
    }
}

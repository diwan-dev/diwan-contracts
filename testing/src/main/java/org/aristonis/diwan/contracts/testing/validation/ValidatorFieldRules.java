// --- about start ---
// desc: The sample field-aware rules of the checks of the view of the input fields.
// outline: ValidatorFieldRules, Reading, Failing, Acting, TypeAndReading, EveryView
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.validation.CastAwareRule;
import org.aristonis.diwan.contracts.validation.CastValues;
import org.aristonis.diwan.contracts.validation.DataAwareRule;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.InputValues;
import org.aristonis.diwan.contracts.validation.TypeRule;

/**
 * The sample rules of the field-aware checks. Only {@link Failing} fails a value.
 *
 * <p>No rule keeps an {@link InputValues} view or a {@link Failures} sink after the method that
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
    private static final String EVERY_VIEW_NAME = "kit_every_view";

    private ValidatorFieldRules() {}

    /** Records each call it gets and, for each path it asks, the answers of the view. */
    static final class Reading implements FieldAwareRule {

        private final boolean implicit;
        private final String[] paths;
        private final List<String> calls = new ArrayList<>();
        private final List<Object> answers = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();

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
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            calls.add("validate:" + attribute);
            values.add(value);
            read(input);
        }

        @Override
        public void validateMissing(String attribute, InputValues input, Failures fail) {
            calls.add("missing:" + attribute);
            read(input);
        }

        private void read(InputValues input) {
            for (String path : paths) {
                answers.add(input.has(path));
                answers.add(input.get(path));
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
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            fail.fail(FAIL_TEXT);
        }

        @Override
        public void validateMissing(String attribute, InputValues input, Failures fail) {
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

        private final Consumer<InputValues> action;

        /**
         * Builds the acting rule.
         *
         * @param action what the rule does with the view; not null
         */
        Acting(Consumer<InputValues> action) {
            this.action = Objects.requireNonNull(action, "action");
        }

        @Override
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            action.accept(input);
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
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            otherCalls++;
        }

        @Override
        public void validateMissing(String attribute, InputValues input, Failures fail) {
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

    /**
     * An implicit rule that is field-aware, data-aware and cast-aware, and records what each of
     * the three views gives for one field.
     */
    static final class EveryView implements FieldAwareRule, DataAwareRule, CastAwareRule {

        private final String field;
        private final List<Object> seen = new ArrayList<>();
        private Object data;
        private CastValues casts;

        /**
         * Builds the rule.
         *
         * @param field the top-level field read through each view; not null
         */
        EveryView(String field) {
            this.field = Objects.requireNonNull(field, "field");
        }

        @Override
        public void setData(Map<String, Object> data) {
            this.data = data.get(field);
        }

        @Override
        public void setCasts(CastValues casts) {
            this.casts = casts;
        }

        @Override
        public void validate(String attribute, Object value, InputValues input, Failures fail) {
            seen.add(data);
            seen.add(casts == null ? null : casts.get(field));
            seen.add(input.get(field));
            data = null;
            casts = null;
        }

        @Override
        public String ruleName() {
            return EVERY_VIEW_NAME;
        }

        @Override
        public boolean implicit() {
            return true;
        }

        /**
         * Lists, for each call, the value of the field in the data view, in the cast view and in
         * the input view; null for a view that was not set before the call.
         *
         * @return a copy of the values in order; never null
         */
        List<Object> seen() {
            return new ArrayList<>(seen);
        }
    }
}

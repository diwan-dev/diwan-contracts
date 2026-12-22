// --- about start ---
// desc: Small rule classes that the validation contract tests use as stand-in rules, with
// failure texts that are finished sentences naming the field and never the value.
// outline: Required, MaxLength, TextOnly, Counting, AwareProbe, CrossField, AfterMatch, Throwing,
// ReentrantProbe, Never, Failing, Nullable, Bail, IntegerType
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Holder of sample {@link ValidationRule} classes for the contract tests.
 *
 * <p>Thread safety: the holder is stateless; each nested rule keeps its own state and is used by
 * one thread at a time.
 */
public final class SampleRules {

    private static final int MAX_LENGTH = 5;

    private SampleRules() {
    }

    /** Implicit rule that fails when the value is null or an empty string. */
    public static final class Required implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            if (value == null || (value instanceof String && ((String) value).isEmpty())) {
                fail.fail("The " + attribute + " field is required.");
            }
        }

        @Override
        public String ruleName() {
            return "required";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    /** Rule that fails when a string is longer than five characters. */
    public static final class MaxLength implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            if (value == null) {
                return;
            }
            if (!(value instanceof String)) {
                fail.fail("The " + attribute + " field must be text.");
            } else if (((String) value).length() > MAX_LENGTH) {
                fail.fail("The " + attribute + " field must be at most " + MAX_LENGTH
                        + " characters.");
            }
        }

        @Override
        public String ruleName() {
            return "max";
        }
    }

    /** Rule that fails when a non-null value is not a string. */
    public static final class TextOnly implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            if (value != null && !(value instanceof String)) {
                fail.fail("The " + attribute + " field must be text.");
            }
        }

        @Override
        public String ruleName() {
            return "string";
        }
    }

    /** Rule that never fails and records every call it receives. */
    public static final class Counting implements ValidationRule {

        private int calls;
        private final List<String> attributes = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
            attributes.add(attribute);
            values.add(value);
        }

        @Override
        public String ruleName() {
            return "count";
        }

        /**
         * Returns how many times validate was called.
         *
         * @return the call count
         */
        public int calls() {
            return calls;
        }

        /**
         * Returns the attribute names seen, in call order.
         *
         * @return the attribute names, never null
         */
        public List<String> attributes() {
            return Collections.unmodifiableList(attributes);
        }

        /**
         * Returns the values seen, in call order.
         *
         * @return the values, never null
         */
        public List<Object> values() {
            return Collections.unmodifiableList(values);
        }
    }

    /** Rule that logs the aware callbacks and checks that the data it receives is read-only. */
    public static final class AwareProbe
            implements ValidationRule, DataAwareRule {

        /** Callback log, in call order. */
        public final List<String> log = new ArrayList<>();

        /** True when a put on the top-level data map threw UnsupportedOperationException. */
        public boolean topLevelRejected;

        /** True when a put on the first nested map threw UnsupportedOperationException. */
        public boolean nestedRejected;

        /** The data views given to setData, in call order, by identity. */
        public final List<Map<String, Object>> views = new ArrayList<>();

        private Map<String, Object> copy = new LinkedHashMap<>();

        @Override
        public void setData(Map<String, Object> data) {
            log.add("setData");
            views.add(data);
            copy = ReferencePaths.deepCopyMap(data);
            topLevelRejected = rejectsPut(data);
            for (Object value : data.values()) {
                if (value instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> nested = (Map<String, Object>) value;
                    nestedRejected = rejectsPut(nested);
                    break;
                }
            }
        }

        private static boolean rejectsPut(Map<String, Object> map) {
            try {
                map.put("x", 1);
                return false;
            } catch (UnsupportedOperationException e) {
                return true;
            }
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            log.add("validate:" + attribute);
        }

        @Override
        public String ruleName() {
            return "aware";
        }

        /**
         * Returns the deep copy of the data given to setData.
         *
         * @return the copy, never null
         */
        public Map<String, Object> copy() {
            return copy;
        }
    }

    /** Rule that reports its failure against the field named b. */
    public static final class CrossField implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            fail.fail("b", "The b field is not valid.");
        }

        @Override
        public String ruleName() {
            return "cross";
        }
    }

    /**
     * After rule that reads the whole input and fails against field {@code b} when {@code a} and
     * {@code b} differ.
     */
    public static final class AfterMatch implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            Map<?, ?> input = (Map<?, ?>) value;
            if (!Objects.equals(input.get("a"), input.get("b"))) {
                fail.fail("b", "The b field must match the a field.");
            }
        }

        @Override
        public String ruleName() {
            return "same_pair";
        }
    }

    /** Rule that counts its calls and throws a given exception on each one. */
    public static final class Throwing implements ValidationRule {

        private final Runnable thrower;
        private int calls;

        /**
         * Creates a rule that always throws the given runtime exception.
         *
         * @param toThrow the exception to throw from validate
         */
        public Throwing(RuntimeException toThrow) {
            final RuntimeException thrown = Objects.requireNonNull(toThrow, "toThrow");
            this.thrower = () -> {
                throw thrown;
            };
        }

        /**
         * Creates a rule that always throws the given error.
         *
         * @param toThrow the error to throw from validate
         */
        public Throwing(Error toThrow) {
            final Error thrown = Objects.requireNonNull(toThrow, "toThrow");
            this.thrower = () -> {
                throw thrown;
            };
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            calls++;
            thrower.run();
        }

        @Override
        public String ruleName() {
            return "throwing";
        }

        /**
         * Returns how many times validate was called.
         *
         * @return the call count
         */
        public int calls() {
            return calls;
        }
    }

    /** Rule that asks its validator for a result while the run is in progress. */
    public static final class ReentrantProbe implements ValidationRule {

        private Validator validator;
        private RuntimeException caught;

        /**
         * Gives the rule the validator to call during the run.
         *
         * @param validator the validator that runs this rule
         */
        public void attach(Validator validator) {
            this.validator = Objects.requireNonNull(validator, "validator");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            try {
                validator.fails();
            } catch (RuntimeException e) {
                caught = e;
            }
        }

        @Override
        public String ruleName() {
            return "reentrant";
        }

        /**
         * Returns the exception the result call threw inside validate.
         *
         * @return the exception, or null when the call did not throw
         */
        public RuntimeException caught() {
            return caught;
        }
    }

    /** Rule that never fails. */
    public static final class Never implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
        }

        @Override
        public String ruleName() {
            return "never";
        }
    }

    /** Rule that always fails with a given message. */
    public static final class Failing implements ValidationRule {

        private final String name;
        private final String message;

        /**
         * Creates a rule that always fails.
         *
         * @param name the rule name
         * @param message the failure message
         */
        public Failing(String name, String message) {
            this.name = Objects.requireNonNull(name, "name");
            this.message = Objects.requireNonNull(message, "message");
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            fail.fail(message);
        }

        @Override
        public String ruleName() {
            return name;
        }
    }

    /** Rule that never fails and accepts a present null at its path. */
    public static final class Nullable implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
        }

        @Override
        public String ruleName() {
            return "nullable";
        }

        @Override
        public boolean allowsNull() {
            return true;
        }
    }

    /** Rule that never fails and stops its path at the first failure there. */
    public static final class Bail implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
        }

        @Override
        public String ruleName() {
            return "bail";
        }

        @Override
        public boolean stopsOnFailure() {
            return true;
        }
    }

    /** Type rule that casts digit text to an {@link Integer} and fails on anything else. */
    public static final class IntegerType implements TypeRule<Integer> {

        private final boolean implicit;
        private int calls;

        /**
         * Creates the type rule.
         *
         * @param implicit whether the rule is implicit
         */
        public IntegerType(boolean implicit) {
            this.implicit = implicit;
        }

        @Override
        public Integer cast(String attribute, Object value, Failures fail) {
            calls++;
            if (value instanceof String && ((String) value).matches("[0-9]{1,9}")) {
                return Integer.valueOf((String) value);
            }
            fail.fail("The " + attribute + " field must be a whole number.");
            return null;
        }

        @Override
        public String ruleName() {
            return "integer";
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        /**
         * Returns how many times cast was called.
         *
         * @return the call count
         */
        public int calls() {
            return calls;
        }
    }
}

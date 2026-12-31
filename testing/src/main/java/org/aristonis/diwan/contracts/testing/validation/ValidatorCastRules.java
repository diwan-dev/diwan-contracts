// --- about start ---
// desc: The sample field-aware rules and shared assertion of the checks of the cast values a rule
//   reads, and the rule that reads another field for a missing one.
// outline: ValidatorCastRules, expectRead, Swallowing, ThrowingCast, AwareCast, BothKinds,
//   CrossAsking, Peeking
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.TypeRule;

/**
 * The sample rules of the cast value checks, with the assertion those checks share. The rule that
 * only reads one path is in {@link ValidatorStopRules}, and the plain type rules are in
 * {@link ValidatorRules}. The rule that reads another field during {@code validateMissing} is
 * here too.
 *
 * <p>No rule keeps a {@link FieldValues} view or a {@link Failures} sink after the method that
 * received it returns.
 *
 * <p>Thread safety: not thread-safe; the rules keep plain counters, and a check uses each
 * instance from one thread.
 */
final class ValidatorCastRules {

    private static final String SWALLOW_NAME = "kit_swallow";
    private static final String BOTH_NAME = "kit_both_kinds";
    private static final String CROSS_NAME = "kit_cross_ask";
    private static final String THROWING_CAST_NAME = "kit_throwing_cast";
    private static final String AWARE_CAST_NAME = "kit_aware_cast";
    private static final String PEEK_NAME = "kit_peek";

    private ValidatorCastRules() {}

    /**
     * Fails the check unless an asking rule read exactly the expected answers.
     *
     * @param what the case checked, named in the failure message; not null
     * @param rule the asking rule
     * @param answers for each expected call, the answer of {@code hasCast} and then the value of
     *     {@code getCast}
     * @throws AssertionError if the answers differ
     */
    static void expectRead(String what, ValidatorStopRules.Asking rule, Object... answers) {
        Verify.isTrue(Arrays.asList(answers).equals(rule.found()),
                what + ": the view gave a wrong answer of hasCast or getCast");
    }

    /**
     * A field-aware rule that asks twice for the cast value of one path and once for another,
     * catching whatever is thrown, and then either returns or throws an exception of its own.
     */
    static final class Swallowing implements FieldAwareRule {

        private final String path;
        private final String other;
        private final boolean throwsAfter;
        private final boolean implicit;
        private int refused;

        /**
         * Builds the swallowing rule.
         *
         * @param path the path the rule asks for twice; not null
         * @param other the path the rule asks for last; not null
         * @param throwsAfter whether the rule throws a {@link ValidatorRules.KitFault} of its
         *     own after asking, instead of returning
         */
        Swallowing(String path, String other, boolean throwsAfter) {
            this(path, other, throwsAfter, false);
        }

        private Swallowing(String path, String other, boolean throwsAfter, boolean implicit) {
            this.implicit = implicit;
            this.path = Objects.requireNonNull(path, "path");
            this.other = Objects.requireNonNull(other, "other");
            this.throwsAfter = throwsAfter;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            swallow(() -> fields.hasCast(path));
            swallow(() -> fields.getCast(path));
            swallow(() -> fields.getCast(other));
            if (throwsAfter) {
                throw new ValidatorRules.KitFault();
            }
        }

        private void swallow(Runnable ask) {
            try {
                ask.run();
            } catch (VirtualMachineError fatal) {
                throw fatal;
            } catch (Throwable thrown) {
                refused++;
            }
        }

        /**
         * Builds a rule like this one that also runs on a missing input, where the default
         * {@code validateMissing} makes it ask.
         *
         * @return a new implicit rule that asks for the same paths; never null
         */
        Swallowing implicitly() {
            return new Swallowing(path, other, throwsAfter, true);
        }

        @Override
        public boolean implicit() {
            return implicit;
        }

        @Override
        public String ruleName() {
            return SWALLOW_NAME;
        }

        /**
         * Tells how many of the asks threw.
         *
         * @return the number of caught throwables
         */
        int refused() {
            return refused;
        }
    }

    /** A type rule whose cast throws the one object of a {@link ValidatorRules.Throwing} rule. */
    static final class ThrowingCast implements TypeRule<Object> {

        private final ValidatorRules.Throwing thrower;

        /**
         * Builds the throwing cast.
         *
         * @param thrower the rule that counts the casts and throws; not null
         */
        ThrowingCast(ValidatorRules.Throwing thrower) {
            this.thrower = Objects.requireNonNull(thrower, "thrower");
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            thrower.validate(attribute, value, fail);
            return value;
        }

        @Override
        public String ruleName() {
            return THROWING_CAST_NAME;
        }
    }

    /** A type rule that is also field-aware; it casts every value to a fixed marker. */
    static final class AwareCast implements TypeRule<Object>, FieldAwareRule {

        private final Object marker;
        private int views;
        private int calls;

        /**
         * Builds the field-aware type rule.
         *
         * @param marker the value every cast returns; may be null
         */
        AwareCast(Object marker) {
            this.marker = marker;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            calls++;
            return marker;
        }

        // The three methods below are never called on a type rule; the count shows that one was.
        @Override
        public void validate(String attribute, Object value, Failures fail) {
            views++;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            views++;
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            views++;
        }

        @Override
        public String ruleName() {
            return AWARE_CAST_NAME;
        }

        /**
         * Tells how often a method other than {@code cast} ran.
         *
         * @return the number of such calls
         */
        int views() {
            return views;
        }

        /**
         * Tells how often the rule ran.
         *
         * @return the number of calls to {@code cast}
         */
        int calls() {
            return calls;
        }
    }

    /**
     * An implicit field-aware rule that never fails and reads both kinds of value of one path in
     * every call.
     */
    static final class BothKinds implements FieldAwareRule {

        private final String path;
        private final List<Object> found = new ArrayList<>();

        /**
         * Builds the rule.
         *
         * @param path the path the rule reads; not null
         */
        BothKinds(String path) {
            this.path = Objects.requireNonNull(path, "path");
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            found.add(fields.has(path));
            found.add(fields.get(path));
            found.add(fields.hasCast(path));
            found.add(fields.getCast(path));
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return BOTH_NAME;
        }

        /**
         * Lists what the rule read.
         *
         * @return a copy holding, for each call, the answers of {@code has}, {@code get},
         *     {@code hasCast} and {@code getCast}; never null
         */
        List<Object> found() {
            return new ArrayList<>(found);
        }
    }

    /**
     * An implicit field-aware rule that never fails and, for one of two fields, reads the cast
     * value of the other one, told apart by its input value.
     */
    static final class CrossAsking implements FieldAwareRule {

        private final Object firstValue;
        private final String firstPath;
        private final String secondPath;
        private final List<Object> found = new ArrayList<>();

        /**
         * Builds the rule.
         *
         * @param firstValue the input value of the first field; not null
         * @param firstPath the path of the first field; not null
         * @param secondPath the path of the second field; not null
         */
        CrossAsking(Object firstValue, String firstPath, String secondPath) {
            this.firstValue = Objects.requireNonNull(firstValue, "firstValue");
            this.firstPath = Objects.requireNonNull(firstPath, "firstPath");
            this.secondPath = Objects.requireNonNull(secondPath, "secondPath");
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            found.add(fields.getCast(firstValue.equals(value) ? secondPath : firstPath));
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return CROSS_NAME;
        }

        /**
         * Lists the cast values the rule read.
         *
         * @return a copy of the values in call order; never null
         */
        List<Object> found() {
            return new ArrayList<>(found);
        }
    }

    /**
     * An implicit field-aware rule that never fails and, during each {@code validateMissing}
     * call, reads the input value and the cast value of another field.
     */
    static final class Peeking implements FieldAwareRule {

        private final String other;
        private Object input;
        private Object cast;
        private int calls;

        /**
         * Builds the peeking rule.
         *
         * @param other the path of the field the rule reads; not null
         */
        Peeking(String other) {
            this.other = Objects.requireNonNull(other, "other");
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            // Only the call for a missing field reads the view.
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            calls++;
            input = fields.get(other);
            cast = fields.getCast(other);
        }

        @Override
        public String ruleName() {
            return PEEK_NAME;
        }

        @Override
        public boolean implicit() {
            return true;
        }

        /**
         * Tells how often the rule was called for a missing field.
         *
         * @return the number of calls to {@code validateMissing}
         */
        int calls() {
            return calls;
        }

        /**
         * Gives the input value the rule read.
         *
         * @return the input value of the other field, or null before a call for a missing field
         */
        Object input() {
            return input;
        }

        /**
         * Gives the cast value the rule read.
         *
         * @return the cast value of the other field, or null before a call for a missing field
         */
        Object cast() {
            return cast;
        }
    }
}

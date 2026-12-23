// --- about start ---
// desc: The sample rules and shared assertion of the checks of the cast values a cast-aware rule
//   reads, and the rule that reads both views for a missing field.
// outline: ValidatorCastRules, expectRead, Swallowing, ThrowingCast, AwareCast, NullAsking,
//   Peeking
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.CastAwareRule;
import org.aristonis.diwan.contracts.validation.CastValues;
import org.aristonis.diwan.contracts.validation.DataAwareRule;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * The sample rules of the cast value checks, with the assertion those checks share. The rule that
 * only reads one path is in {@link ValidatorStopRules}, and the plain type rules are in
 * {@link ValidatorRules}. The rule that reads both views during {@code validateMissing} is here
 * too.
 *
 * <p>No rule keeps a {@link Failures} sink after the method that received it returns.
 *
 * <p>Thread safety: not thread-safe; the rules keep plain counters, and a check uses each
 * instance from one thread.
 */
final class ValidatorCastRules {

    private static final String SWALLOW_NAME = "kit_swallow";
    private static final String NULL_NAME = "kit_ask_null";
    private static final String THROWING_CAST_NAME = "kit_throwing_cast";
    private static final String AWARE_CAST_NAME = "kit_aware_cast";
    private static final String PEEK_NAME = "kit_peek";

    private ValidatorCastRules() {}

    /**
     * Fails the check unless an asking rule read exactly the expected answers.
     *
     * @param what the case checked, named in the failure message; not null
     * @param rule the asking rule
     * @param answers for each expected call, the answer of {@code has} and then the value of
     *     {@code get}
     * @throws AssertionError if the answers differ, or the rule was given no view
     */
    static void expectRead(String what, ValidatorStopRules.Asking rule, Object... answers) {
        Verify.isTrue(Arrays.asList(answers).equals(rule.found()),
                what + ": the cast values gave a wrong answer of has or get");
    }

    /**
     * A cast-aware rule that asks twice for one path, catching whatever is thrown, and then
     * either returns or throws an exception of its own.
     */
    static final class Swallowing implements ValidationRule, CastAwareRule {

        private final String path;
        private final String other;
        private final boolean throwsAfter;
        private final boolean implicit;
        private CastValues casts;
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
        public void setCasts(CastValues casts) {
            this.casts = casts;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            if (casts == null) {
                return;
            }
            swallow(() -> casts.has(path));
            swallow(() -> casts.get(path));
            swallow(() -> casts.get(other));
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

    /** A type rule that is also cast-aware; it casts every value to a fixed marker. */
    static final class AwareCast implements TypeRule<Object>, CastAwareRule {

        private final Object marker;
        private int views;
        private int calls;

        /**
         * Builds the cast-aware type rule.
         *
         * @param marker the value every cast returns; may be null
         */
        AwareCast(Object marker) {
            this.marker = marker;
        }

        @Override
        public void setCasts(CastValues casts) {
            views++;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            calls++;
            return marker;
        }

        @Override
        public String ruleName() {
            return AWARE_CAST_NAME;
        }

        /**
         * Tells how often the rule was given a view.
         *
         * @return the number of calls to {@code setCasts}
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

    /** A cast-aware rule that asks for a null path and counts the refusals. */
    static final class NullAsking implements ValidationRule, CastAwareRule {

        private CastValues casts;
        private int refused;

        @Override
        public void setCasts(CastValues casts) {
            this.casts = casts;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            if (casts == null) {
                return;
            }
            refuse(() -> casts.has(null));
            refuse(() -> casts.get(null));
        }

        private void refuse(Runnable ask) {
            try {
                ask.run();
            } catch (NullPointerException expected) {
                refused++;
            }
        }

        @Override
        public String ruleName() {
            return NULL_NAME;
        }

        /**
         * Tells how many of the two asks threw a {@link NullPointerException}.
         *
         * @return the number of refusals
         */
        int refused() {
            return refused;
        }
    }

    /**
     * An implicit data-aware and cast-aware rule that never fails and, during each
     * {@code validateMissing} call, reads the input value and the cast value of another field.
     */
    static final class Peeking implements ValidationRule, DataAwareRule, CastAwareRule {

        private final String other;
        private Map<String, Object> data;
        private CastValues casts;
        private boolean hadData;
        private boolean hadCasts;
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
        public void setData(Map<String, Object> data) {
            this.data = data;
        }

        @Override
        public void setCasts(CastValues casts) {
            this.casts = casts;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            // Only the call for a missing field reads the views.
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            calls++;
            hadData = data != null;
            hadCasts = casts != null;
            input = hadData ? data.get(other) : null;
            cast = hadCasts ? casts.get(other) : null;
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
         * Tells whether the data view was set at the last {@code validateMissing} call.
         *
         * @return true if {@code setData} had given a view by then
         */
        boolean hadData() {
            return hadData;
        }

        /**
         * Tells whether the cast values were set at the last {@code validateMissing} call.
         *
         * @return true if {@code setCasts} had given a view by then
         */
        boolean hadCasts() {
            return hadCasts;
        }

        /**
         * Gives the input value the rule read from the data view.
         *
         * @return the value of the other field, or null when there was no view
         */
        Object input() {
            return input;
        }

        /**
         * Gives the cast value the rule read.
         *
         * @return the cast value of the other field, or null when there was no view
         */
        Object cast() {
            return cast;
        }
    }
}

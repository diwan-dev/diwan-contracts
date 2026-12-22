// --- about start ---
// desc: Test-only broken validators for the cast value checks: when a field is cast, what has and
//   get answer, what becomes of errors and throws, and who is given the view.
// outline: BrokenCasts, cases, OnDemandAware, CastsAgainAtTurn, HasOnlyTypedPaths,
// FailedCastHasValue, RecastsNull, CastsAllowedNull, FirstListDecides,
// RecordsCastErrorsWhenAsked, FlushesHeldErrors, SwallowsCastThrow, ReturnsLiveValues,
// ReadsPathAsSplit, SetsCastsOnTypeRule, Held, Discard
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.CastAwareRule;
import org.aristonis.diwan.contracts.validation.CastValues;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * Broken variants of the reference validator whose defect is in the cast values a cast-aware rule
 * reads.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * the view or of a cast.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenCasts {

    private BrokenCasts() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        addCastCases(cases);
        addViewCases(cases);
        return cases;
    }

    private static void addCastCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "CastsAgainAtTurn",
                        new ReferenceFactory(CastsAgainAtTurn::new),
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.pathWithoutTypeRuleGivesInput",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.casts.lastListDecides",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.neverSetOnTypeRules"));
        cases.add(
                new BrokenCase<>(
                        "RecastsNull",
                        new ReferenceFactory(RecastsNull::new),
                        "validator.casts.missingAndFailedHaveNoValue"));
        cases.add(
                new BrokenCase<>(
                        "CastsAllowedNull",
                        new ReferenceFactory(CastsAllowedNull::new),
                        "validator.casts.allowsNullIsNotCast"));
        cases.add(
                new BrokenCase<>(
                        "RecordsCastErrorsWhenAsked",
                        new ReferenceFactory(RecordsCastErrorsWhenAsked::new),
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops"));
        cases.add(
                new BrokenCase<>(
                        "FlushesHeldErrors",
                        new ReferenceFactory(FlushesHeldErrors::new),
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops"));
        cases.add(
                new BrokenCase<>(
                        "SwallowsCastThrow",
                        new ReferenceFactory(SwallowsCastThrow::new),
                        "validator.casts.castThrowEndsRun"));
        cases.add(
                new BrokenCase<>(
                        "SetsCastsOnTypeRule",
                        new ReferenceFactory(SetsCastsOnTypeRule::new),
                        "validator.casts.neverSetOnTypeRules"));
    }

    private static void addViewCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "HasOnlyTypedPaths",
                        new ReferenceFactory(HasOnlyTypedPaths::new),
                        "validator.casts.pathWithoutTypeRuleGivesInput",
                        "validator.casts.allowsNullIsNotCast",
                        "validator.casts.valuesAreReadOnly",
                        "validator.casts.pathGrammar"));
        cases.add(
                new BrokenCase<>(
                        "FailedCastHasValue",
                        new ReferenceFactory(FailedCastHasValue::new),
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops"));
        cases.add(
                new BrokenCase<>(
                        "FirstListDecides",
                        new ReferenceFactory(FirstListDecides::new),
                        "validator.casts.lastListDecides"));
        cases.add(
                new BrokenCase<>(
                        "ReturnsLiveValues",
                        new ReferenceFactory(ReturnsLiveValues::new),
                        "validator.casts.valuesAreReadOnly"));
        cases.add(
                new BrokenCase<>(
                        "ReadsPathAsSplit",
                        new ReferenceFactory(ReadsPathAsSplit::new),
                        "validator.casts.pathGrammar"));
    }

    /** Tells apart a cast made for the view from a cast made at the turn of its type rule. */
    private abstract static class OnDemandAware extends ReferenceValidator {

        private boolean isAsking;

        OnDemandAware(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        /**
         * Runs a cast the view asked for.
         *
         * @param rule the type rule
         * @param path the concrete data path
         * @param value the input value
         * @param failures the sink that holds the failures until the turn
         * @return the cast value
         */
        abstract Object castAsked(
                TypeRule<?> rule, String path, Object value, Failures failures);

        final boolean isAsking() {
            return isAsking;
        }

        final Object cast(TypeRule<?> rule, String path, Object value, Failures failures) {
            return super.callTypeRule(rule, path, value, failures);
        }

        @Override
        protected Object callTypeRule(
                TypeRule<?> rule, String path, Object value, Failures failures) {
            return isAsking
                    ? castAsked(rule, path, value, failures)
                    : cast(rule, path, value, failures);
        }

        @Override
        protected boolean castHas(String path) {
            isAsking = true;
            try {
                return super.castHas(path);
            } finally {
                isAsking = false;
            }
        }

        @Override
        protected Object castGet(String path) {
            isAsking = true;
            try {
                return super.castGet(path);
            } finally {
                isAsking = false;
            }
        }
    }

    /** Casts a field again at the turn of its type rule when the view has already cast it. */
    private static final class CastsAgainAtTurn extends OnDemandAware {

        private final Map<TypeRule<?>, Set<String>> asked = new IdentityHashMap<>();

        CastsAgainAtTurn(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        Object castAsked(TypeRule<?> rule, String path, Object value, Failures failures) {
            asked.computeIfAbsent(rule, key -> new HashSet<>()).add(path);
            return cast(rule, path, value, failures);
        }

        @Override
        protected void castAtPath(String path, TypeRule<?> rule, Map<String, Object> listCasts,
                Set<String> failedPaths) {
            if (asked.getOrDefault(rule, Set.of()).contains(path)) {
                cast(rule, path, lookup(path), new Discard());
            }
            super.castAtPath(path, rule, listCasts, failedPaths);
        }
    }

    /** Does not remember a null cast, so reading it casts the field again. */
    private static final class RecastsNull extends ReferenceValidator {

        RecastsNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object castGet(String path) {
            Object found = super.castGet(path);
            if (found == null && super.castHas(path)) {
                Optional<List<ValidationRule>> list = typeListFor(path);
                if (list.isPresent()) {
                    for (ValidationRule rule : list.get()) {
                        if (rule instanceof TypeRule<?>) {
                            callTypeRule((TypeRule<?>) rule, path, lookup(path), new Discard());
                        }
                    }
                }
            }
            return found;
        }
    }

    /** Lets the view cast a present null that a rule of the path allows. */
    private static final class CastsAllowedNull extends ReferenceValidator {

        CastsAllowedNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean isTypeRuleCalled(String path, TypeRule<?> rule) {
            return true;
        }
    }

    /** Records the failures of a cast made for the view at once, and not again at the turn. */
    private static final class RecordsCastErrorsWhenAsked extends OnDemandAware {

        private final Set<Held> recordedEarly = new HashSet<>();

        RecordsCastErrorsWhenAsked(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        Object castAsked(TypeRule<?> rule, String path, Object value, Failures failures) {
            return cast(rule, path, value, new Failures() {
                @Override
                public void fail(String message) {
                    fail(path, message);
                }

                @Override
                public void fail(String attribute, String message) {
                    failures.fail(attribute, message);
                    recordedEarly.add(new Held(attribute, message, rule));
                    recordFailure(attribute, message, rule);
                }
            });
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            if (!isAsking() && recordedEarly.remove(new Held(field, text, rule))) {
                return;
            }
            super.recordFailure(field, text, rule);
        }
    }

    /** Records at the end of the run the held failures of a cast whose turn never came. */
    private static final class FlushesHeldErrors extends OnDemandAware {

        private final List<Held> pending = new ArrayList<>();

        FlushesHeldErrors(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        Object castAsked(TypeRule<?> rule, String path, Object value, Failures failures) {
            return cast(rule, path, value, new Failures() {
                @Override
                public void fail(String message) {
                    fail(path, message);
                }

                @Override
                public void fail(String attribute, String message) {
                    failures.fail(attribute, message);
                    pending.add(new Held(attribute, message, rule));
                }
            });
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            pending.remove(new Held(field, text, rule));
            super.recordFailure(field, text, rule);
        }

        @Override
        protected void runAfterRules() {
            super.runAfterRules();
            for (Held held : new ArrayList<>(pending)) {
                recordFailure(held.field, held.text, held.rule);
            }
        }
    }

    /** Lets a rule that catches the throw of a cast keep the run going. */
    private static final class SwallowsCastThrow extends ReferenceValidator {

        SwallowsCastThrow(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void rethrowCastFault() {
            // the defect: the fault of a cast is not thrown again after the asking rule
        }
    }

    /** Gives the view to a cast-aware type rule. */
    private static final class SetsCastsOnTypeRule extends ReferenceValidator {

        SetsCastsOnTypeRule(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void attachCasts(ValidationRule rule) {
            if (!(rule instanceof CastAwareRule && rule instanceof TypeRule<?>)) {
                super.attachCasts(rule);
                return;
            }
            ((CastAwareRule) rule).setCasts(new CastValues() {
                @Override
                public boolean has(String path) {
                    return castHas(path);
                }

                @Override
                public Object get(String path) {
                    return castGet(path);
                }
            });
        }
    }

    /** Answers that a path without a type rule names no value. */
    private static final class HasOnlyTypedPaths extends ReferenceValidator {

        HasOnlyTypedPaths(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean castHas(String path) {
            return typeListFor(path).isPresent() && super.castHas(path);
        }
    }

    /** Answers that a failed cast has a value. */
    private static final class FailedCastHasValue extends ReferenceValidator {

        FailedCastHasValue(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean castHas(String path) {
            return super.castHas(path)
                    || namesPath(path) && present(path) && typeListFor(path).isPresent();
        }
    }

    /** Takes the cast of the first typed list that reaches a path, not the last. */
    private static final class FirstListDecides extends ReferenceValidator {

        FirstListDecides(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Optional<List<ValidationRule>> typeListFor(String path) {
            for (List<ValidationRule> list : listsAt(path)) {
                for (ValidationRule rule : list) {
                    if (rule instanceof TypeRule<?>
                            && isTypeRuleCalled(path, (TypeRule<?>) rule)) {
                        return Optional.of(list);
                    }
                }
            }
            return Optional.empty();
        }
    }

    /** Hands out the very maps and lists it holds. */
    private static final class ReturnsLiveValues extends ReferenceValidator {

        ReturnsLiveValues(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object viewValue(Object value) {
            return value;
        }
    }

    /** Looks up any path it is asked, without checking its segments. */
    private static final class ReadsPathAsSplit extends ReferenceValidator {

        ReadsPathAsSplit(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean namesPath(String path) {
            return true;
        }
    }

    /** One failure of a cast, equal to another with the same field, text and rule object. */
    private static final class Held {

        private final String field;
        private final String text;
        private final ValidationRule rule;

        Held(String field, String text, ValidationRule rule) {
            this.field = field;
            this.text = text;
            this.rule = rule;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Held)) {
                return false;
            }
            Held that = (Held) other;
            return field.equals(that.field) && text.equals(that.text) && rule == that.rule;
        }

        @Override
        public int hashCode() {
            return Objects.hash(field, text, System.identityHashCode(rule));
        }
    }

    /** A sink for a cast whose failures are of no use. */
    private static final class Discard implements Failures {

        @Override
        public void fail(String message) {
            // the defect's extra cast reports nothing
        }

        @Override
        public void fail(String attribute, String message) {
            // the defect's extra cast reports nothing
        }
    }
}

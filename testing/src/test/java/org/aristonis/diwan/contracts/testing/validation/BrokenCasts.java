// --- about start ---
// desc: Test-only broken validators for the cast value checks: when a field is cast, what hasCast
//   and getCast answer, what becomes of errors and throws, and who is given the view.
// outline: BrokenCasts, cases, textOf, OnDemandAware, CastsAgainAtTurn,
// HasOnlyTypedPaths, FailedCastHasValue, RecastsNull, CastsAllowedNull, FirstListDecides,
// RecordsCastErrorsWhenAsked, FlushesHeldErrors, SwallowsCastThrow, ReturnsLiveValues,
// TypeRuleSeesViewToo, CastPathsIgnoreStars, CastStarsFilledByText,
// MistakenCastPathReadsMissing, CastPathsReadInsideParentCast, Held, Discard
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
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.FieldValues;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;

/**
 * Broken variants of the reference validator whose defect is in the cast values a field-aware
 * rule reads.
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
                        "validator.casts.typeRuleGetsNoView",
                        "validator.casts.starReadsTheSameItem"));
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
                        "validator.casts.errorsDiscardedWhenRunStops",
                        "validator.report.heldCastFailureKeepsMessageKey"));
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
                        "TypeRuleSeesViewToo",
                        new ReferenceFactory(TypeRuleSeesViewToo::new),
                        "validator.casts.typeRuleGetsNoView",
                        "validator.fields.typeRuleStillCast"));
    }

    private static void addViewCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "HasOnlyTypedPaths",
                        new ReferenceFactory(HasOnlyTypedPaths::new),
                        "validator.casts.pathWithoutTypeRuleGivesInput",
                        "validator.casts.allowsNullIsNotCast",
                        "validator.casts.valuesAreReadOnly",
                        "validator.casts.pathGrammar",
                        "validator.casts.starReadsTheSameItem",
                        "validator.fields.afterRuleReadsPlainNames"));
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
                        "CastPathsIgnoreStars",
                        new ReferenceFactory(CastPathsIgnoreStars::new),
                        "validator.casts.starReadsTheSameItem",
                        "validator.casts.castThrowEndsRun",
                        "validator.fields.mistakenPathThrows",
                        "validator.fields.afterRuleReadsPlainNames"));
        cases.add(
                new BrokenCase<>(
                        "CastStarsFilledByText",
                        new ReferenceFactory(CastStarsFilledByText::new),
                        "validator.casts.starReadsTheSameItem",
                        "validator.fields.listAndMapNamedByText"));
        cases.add(
                new BrokenCase<>(
                        "MistakenCastPathReadsMissing",
                        new ReferenceFactory(MistakenCastPathReadsMissing::new),
                        "validator.fields.mistakenPathThrows",
                        "validator.fields.afterRuleReadsPlainNames"));
        cases.add(
                new BrokenCase<>(
                        "CastPathsReadInsideParentCast",
                        new ReferenceFactory(CastPathsReadInsideParentCast::new),
                        "validator.casts.pathWithoutTypeRuleGivesInput"));
    }

    private static String textOf(List<ReferenceValidator.Segment> field) {
        return field.stream()
                .map(segment -> String.valueOf(segment.key()))
                .collect(Collectors.joining("."));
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
        protected boolean castHas(List<Segment> field) {
            isAsking = true;
            try {
                return super.castHas(field);
            } finally {
                isAsking = false;
            }
        }

        @Override
        protected Object castGet(List<Segment> field) {
            isAsking = true;
            try {
                return super.castGet(field);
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
        protected Object castGet(List<Segment> field) {
            Object found = super.castGet(field);
            if (found == null && super.castHas(field)) {
                String path = textOf(field);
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

                @Override
                public void fail(
                        String message, String messageKey, Map<String, String> parameters) {
                    fail(path, message, messageKey, parameters);
                }

                @Override
                public void fail(
                        String attribute,
                        String message,
                        String messageKey,
                        Map<String, String> parameters) {
                    failures.fail(attribute, message, messageKey, parameters);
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

    /** Calls a field-aware type rule through its method with the view, then casts as it should. */
    private static final class TypeRuleSeesViewToo extends ReferenceValidator {

        TypeRuleSeesViewToo(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object callTypeRule(
                TypeRule<?> rule, String path, Object value, Failures failures) {
            if (rule instanceof FieldAwareRule) {
                ((FieldAwareRule) rule).validate(path, value,
                        fieldValues(rule, new RulePlace("", List.of())), failures);
            }
            return super.callTypeRule(rule, path, value, failures);
        }
    }

    /** Answers that a path without a type rule names no value. */
    private static final class HasOnlyTypedPaths extends ReferenceValidator {

        HasOnlyTypedPaths(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean castHas(List<Segment> field) {
            return typeListFor(textOf(field)).isPresent() && super.castHas(field);
        }
    }

    /** Answers that a failed cast has a value. */
    private static final class FailedCastHasValue extends ReferenceValidator {

        FailedCastHasValue(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected FieldValues fieldValues(ValidationRule rule, RulePlace place) {
            return new Forwarding(super.fieldValues(rule, place)) {
                @Override
                public boolean hasCast(String path) {
                    return super.hasCast(path) || super.has(path);
                }
            };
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

    /** Reads a star path of the cast methods as written, so it names no item. */
    private static final class CastPathsIgnoreStars extends ReferenceValidator {

        CastPathsIgnoreStars(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected FieldValues fieldValues(ValidationRule rule, RulePlace place) {
            return new Forwarding(super.fieldValues(rule, place)) {
                @Override
                public boolean hasCast(String path) {
                    return !path.contains("*") && super.hasCast(path);
                }

                @Override
                public Object getCast(String path) {
                    return path.contains("*") ? null : super.getCast(path);
                }
            };
        }
    }

    /** Fills the field of a cast with the text of each item key, split at its dots. */
    private static final class CastStarsFilledByText extends ReferenceValidator {

        CastStarsFilledByText(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean castHas(List<Segment> field) {
            return super.castHas(byText(field));
        }

        @Override
        protected Object castGet(List<Segment> field) {
            return super.castGet(byText(field));
        }

        private static List<Segment> byText(List<Segment> field) {
            List<Segment> split = new ArrayList<>();
            for (Segment segment : field) {
                if (segment.isPosition()) {
                    split.add(segment);
                } else {
                    for (String part : String.valueOf(segment.key()).split("\\.", -1)) {
                        split.add(new Segment(part, false));
                    }
                }
            }
            return split;
        }
    }

    /** Takes a mistaken path of the cast methods for a missing field. */
    private static final class MistakenCastPathReadsMissing extends ReferenceValidator {

        MistakenCastPathReadsMissing(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected FieldValues fieldValues(ValidationRule rule, RulePlace place) {
            return new Forwarding(super.fieldValues(rule, place)) {
                @Override
                public boolean hasCast(String path) {
                    try {
                        return super.hasCast(path);
                    } catch (IllegalArgumentException
                            | DiwanContractsValidationRuleMisplacedException mistake) {
                        return false;
                    }
                }

                @Override
                public Object getCast(String path) {
                    try {
                        return super.getCast(path);
                    } catch (IllegalArgumentException
                            | DiwanContractsValidationRuleMisplacedException mistake) {
                        return null;
                    }
                }
            };
        }
    }

    /** Looks a child of a field with a type rule up in the cast value of that field. */
    private static final class CastPathsReadInsideParentCast extends ReferenceValidator {

        CastPathsReadInsideParentCast(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object castGet(List<Segment> field) {
            if (field.size() == 2 && !typeListFor(textOf(field)).isPresent()) {
                Object parent = super.castGet(field.subList(0, 1));
                Object key = field.get(1).key();
                if (parent instanceof Map<?, ?> && ((Map<?, ?>) parent).containsKey(key)) {
                    return ((Map<?, ?>) parent).get(key);
                }
            }
            return super.castGet(field);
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

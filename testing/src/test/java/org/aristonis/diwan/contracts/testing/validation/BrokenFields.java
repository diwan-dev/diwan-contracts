// --- about start ---
// desc: Test-only broken validators that get the calls or the input view of a field-aware rule
// wrong.
// outline: BrokenFields, cases, Forwarding, CallsPlainMethods, MissingAsNullValue,
// PresentNullReadsMissing, ViewGivesCastValues, StarReadsFirstItem, SplitsDottedKeys,
// StarsFromFirstList, TextKeyNamesNoPosition, AcceptsMistakenPath, LeaksKeyInMessage,
// AfterRuleKeepsStars, MutableViewValues, TypeRuleGetsViewCall, FieldAwareWithoutCasts,
// DropsViewFailures, CastPathGivesInput, CastPathCallsPlain, StarsFromTheRight,
// ParsesPositionsLoosely, NoFailures
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldAwareRule;
import org.aristonis.diwan.contracts.validation.InputValues;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferencePaths;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * The broken variants of the reference validator that get the calls of a field-aware rule or the
 * answers of its view wrong.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * a run, and is built through a {@link ReferenceFactory}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenFields {

    private static final String CALLS = "validator.fields.callsCarryTheView";
    private static final String PRESENT_NULL = "validator.fields.presentNullToldFromMissing";
    private static final String INPUT_VALUES = "validator.fields.inputValuesNotCast";
    private static final String SAME_ITEM = "validator.fields.starReadsTheSameItem";
    private static final String DOTTED_KEY = "validator.fields.starKeepsADottedKey";
    private static final String HOLDING_LIST = "validator.fields.starFollowsTheHoldingList";
    private static final String BY_TEXT = "validator.fields.listAndMapNamedByText";
    private static final String MISTAKEN = "validator.fields.mistakenPathThrows";
    private static final String AFTER = "validator.fields.afterRuleReadsPlainNames";
    private static final String READ_ONLY = "validator.fields.valuesAreReadOnly";
    private static final String TYPE_RULE = "validator.fields.typeRuleStillCast";
    private static final String OTHER_VIEWS = "validator.fields.otherViewsStillReachTheRule";

    private BrokenFields() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(broken("CallsPlainMethods", CallsPlainMethods::new, CALLS, PRESENT_NULL,
                INPUT_VALUES, SAME_ITEM, DOTTED_KEY, HOLDING_LIST, BY_TEXT, MISTAKEN, AFTER,
                READ_ONLY, OTHER_VIEWS));
        cases.add(broken("MissingAsNullValue", MissingAsNullValue::new, CALLS));
        cases.add(broken("PresentNullReadsMissing", PresentNullReadsMissing::new, PRESENT_NULL));
        cases.add(broken("ViewGivesCastValues", ViewGivesCastValues::new, INPUT_VALUES,
                OTHER_VIEWS));
        cases.add(broken("StarReadsFirstItem", StarReadsFirstItem::new, SAME_ITEM));
        cases.add(broken("SplitsDottedKeys", SplitsDottedKeys::new, DOTTED_KEY));
        cases.add(broken("StarsFromFirstList", StarsFromFirstList::new, HOLDING_LIST));
        cases.add(broken("TextKeyNamesNoPosition", TextKeyNamesNoPosition::new, BY_TEXT));
        cases.add(broken("AcceptsMistakenPath", AcceptsMistakenPath::new, MISTAKEN, AFTER));
        cases.add(broken("LeaksKeyInMessage", LeaksKeyInMessage::new, MISTAKEN));
        cases.add(broken("AfterRuleKeepsStars", AfterRuleKeepsStars::new, AFTER));
        cases.add(broken("MutableViewValues", MutableViewValues::new, READ_ONLY));
        cases.add(broken("TypeRuleGetsViewCall", TypeRuleGetsViewCall::new, TYPE_RULE));
        cases.add(broken("FieldAwareWithoutCasts", FieldAwareWithoutCasts::new, OTHER_VIEWS));
        cases.add(broken("DropsViewFailures", DropsViewFailures::new, CALLS));
        cases.add(broken("CastPathGivesInput", CastPathGivesInput::new, INPUT_VALUES));
        cases.add(broken("CastPathCallsPlain", CastPathCallsPlain::new, INPUT_VALUES));
        cases.add(broken("StarsFromTheRight", StarsFromTheRight::new, SAME_ITEM));
        cases.add(broken("ParsesPositionsLoosely", ParsesPositionsLoosely::new, BY_TEXT));
        return cases;
    }

    private static BrokenCase<Factory> broken(
            String name, ReferenceFactory.Maker maker, String... failed) {
        return new BrokenCase<>(name, new ReferenceFactory(maker), failed);
    }

    /** A view that passes every question on, so a variant changes one answer. */
    private static class Forwarding implements InputValues {

        private final InputValues view;

        Forwarding(InputValues view) {
            this.view = view;
        }

        @Override
        public boolean has(String path) {
            return view.has(path);
        }

        @Override
        public Object get(String path) {
            return view.get(path);
        }
    }

    /** Calls a field-aware rule through the two methods without the view. */
    private static final class CallsPlainMethods extends ReferenceValidator {

        CallsPlainMethods(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean readsInput(ValidationRule rule) {
            return false;
        }
    }

    /** Calls {@code validate} with a null value for the missing field of a field-aware rule. */
    private static final class MissingAsNullValue extends ReferenceValidator {

        MissingAsNullValue(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            if (readsInput(rule)) {
                callFieldRule(rule, path, null, failures);
            } else {
                super.callMissingRule(rule, path, failures);
            }
        }
    }

    /** Takes a present null for a missing field. */
    private static final class PresentNullReadsMissing extends ReferenceValidator {

        PresentNullReadsMissing(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected InputValues inputValues(List<Segment> items) {
            InputValues under = super.inputValues(items);
            return new Forwarding(under) {
                @Override
                public boolean has(String path) {
                    return under.get(path) != null;
                }
            };
        }
    }

    /** Gives the cast value of a plain path through the input view. */
    private static final class ViewGivesCastValues extends ReferenceValidator {

        ViewGivesCastValues(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected InputValues inputValues(List<Segment> items) {
            return new Forwarding(super.inputValues(items)) {
                @Override
                public Object get(String path) {
                    Object value = super.get(path);
                    return !path.contains("*") && castHas(path) ? castGet(path) : value;
                }
            };
        }
    }

    /** Fills every list star with the first item. */
    private static final class StarReadsFirstItem extends ReferenceValidator {

        StarReadsFirstItem(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            List<Segment> first = new ArrayList<>();
            for (Segment item : items) {
                first.add(item.isPosition() ? new Segment(0, true) : item);
            }
            return super.fillStars(path, first);
        }
    }

    /** Reads a key with a dot as the path its text spells. */
    private static final class SplitsDottedKeys extends ReferenceValidator {

        SplitsDottedKeys(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            List<Segment> split = new ArrayList<>();
            for (Segment segment : super.fillStars(path, items)) {
                if (segment.isPosition()) {
                    split.add(segment);
                } else {
                    for (String part : String.valueOf(segment.key()).split("\\.")) {
                        split.add(new Segment(part, false));
                    }
                }
            }
            return split;
        }
    }

    /** Fills the stars of a path from the first list that reached it, whatever list asks. */
    private static final class StarsFromFirstList extends ReferenceValidator {

        private final Map<String, List<Segment>> first = new LinkedHashMap<>();

        StarsFromFirstList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<List<Segment>> starItems(String ruleKey) {
            List<String> paths = expand(ruleKey);
            List<List<Segment>> items = new ArrayList<>(super.starItems(ruleKey));
            for (int i = 0; i < paths.size() && i < items.size(); i++) {
                List<Segment> own = items.get(i);
                items.set(i, first.computeIfAbsent(paths.get(i), path -> own));
            }
            return items;
        }
    }

    /** Never lets a map key that reads as a number name a list position. */
    private static final class TextKeyNamesNoPosition extends ReferenceValidator {

        TextKeyNamesNoPosition(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            List<Segment> filled = new ArrayList<>();
            for (Segment segment : super.fillStars(path, items)) {
                boolean isNumberKey = !segment.isPosition() && items.contains(segment)
                        && ReferencePaths.indexOf(String.valueOf(segment.key())) >= 0;
                filled.add(isNumberKey ? new Segment(new Object(), false) : segment);
            }
            return filled;
        }
    }

    /** Takes a mistaken path for a missing field. */
    private static final class AcceptsMistakenPath extends ReferenceValidator {

        AcceptsMistakenPath(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected InputValues inputValues(List<Segment> items) {
            return new Forwarding(super.inputValues(items)) {
                @Override
                public boolean has(String path) {
                    try {
                        return super.has(path);
                    } catch (IllegalArgumentException mistake) {
                        return false;
                    }
                }

                @Override
                public Object get(String path) {
                    try {
                        return super.get(path);
                    } catch (IllegalArgumentException mistake) {
                        return null;
                    }
                }
            };
        }
    }

    /** Names the items of the current call in the message about a mistaken path. */
    private static final class LeaksKeyInMessage extends ReferenceValidator {

        LeaksKeyInMessage(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            try {
                return super.fillStars(path, items);
            } catch (IllegalArgumentException mistake) {
                throw new IllegalArgumentException(mistake.getMessage() + " at " + items);
            }
        }
    }

    /** Gives an after rule the stars of the field call made last. */
    private static final class AfterRuleKeepsStars extends ReferenceValidator {

        private List<Segment> last;
        private boolean isAfter;

        AfterRuleKeepsStars(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<List<Segment>> starItems(String ruleKey) {
            List<List<Segment>> items = super.starItems(ruleKey);
            if (!items.isEmpty() && !items.get(items.size() - 1).isEmpty()) {
                last = items.get(items.size() - 1);
            }
            return items;
        }

        @Override
        protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
            isAfter = true;
            super.callAfterRule(rule, value, failures);
        }

        @Override
        protected InputValues inputValues(List<Segment> items) {
            return super.inputValues(isAfter && last != null ? last : items);
        }
    }

    /** Hands out copies of the values that a rule can change. */
    private static final class MutableViewValues extends ReferenceValidator {

        MutableViewValues(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected InputValues inputValues(List<Segment> items) {
            return new Forwarding(super.inputValues(items)) {
                @Override
                public Object get(String path) {
                    return ReferencePaths.deepCopy(super.get(path));
                }
            };
        }
    }

    /** Calls a field-aware type rule through its method with the view instead of its cast. */
    private static final class TypeRuleGetsViewCall extends ReferenceValidator {

        TypeRuleGetsViewCall(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Object callTypeRule(TypeRule<?> rule, String path, Object value,
                Failures failures) {
            if (rule instanceof FieldAwareRule) {
                ((FieldAwareRule) rule)
                        .validate(path, value, inputValues(new ArrayList<>()), failures);
                return value;
            }
            return super.callTypeRule(rule, path, value, failures);
        }
    }

    /** Gives a field-aware rule no view of the cast values. */
    private static final class FieldAwareWithoutCasts extends ReferenceValidator {

        FieldAwareWithoutCasts(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void attachCasts(ValidationRule rule) {
            if (!(rule instanceof FieldAwareRule)) {
                super.attachCasts(rule);
            }
        }
    }

    /** A sink that drops every failure. */
    private static final class NoFailures implements Failures {

        @Override
        public void fail(String message) {
            // Dropped on purpose.
        }

        @Override
        public void fail(String attribute, String message) {
            // Dropped on purpose.
        }
    }

    /** Drops what a field-aware rule reports from its calls with the view. */
    private static final class DropsViewFailures extends ReferenceValidator {

        DropsViewFailures(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            super.callFieldRule(rule, path, value,
                    readsInput(rule) ? new NoFailures() : failures);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            super.callMissingRule(rule, path,
                    readsInput(rule) ? new NoFailures() : failures);
        }
    }

    /** Gives a field-aware rule next to a type rule the input value. */
    private static final class CastPathGivesInput extends ReferenceValidator {

        CastPathGivesInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runCastAtPath(String path, ValidationRule rule, Object cast) {
            if (readsInput(rule)) {
                runAtPath(path, rule);
            } else {
                super.runCastAtPath(path, rule, cast);
            }
        }
    }

    /** Calls a field-aware rule next to a type rule without the view. */
    private static final class CastPathCallsPlain extends ReferenceValidator {

        CastPathCallsPlain(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runCastAtPath(String path, ValidationRule rule, Object cast) {
            if (readsInput(rule)) {
                rule.validate(path, cast, new NoFailures());
            } else {
                super.runCastAtPath(path, rule, cast);
            }
        }
    }

    /** Matches the stars of a path with the last stars of the rule key, not the first. */
    private static final class StarsFromTheRight extends ReferenceValidator {

        StarsFromTheRight(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            int stars = 0;
            for (String part : String.valueOf(path).split("\\.")) {
                stars += "*".equals(part) ? 1 : 0;
            }
            int skipped = Math.max(0, items.size() - stars);
            return super.fillStars(path, items.subList(skipped, items.size()));
        }
    }

    /** Reads a list position with {@link Integer#parseInt}, so 00 and +0 name one. */
    private static final class ParsesPositionsLoosely extends ReferenceValidator {

        ParsesPositionsLoosely(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<Segment> fillStars(String path, List<Segment> items) {
            List<Segment> filled = new ArrayList<>();
            for (Segment segment : super.fillStars(path, items)) {
                filled.add(segment.isPosition() ? segment : parsed(segment));
            }
            return filled;
        }

        private static Segment parsed(Segment segment) {
            try {
                int number = Integer.parseInt(String.valueOf(segment.key()));
                return new Segment(String.valueOf(number), false);
            } catch (NumberFormatException notANumber) {
                return segment;
            }
        }
    }
}

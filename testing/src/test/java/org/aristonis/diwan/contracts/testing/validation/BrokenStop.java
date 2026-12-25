// --- about start ---
// desc: Test-only broken validators for the checks of skipped rules and of the run stop: allowed
//   null, stop on failure, implicit rules first, path order and stopOnFirstFailure.
// outline: BrokenStop, cases, IgnoresAllowsNull, SkipsImplicitOnNull, TreatsFalsyAsNull,
// SkipsOnNullCast, NarrowsDeclarations, DeclarationPerList, ReadsFirstRuleOnly,
// IgnoresStopsOnFailure, StopsOnOwnAttributeOnly, CastFailureDoesNotStop, ImplicitInListOrder,
// ImplicitFailureDoesNotStop, ImplicitPerList, ImplicitTypeTreatedAsImplicit, RuleByRule,
// IgnoresRunStop, StopsBetweenListsOnly, StopsOnOwnFieldOnly, StopsAfterFirstList,
// RunsAfterRulesAnyway, SkipsAfterRulesByDefault, AllowsLateStop
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.TypeRule;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * Broken variants of the reference validator whose defect is in which rules of a run are left
 * out: what an allowed null skips, what a failure stops on its path, when the implicit rules run,
 * the order of paths and rules, and where {@code stopOnFirstFailure} ends the run.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of a
 * run.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenStop {

    private BrokenStop() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        addNullCases(cases);
        addStopCases(cases);
        addImplicitCases(cases);
        addRunStopCases(cases);
        return cases;
    }

    private static void addNullCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "IgnoresAllowsNull",
                        new ReferenceFactory(IgnoresAllowsNull::new),
                        "validator.allowsNull.presentNullRunsOnlyImplicit",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.casts.allowsNullIsNotCast"));
        cases.add(
                new BrokenCase<>(
                        "SkipsImplicitOnNull",
                        new ReferenceFactory(SkipsImplicitOnNull::new),
                        "validator.allowsNull.implicitStillRuns",
                        "validator.input.missingCallsValidateMissing"));
        cases.add(
                new BrokenCase<>(
                        "TreatsFalsyAsNull",
                        new ReferenceFactory(TreatsFalsyAsNull::new),
                        "validator.allowsNull.falsyValuesReachRules"));
        cases.add(
                new BrokenCase<>(
                        "SkipsOnNullCast",
                        new ReferenceFactory(SkipsOnNullCast::new),
                        "validator.allowsNull.castNullDoesNotSkip"));
    }

    private static void addStopCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "DeclarationPerList",
                        new ReferenceFactory(DeclarationPerList::new),
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.stopsOnFailure.appliesAcrossLists"));
        cases.add(
                new BrokenCase<>(
                        "IgnoresStopsOnFailure",
                        new ReferenceFactory(IgnoresStopsOnFailure::new),
                        "validator.stopsOnFailure.skipsRestOfPath",
                        "validator.stopsOnFailure.failOnOtherAttributeStops",
                        "validator.stopsOnFailure.placeInListDoesNotMatter",
                        "validator.stopsOnFailure.appliesAcrossLists",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "StopsOnOwnAttributeOnly",
                        new ReferenceFactory(StopsOnOwnAttributeOnly::new),
                        "validator.stopsOnFailure.failOnOtherAttributeStops"));
        cases.add(
                new BrokenCase<>(
                        "ReadsFirstRuleOnly",
                        new ReferenceFactory(ReadsFirstRuleOnly::new),
                        "validator.allowsNull.presentNullRunsOnlyImplicit",
                        "validator.stopsOnFailure.placeInListDoesNotMatter"));
        cases.add(
                new BrokenCase<>(
                        "CastFailureDoesNotStop",
                        new ReferenceFactory(CastFailureDoesNotStop::new),
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.casts.errorsRecordedAtFieldTurn"));
    }

    private static void addImplicitCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "ImplicitInListOrder",
                        new ReferenceFactory(ImplicitInListOrder::new),
                        "validator.implicit.runsFirstWithInputValue",
                        "validator.implicit.failureSkipsRestOfPath",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.implicit.typeRuleKeepsItsPlace",
                        "validator.casts.castsOtherFieldOnce",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "ImplicitFailureDoesNotStop",
                        new ReferenceFactory(ImplicitFailureDoesNotStop::new),
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.implicit.failureSkipsRestOfPath",
                        "validator.implicit.runsFirstAcrossLists",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "ImplicitPerList",
                        new ReferenceFactory(ImplicitPerList::new),
                        "validator.implicit.runsFirstAcrossLists"));
        cases.add(
                new BrokenCase<>(
                        "ImplicitTypeTreatedAsImplicit",
                        new ReferenceFactory(ImplicitTypeTreatedAsImplicit::new),
                        "validator.implicit.typeRuleKeepsItsPlace",
                        "validator.fields.starFollowsTheHoldingList",
                        "validator.fields.ruleKeyNamesTheHoldingList"));
        cases.add(
                new BrokenCase<>(
                        "RuleByRule",
                        new ReferenceFactory(RuleByRule::new),
                        "validator.wildcard.pathByPath"));
    }

    private static void addRunStopCases(List<BrokenCase<Factory>> cases) {
        cases.add(
                new BrokenCase<>(
                        "IgnoresRunStop",
                        new ReferenceFactory(IgnoresRunStop::new),
                        "validator.stopOnFirstFailure.failingListFinishes",
                        "validator.stopOnFirstFailure.stopsBetweenPaths",
                        "validator.stopOnFirstFailure.failureOnOtherAttributeStops",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.casts.errorsRecordedAtFieldTurn",
                        "validator.casts.errorsDiscardedWhenRunStops"));
        cases.add(
                new BrokenCase<>(
                        "StopsBetweenListsOnly",
                        new ReferenceFactory(StopsBetweenListsOnly::new),
                        "validator.stopOnFirstFailure.stopsBetweenPaths",
                        "validator.fields.starReadsTheSameItem",
                        "validator.fields.listAndMapNamedByText",
                        "validator.fields.ruleKeyNamesTheHoldingList",
                        "validator.fields.inputValuesNotCast",
                        "validator.report.ruleKeyIsTheWrittenKey",
                        "validator.report.exceptionKeepsMessageKey"));
        cases.add(
                new BrokenCase<>(
                        "StopsOnOwnFieldOnly",
                        new ReferenceFactory(StopsOnOwnFieldOnly::new),
                        "validator.stopOnFirstFailure.failureOnOtherAttributeStops"));
        cases.add(
                new BrokenCase<>(
                        "StopsAfterFirstList",
                        new ReferenceFactory(StopsAfterFirstList::new),
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "RunsAfterRulesAnyway",
                        new ReferenceFactory(RunsAfterRulesAnyway::new),
                        "validator.stopOnFirstFailure.skipsAfterRules"));
        cases.add(
                new BrokenCase<>(
                        "SkipsAfterRulesByDefault",
                        new ReferenceFactory(SkipsAfterRulesByDefault::new),
                        "validator.stopOnFirstFailure.passingRunRunsEverything",
                        "validator.stopOnFirstFailure.skipsAfterRules",
                        "validator.casts.errorsRecordedAtFieldTurn"));
        cases.add(
                new BrokenCase<>(
                        "AllowsLateStop",
                        new ReferenceFactory(AllowsLateStop::new),
                        "validator.stopOnFirstFailure.refusedOnceRun"));
    }

    /** Never treats a present null as allowed. */
    private static final class IgnoresAllowsNull extends ReferenceValidator {

        IgnoresAllowsNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean skipsNull(String path, List<ValidationRule> rules) {
            return false;
        }
    }

    /** Runs nothing at all on an allowed null, the implicit rules included. */
    private static final class SkipsImplicitOnNull extends ReferenceValidator {

        SkipsImplicitOnNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runListAtPath(String path, List<ValidationRule> rules) {
            if (!skipsNull(path, rules)) {
                super.runListAtPath(path, rules);
            }
        }
    }

    /** Lets a rule that allows null allow an empty text, zero, false, or an empty container. */
    private static final class TreatsFalsyAsNull extends ReferenceValidator {

        TreatsFalsyAsNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean skipsNull(String path, List<ValidationRule> rules) {
            if (super.skipsNull(path, rules)) {
                return true;
            }
            return present(path) && isFalsy(lookup(path))
                    && declaringRules(path, rules).stream().anyMatch(ValidationRule::allowsNull);
        }

        private static boolean isFalsy(Object value) {
            if (value instanceof Collection<?>) {
                return ((Collection<?>) value).isEmpty();
            }
            if (value instanceof Map<?, ?>) {
                return ((Map<?, ?>) value).isEmpty();
            }
            return "".equals(value) || Integer.valueOf(0).equals(value)
                    || Boolean.FALSE.equals(value);
        }
    }

    /** Skips the rest of a list when its type rule casts to null on a path that allows null. */
    private static final class SkipsOnNullCast extends ReferenceValidator {

        SkipsOnNullCast(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void castAtPath(String path, TypeRule<?> rule, Map<String, Object> listCasts,
                Set<String> failedPaths) {
            super.castAtPath(path, rule, listCasts, failedPaths);
            boolean isNullCast = listCasts.containsKey(path) && listCasts.get(path) == null;
            if (isNullCast && declaringRules(path, Collections.emptyList()).stream()
                    .anyMatch(ValidationRule::allowsNull)) {
                failedPaths.add(path);
            }
        }
    }

    /**
     * Reads the declarations of a path from fewer rules than the contract names, while the
     * implicit rules that run first still come from every list.
     */
    private abstract static class NarrowsDeclarations extends ReferenceValidator {

        private boolean isRunningImplicit;

        NarrowsDeclarations(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        /**
         * Picks the rules whose declarations count at a path.
         *
         * @param path the concrete data path
         * @param currentList the list being run, never empty
         * @return the rules this variant reads
         */
        abstract List<ValidationRule> declarationsAt(
                String path, List<ValidationRule> currentList);

        @Override
        protected void runImplicitFirst(String path, List<ValidationRule> rules) {
            isRunningImplicit = true;
            try {
                super.runImplicitFirst(path, rules);
            } finally {
                isRunningImplicit = false;
            }
        }

        @Override
        protected List<ValidationRule> declaringRules(
                String path, List<ValidationRule> currentList) {
            // An empty list is the view asking, which has no list of its own.
            if (isRunningImplicit || currentList.isEmpty()) {
                return super.declaringRules(path, currentList);
            }
            return declarationsAt(path, currentList);
        }
    }

    /** Applies a declaration only to the list that holds the declaring rule. */
    private static final class DeclarationPerList extends NarrowsDeclarations {

        DeclarationPerList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        List<ValidationRule> declarationsAt(String path, List<ValidationRule> currentList) {
            return new ArrayList<>(currentList);
        }
    }

    /** Reads the declarations of the first rule of each list only. */
    private static final class ReadsFirstRuleOnly extends NarrowsDeclarations {

        ReadsFirstRuleOnly(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        List<ValidationRule> declarationsAt(String path, List<ValidationRule> currentList) {
            List<List<ValidationRule>> lists = new ArrayList<>(listsAt(path));
            lists.add(currentList);
            List<ValidationRule> first = new ArrayList<>();
            for (List<ValidationRule> list : lists) {
                if (!list.isEmpty()) {
                    first.add(list.get(0));
                }
            }
            return first;
        }
    }

    /** Stops a path on an implicit failure only, whatever its rules declare. */
    private static final class IgnoresStopsOnFailure extends ReferenceValidator {

        IgnoresStopsOnFailure(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void noteFailure(String path, String attribute, ValidationRule rule) {
            if (rule.implicit()) {
                super.noteFailure(path, attribute, rule);
            }
        }
    }

    /** Stops a path only on a failure reported under that path. */
    private static final class StopsOnOwnAttributeOnly extends ReferenceValidator {

        StopsOnOwnAttributeOnly(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void noteFailure(String path, String attribute, ValidationRule rule) {
            if (attribute.equals(path)) {
                super.noteFailure(path, attribute, rule);
            }
        }
    }

    /** Does not count a failed cast as a failure that stops its path. */
    private static final class CastFailureDoesNotStop extends ReferenceValidator {

        CastFailureDoesNotStop(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void noteFailure(String path, String attribute, ValidationRule rule) {
            if (!(rule instanceof TypeRule<?>)) {
                super.noteFailure(path, attribute, rule);
            }
        }
    }

    /** Runs the implicit rules at their place in the list, except on an allowed null. */
    private static final class ImplicitInListOrder extends ReferenceValidator {

        ImplicitInListOrder(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runImplicitFirst(String path, List<ValidationRule> rules) {
            if (skipsNull(path, rules)) {
                super.runImplicitFirst(path, rules);
            }
        }

        @Override
        protected List<ValidationRule> orderAtPath(List<ValidationRule> rules) {
            List<ValidationRule> ordered = new ArrayList<>();
            for (ValidationRule rule : rules) {
                if (rule instanceof TypeRule<?>) {
                    ordered.add(0, rule);
                } else {
                    ordered.add(rule);
                }
            }
            return ordered;
        }
    }

    /** Never stops a path on the failure of an implicit rule. */
    private static final class ImplicitFailureDoesNotStop extends ReferenceValidator {

        ImplicitFailureDoesNotStop(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void noteFailure(String path, String attribute, ValidationRule rule) {
            if (!rule.implicit()) {
                super.noteFailure(path, attribute, rule);
            }
        }
    }

    /** Runs the implicit rules of each list at that list's own turn. */
    private static final class ImplicitPerList extends ReferenceValidator {

        ImplicitPerList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runImplicitFirst(String path, List<ValidationRule> rules) {
            for (ValidationRule rule : rules) {
                if (rule.implicit() && !(rule instanceof TypeRule<?>)) {
                    runAtPath(path, rule);
                    if (isStopped(path)) {
                        return;
                    }
                }
            }
        }
    }

    /** Casts an implicit type rule among the implicit rules, ahead of its place. */
    private static final class ImplicitTypeTreatedAsImplicit extends ReferenceValidator {

        private final Set<String> visited = new HashSet<>();

        ImplicitTypeTreatedAsImplicit(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runImplicitFirst(String path, List<ValidationRule> rules) {
            if (!visited.add(path)) {
                return;
            }
            for (ValidationRule rule : declaringRules(path, rules)) {
                if (!rule.implicit()) {
                    continue;
                }
                if (!(rule instanceof TypeRule<?>)) {
                    runAtPath(path, rule);
                } else if (rules.contains(rule)) {
                    castAtPath(path, (TypeRule<?>) rule, new LinkedHashMap<>(),
                            new LinkedHashSet<>());
                }
                if (isStopped(path)) {
                    return;
                }
            }
        }
    }

    /** Runs each rule of a list without a type rule over all paths before the next rule. */
    private static final class RuleByRule extends ReferenceValidator {

        RuleByRule(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
            boolean isTyped = rules.stream().anyMatch(rule -> rule instanceof TypeRule<?>);
            if (isTyped || rules.size() < 2 || expand(ruleKey).size() < 2) {
                super.runRuleList(ruleKey, rules);
                return;
            }
            for (ValidationRule rule : rules) {
                super.runRuleList(ruleKey, Collections.singletonList(rule));
            }
        }
    }

    /** Accepts {@code stopOnFirstFailure} and runs everything anyway. */
    private static final class IgnoresRunStop extends ReferenceValidator {

        IgnoresRunStop(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean stopsRun() {
            return false;
        }
    }

    /** Looks for the run stop between rule lists, not between the paths of one list. */
    private static final class StopsBetweenListsOnly extends ReferenceValidator {

        StopsBetweenListsOnly(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
            if (stopsRun()) {
                return;
            }
            for (String path : expand(ruleKey)) {
                runListAtPath(path, rules);
            }
        }
    }

    /** Stops the run only after a failure reported under the path of the failing rule. */
    private static final class StopsOnOwnFieldOnly extends ReferenceValidator {

        private boolean hasOwnFailure;

        StopsOnOwnFieldOnly(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void noteFailure(String path, String attribute, ValidationRule rule) {
            // An after rule has no path of its own, so each of its failures counts.
            if (path.isEmpty() || attribute.equals(path)) {
                hasOwnFailure = true;
            }
            super.noteFailure(path, attribute, rule);
        }

        @Override
        protected boolean stopsRun() {
            return hasOwnFailure && super.stopsRun();
        }
    }

    /** With the run stop, runs the first rule list only, whether it fails or not. */
    private static final class StopsAfterFirstList extends ReferenceValidator {

        private boolean isStopRequested;
        private int listsRun;

        StopsAfterFirstList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Validator stopOnFirstFailure() {
            Validator same = super.stopOnFirstFailure();
            isStopRequested = true;
            return same;
        }

        @Override
        protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
            if (isStopRequested && listsRun++ > 0) {
                return;
            }
            super.runRuleList(ruleKey, rules);
        }
    }

    /** Runs every after rule even when the run has stopped. */
    private static final class RunsAfterRulesAnyway extends ReferenceValidator {

        private boolean isInAfterRules;

        RunsAfterRulesAnyway(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runAfterRules() {
            isInAfterRules = true;
            super.runAfterRules();
        }

        @Override
        protected boolean stopsRun() {
            return !isInAfterRules && super.stopsRun();
        }
    }

    /** Skips the after rules once a failure is recorded, without being asked to stop. */
    private static final class SkipsAfterRulesByDefault extends ReferenceValidator {

        private boolean isInAfterRules;
        private boolean hasFailed;

        SkipsAfterRulesByDefault(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, text, rule);
            hasFailed = true;
        }

        @Override
        protected void runAfterRules() {
            isInAfterRules = true;
            super.runAfterRules();
        }

        @Override
        protected boolean stopsRun() {
            return super.stopsRun() || (isInAfterRules && hasFailed);
        }
    }

    /** Accepts {@code stopOnFirstFailure} during and after the run instead of refusing it. */
    private static final class AllowsLateStop extends ReferenceValidator {

        private boolean hasRun;

        AllowsLateStop(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void run() {
            hasRun = true;
            super.run();
        }

        @Override
        public Validator stopOnFirstFailure() {
            return hasRun ? this : super.stopOnFirstFailure();
        }
    }
}

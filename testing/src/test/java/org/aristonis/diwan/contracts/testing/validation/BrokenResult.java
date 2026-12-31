// --- about start ---
// desc: Test-only broken validators for the message, validated(), order, read-only, leak checks.
// outline: BrokenResult, cases, RewritesText, BagInDifferentOrder, BagKeepsDuplicates,
// RewritesAndKeepsDuplicates, DuplicatingBag, ValidatedVariant, KeepsAllInput,
// DropsNull, OrderDependentMerge, KeepsUncheckedChildren,
// KeepsWholeMapWithNoRuledChild, KeepsWholeListWithNoRuledChild,
// KeepsWholeNestedParent, MissesChildRuleAddedLater, EmptiesPlainParent, ReturnsPartial,
// ListBecomesMap, SortsKeys, CopiesRule, DedupsByEquals, ReturnsLiveMap,
// ReturnsArraysAsList, ReturnsLiveList, MessageHoldsInput, ToStringPrintsInput,
// PrintsInputError
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.FieldErrors;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferencePaths;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * Broken variants of the reference validator whose defect is in the texts they hand back: a rule
 * text that is rewritten, a bag whose keys are in another order, and a bag that keeps identical
 * texts. Eleven more break the map that {@code validated()} returns, and six break the order or the
 * read-only form of {@code errors()}, {@code failed()} and {@code validated()}. Two more print
 * the input value, in the message bag and in the {@code toString()} of an error.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one step of
 * a run, the answer of {@code getMessageBag()}, {@code validated()}, {@code failed()} or
 * {@code errors()}, and is built through a
 * {@link ReferenceFactory}. One variant has two defects on purpose.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenResult {

    private static final String ATTRIBUTE_PLACEHOLDER = ":attribute";
    private static final String GROUP_PLACEHOLDER = "$1";

    private BrokenResult() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "RewritesText",
                        new ReferenceFactory(RewritesText::new),
                        "validator.messages.ruleTextUnchanged"));
        cases.add(
                new BrokenCase<>(
                        "BagInDifferentOrder",
                        new ReferenceFactory(BagInDifferentOrder::new),
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.messages.bagMirrorsErrors",
                        "validator.order.errorsFailedBagInRecordedOrder"));
        cases.add(
                new BrokenCase<>(
                        "BagKeepsDuplicates",
                        new ReferenceFactory(BagKeepsDuplicates::new),
                        "validator.messages.bagDedupsIdenticalTexts"));
        cases.add(
                new BrokenCase<>(
                        "RewritesAndKeepsDuplicates",
                        new ReferenceFactory(RewritesAndKeepsDuplicates::new),
                        "validator.messages.ruleTextUnchanged",
                        "validator.messages.bagDedupsIdenticalTexts"));
        cases.add(
                new BrokenCase<>(
                        "KeepsAllInput",
                        new ReferenceFactory(KeepsAllInput::new),
                        "validator.validated.onlyOwnRuleKeys",
                        "validator.type.nullCastKept",
                        "validator.casts.missingAndFailedHaveNoValue"));
        cases.add(
                new BrokenCase<>(
                        "DropsNull",
                        new ReferenceFactory(DropsNull::new),
                        "validator.validated.parentMapWithNoRuledChildIsEmpty",
                        "validator.validated.nestingNullAndMissing",
                        "validator.type.nullCastKept",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.casts.allowsNullIsNotCast"));
        cases.add(
                new BrokenCase<>(
                        "OrderDependentMerge",
                        new ReferenceFactory(OrderDependentMerge::new),
                        "validator.validated.parentAndChildInEitherOrder",
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.lastListCastWins",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.fields.typeRuleStillCast"));
        cases.add(
                new BrokenCase<>(
                        "KeepsUncheckedChildren",
                        new ReferenceFactory(KeepsUncheckedChildren::new),
                        "validator.validated.parentListWithNoRuledChildIsEmpty",
                        "validator.validated.parentBringsNoUncheckedChildren",
                        "validator.validated.parentAndChildInEitherOrder",
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.lastListCastWins",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.fields.typeRuleStillCast"));
        cases.add(
                new BrokenCase<>(
                        "ReturnsPartial",
                        new ReferenceFactory(ReturnsPartial::new),
                        "validator.validated.throwsFailedWithErrors",
                        "validator.readOnly.exceptionErrors",
                        "validator.leak.fullTraceAndFieldPath",
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.lastListCastWins",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.fields.typeRuleStillCast",
                        "validator.report.exceptionKeepsMessageKey"));
        cases.add(
                new BrokenCase<>(
                        "KeepsWholeMapWithNoRuledChild",
                        new ReferenceFactory(KeepsWholeMapWithNoRuledChild::new),
                        "validator.validated.parentListWithNoRuledChildIsEmpty",
                        "validator.validated.parentMapWithNoRuledChildIsEmpty"));
        cases.add(
                new BrokenCase<>(
                        "KeepsWholeListWithNoRuledChild",
                        new ReferenceFactory(KeepsWholeListWithNoRuledChild::new),
                        "validator.validated.parentListWithNoRuledChildIsEmpty"));
        cases.add(
                new BrokenCase<>(
                        "KeepsWholeNestedParent",
                        new ReferenceFactory(KeepsWholeNestedParent::new),
                        "validator.validated.parentListWithNoRuledChildIsEmpty"));
        cases.add(
                new BrokenCase<>(
                        "MissesChildRuleAddedLater",
                        new ReferenceFactory(MissesChildRuleAddedLater::new),
                        "validator.validated.parentMapWithNoRuledChildIsEmpty"));
        cases.add(
                new BrokenCase<>(
                        "EmptiesPlainParent",
                        new ReferenceFactory(EmptiesPlainParent::new),
                        "validator.validated.parentMapWithNoRuledChildIsEmpty"));
        cases.add(
                new BrokenCase<>(
                        "ListBecomesMap",
                        new ReferenceFactory(ListBecomesMap::new),
                        "validator.validated.parentListWithNoRuledChildIsEmpty",
                        "validator.validated.listStaysList",
                        "validator.type.validatedHoldsCastValue",
                        "validator.type.nullCastKept",
                        "validator.type.lastListCastWins",
                        "validator.allowsNull.implicitStillRuns",
                        "validator.allowsNull.appliesAcrossLists",
                        "validator.casts.missingAndFailedHaveNoValue",
                        "validator.fields.typeRuleStillCast"));
        cases.add(
                new BrokenCase<>(
                        "SortsKeys",
                        new ReferenceFactory(SortsKeys::new),
                        "validator.order.errorsFailedBagInRecordedOrder",
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.type.failedCastSkipsListRules",
                        "validator.stopsOnFailure.skipsRestOfPath"));
        cases.add(
                new BrokenCase<>(
                        "CopiesRule",
                        new ReferenceFactory(CopiesRule::new),
                        "validator.order.failedIdentityAndTwoFields"));
        cases.add(
                new BrokenCase<>(
                        "DedupsByEquals",
                        new ReferenceFactory(DedupsByEquals::new),
                        "validator.order.failedUsesIdentityNotEquals"));
        cases.add(
                new BrokenCase<>(
                        "ReturnsLiveMap",
                        new ReferenceFactory(ReturnsLiveMap::new),
                        "validator.readOnly.validatedAndFailed",
                        "validator.validated.onlyOwnRuleKeys"));
        cases.add(
                new BrokenCase<>(
                        "ReturnsArraysAsList",
                        new ReferenceFactory(ReturnsArraysAsList::new),
                        "validator.readOnly.validatedAndFailed"));
        cases.add(
                new BrokenCase<>(
                        "ReturnsLiveList",
                        new ReferenceFactory(ReturnsLiveList::new),
                        "validator.readOnly.errorsAndFieldResults"));
        cases.add(
                new BrokenCase<>(
                        "MessageHoldsInput",
                        new ReferenceFactory(MessageHoldsInput::new),
                        "validator.messages.ruleTextUnchanged",
                        "validator.messages.bagMirrorsErrors",
                        "validator.leak.errorTexts"));
        cases.add(
                new BrokenCase<>(
                        "ToStringPrintsInput",
                        new ReferenceFactory(ToStringPrintsInput::new),
                        "validator.leak.errorTexts",
                        "validator.leak.fullTraceAndFieldPath"));
        return cases;
    }

    private static String rewrite(String field, String text) {
        if (text == null || field == null) {
            return text;
        }
        return text.replace(ATTRIBUTE_PLACEHOLDER, field).replace(GROUP_PLACEHOLDER, "");
    }

    /** Fills {@code :attribute} and drops {@code $1} in a rule text before it is stored. */
    private static class RewritesText extends ReferenceValidator {

        RewritesText(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, rewrite(field, text), rule);
        }
    }

    private static MessageBag sortedBag(ValidationErrors errors) {
        MessageBag sorted = new InMemoryMessageBag();
        for (String field : new TreeSet<>(errors.fields())) {
            for (ValidationError error : errors.field(field).all()) {
                sorted.add(field, error.message());
            }
        }
        return sorted;
    }

    private static boolean containsSame(List<ValidationRule> rules, ValidationRule rule) {
        for (ValidationRule known : rules) {
            if (known == rule) {
                return true;
            }
        }
        return false;
    }

    /** Returns a bag whose keys are sorted instead of in the order the errors were recorded. */
    private static final class BagInDifferentOrder extends ReferenceValidator {

        BagInDifferentOrder(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public MessageBag getMessageBag() {
            return sortedBag(errors());
        }
    }

    /** Returns a bag that keeps every text it was given, identical ones included. */
    private static final class BagKeepsDuplicates extends ReferenceValidator {

        private final DuplicatingBag bag = new DuplicatingBag();

        BagKeepsDuplicates(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, text, rule);
            bag.add(field, text);
        }

        @Override
        public MessageBag getMessageBag() {
            run();
            return bag;
        }
    }

    /** Rewrites the rule text and also keeps identical bag texts: two checks fail. */
    private static final class RewritesAndKeepsDuplicates extends RewritesText {

        private final DuplicatingBag bag = new DuplicatingBag();

        RewritesAndKeepsDuplicates(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void recordFailure(String field, String text, ValidationRule rule) {
            super.recordFailure(field, text, rule);
            bag.add(field, rewrite(field, text));
        }

        @Override
        public MessageBag getMessageBag() {
            run();
            return bag;
        }
    }

    /** A bag that answers {@code get} from its own list, so identical texts stay twice. */
    private static final class DuplicatingBag extends InMemoryMessageBag {

        private final Map<String, List<String>> all = new LinkedHashMap<>();

        @Override
        public MessageBag add(String key, String message) {
            super.add(key, message);
            all.computeIfAbsent(key, k -> new ArrayList<>()).add(message);
            return this;
        }

        @Override
        public List<String> get(String key) {
            List<String> own = all.get(key);
            if (own == null) {
                return super.get(key);
            }
            return new ArrayList<>(own);
        }
    }

    /** Base of the variants that build the map {@code validated()} returns on their own. */
    private abstract static class ValidatedVariant extends ReferenceValidator {

        private final Map<String, Object> input;
        private final List<String> ruleKeys;

        ValidatedVariant(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.input = ReferencePaths.deepCopyMap(data);
            this.ruleKeys = new ArrayList<>(rules.keySet());
        }

        final Map<String, Object> input() {
            return input;
        }

        final boolean hasDottedRuleKey() {
            for (String key : ruleKeys) {
                if (key.contains(".")) {
                    return true;
                }
            }
            return false;
        }

        final void failIfRuleFailed() {
            if (fails()) {
                throw new DiwanContractsValidationFailedException(errors());
            }
        }

        /** Present ruled paths in rule order, each once. */
        final List<String> ruledPaths() {
            List<String> paths = new ArrayList<>();
            for (String key : ruleKeys) {
                for (String path : expand(key)) {
                    if (present(path) && !paths.contains(path)) {
                        paths.add(path);
                    }
                }
            }
            return paths;
        }

        /** True when a path after position {@code from} lies under the given path. */
        static boolean hasDescendantAfter(List<String> paths, int from, String path) {
            for (int i = from + 1; i < paths.size(); i++) {
                if (paths.get(i).startsWith(path + ".")) {
                    return true;
                }
            }
            return false;
        }

        final Map<String, Object> keepPaths(boolean skipParents) {
            List<String> paths = ruledPaths();
            Map<String, Object> result = new LinkedHashMap<>();
            for (int i = 0; i < paths.size(); i++) {
                String path = paths.get(i);
                if (skipParents && hasDescendantAfter(paths, -1, path)) {
                    continue;
                }
                ReferencePaths.put(input, result, path, valueAt(paths, path));
            }
            return ReferencePaths.unmodifiableDeep(ReferencePaths.settle(result));
        }

        /** The whole input value of a path with a ruled child present, else the reference value. */
        final Object valueAt(List<String> paths, String path) {
            if (hasDescendantAfter(paths, -1, path)) {
                return ReferencePaths.deepCopy(lookup(path));
            }
            return emptiedParent(path)
                    .orElseGet(() -> ReferencePaths.deepCopy(lookup(path)));
        }
    }

    /** Keeps the whole input when every rule key is a plain top-level key. */
    private static final class KeepsAllInput extends ValidatedVariant {

        KeepsAllInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            Map<String, Object> kept = super.validated();
            if (hasDottedRuleKey()) {
                return kept;
            }
            Map<String, Object> all = new LinkedHashMap<>(kept);
            for (Map.Entry<String, Object> entry : input().entrySet()) {
                all.putIfAbsent(entry.getKey(), ReferencePaths.deepCopy(entry.getValue()));
            }
            return ReferencePaths.unmodifiableDeep(all);
        }
    }

    /** Leaves out a key that is present with a null value. */
    private static final class DropsNull extends ValidatedVariant {

        DropsNull(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            return ReferencePaths.unmodifiableDeep(withoutNulls(super.validated()));
        }

        private static Map<String, Object> withoutNulls(Map<String, Object> map) {
            Map<String, Object> kept = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof Map<?, ?>) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> child = (Map<String, Object>) value;
                    kept.put(entry.getKey(), withoutNulls(child));
                } else if (value != null) {
                    kept.put(entry.getKey(), value);
                }
            }
            return kept;
        }
    }

    /**
     * A parent written after its child overwrites the child, so the rule order changes the
     * map.
     */
    private static final class OrderDependentMerge extends ValidatedVariant {

        OrderDependentMerge(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            failIfRuleFailed();
            List<String> paths = ruledPaths();
            Map<String, Object> result = new LinkedHashMap<>();
            for (int i = 0; i < paths.size(); i++) {
                String path = paths.get(i);
                if (!hasDescendantAfter(paths, i, path)) {
                    ReferencePaths.put(input(), result, path, valueAt(paths, path));
                }
            }
            return ReferencePaths.unmodifiableDeep(ReferencePaths.settle(result));
        }
    }

    /** Keeps the whole value of a parent even when one of its children is ruled as well. */
    private static final class KeepsUncheckedChildren extends ValidatedVariant {

        KeepsUncheckedChildren(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            failIfRuleFailed();
            return keepPaths(false);
        }
    }

    /** Keeps a ruled map whole, unchecked keys too, when no ruled child of it is present. */
    private static final class KeepsWholeMapWithNoRuledChild extends ReferenceValidator {

        KeepsWholeMapWithNoRuledChild(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Optional<Object> emptiedParent(String path) {
            boolean isMap = lookup(path) instanceof Map<?, ?>;
            return isMap ? Optional.empty() : super.emptiedParent(path);
        }
    }

    /** Keeps a ruled list whole, unchecked items too, when no ruled child of it is present. */
    private static final class KeepsWholeListWithNoRuledChild extends ReferenceValidator {

        KeepsWholeListWithNoRuledChild(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Optional<Object> emptiedParent(String path) {
            boolean isList = lookup(path) instanceof List<?>;
            return isList ? Optional.empty() : super.emptiedParent(path);
        }
    }

    /** Empties only a top-level parent, so a nested one keeps its unchecked keys. */
    private static final class KeepsWholeNestedParent extends ReferenceValidator {

        KeepsWholeNestedParent(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected Optional<Object> emptiedParent(String path) {
            return path.indexOf('.') >= 0 ? Optional.empty() : super.emptiedParent(path);
        }
    }

    /** Looks for child rules only among the rules given to {@code make}. */
    private static final class MissesChildRuleAddedLater extends ReferenceValidator {

        private final Set<String> keysAtMake;

        MissesChildRuleAddedLater(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            keysAtMake = new TreeSet<>(rules.keySet());
        }

        @Override
        protected Optional<Object> emptiedParent(String path) {
            boolean isTopLevel = path.indexOf('.') < 0;
            boolean hasChildRule =
                    keysAtMake.stream().anyMatch(key -> key.startsWith(path + "."));
            return isTopLevel && !hasChildRule ? Optional.empty() : super.emptiedParent(path);
        }
    }

    /** Returns an empty map for a ruled parent that is neither a map nor a list. */
    private static final class EmptiesPlainParent extends ReferenceValidator {

        private final Set<String> keysAtMake;

        EmptiesPlainParent(
                Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            keysAtMake = new TreeSet<>(rules.keySet());
        }

        @Override
        protected Optional<Object> emptiedParent(String path) {
            Object value = lookup(path);
            boolean isPlain = !(value instanceof Map<?, ?>) && !(value instanceof List<?>);
            boolean hasChildRule =
                    keysAtMake.stream().anyMatch(key -> key.startsWith(path + "."));
            return isPlain && hasChildRule
                    ? Optional.of(new LinkedHashMap<>())
                    : super.emptiedParent(path);
        }
    }

    /** Returns the kept keys instead of throwing when a rule failed. */
    private static final class ReturnsPartial extends ValidatedVariant {

        ReturnsPartial(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            run();
            return keepPaths(true);
        }
    }

    /** Turns a list that holds a kept item into a map keyed by the index text. */
    private static final class ListBecomesMap extends ValidatedVariant {

        ListBecomesMap(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            failIfRuleFailed();
            List<String> paths = ruledPaths();
            Map<String, Object> result = new LinkedHashMap<>();
            for (String path : paths) {
                if (!hasDescendantAfter(paths, -1, path)) {
                    putAsMap(result, path, valueAt(paths, path));
                }
            }
            return ReferencePaths.unmodifiableDeep(result);
        }

        @SuppressWarnings("unchecked")
        private static void putAsMap(Map<String, Object> target, String path, Object value) {
            String[] segments = path.split("\\.");
            Map<String, Object> current = target;
            for (int i = 0; i < segments.length - 1; i++) {
                Object next = current.get(segments[i]);
                if (!(next instanceof Map<?, ?>)) {
                    next = new LinkedHashMap<String, Object>();
                    current.put(segments[i], next);
                }
                current = (Map<String, Object>) next;
            }
            current.put(segments[segments.length - 1], value);
        }
    }

    /** Hands back {@code errors()}, {@code failed()} and the bag with the fields sorted. */
    private static final class SortsKeys extends ReferenceValidator {

        SortsKeys(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            List<ValidationError> sorted = new ArrayList<>(super.errors().all());
            sorted.sort(Comparator.comparing(ValidationError::field));
            return ReferenceErrors.of(sorted);
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            return Collections.unmodifiableMap(new TreeMap<>(super.failed()));
        }

        @Override
        public MessageBag getMessageBag() {
            return sortedBag(super.errors());
        }
    }

    /** Lists a copy of a rule under every field after the first one that holds the same rule. */
    private static final class CopiesRule extends ReferenceValidator {

        CopiesRule(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
            List<ValidationRule> seen = new ArrayList<>();
            for (Map.Entry<String, List<ValidationRule>> entry : super.failed().entrySet()) {
                List<ValidationRule> rules = new ArrayList<>();
                for (ValidationRule rule : entry.getValue()) {
                    rules.add(containsSame(seen, rule) ? new CopyOfRule(rule) : rule);
                    seen.add(rule);
                }
                copy.put(entry.getKey(), Collections.unmodifiableList(rules));
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    /** A rule that hands every call to another rule but is not that rule object. */
    private static final class CopyOfRule implements ValidationRule {

        private final ValidationRule original;

        CopyOfRule(ValidationRule original) {
            this.original = original;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            original.validate(attribute, value, fail);
        }

        @Override
        public String ruleName() {
            return original.ruleName();
        }

        @Override
        public boolean implicit() {
            return original.implicit();
        }
    }

    /** Lists a failed rule once per field when an equal rule is already listed. */
    private static final class DedupsByEquals extends ReferenceValidator {

        DedupsByEquals(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<ValidationRule>> entry : super.failed().entrySet()) {
                List<ValidationRule> rules = new ArrayList<>();
                for (ValidationRule rule : entry.getValue()) {
                    if (!rules.contains(rule)) {
                        rules.add(rule);
                    }
                }
                copy.put(entry.getKey(), Collections.unmodifiableList(rules));
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    /** Returns a map the caller can change at the top level, with the right content. */
    private static final class ReturnsLiveMap extends ReferenceValidator {

        ReturnsLiveMap(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, Object> validated() {
            return new LinkedHashMap<>(super.validated());
        }
    }

    /** Lists the failed rules in fixed-size lists whose elements can still be replaced. */
    private static final class ReturnsArraysAsList extends ReferenceValidator {

        ReturnsArraysAsList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<ValidationRule>> entry : super.failed().entrySet()) {
                ValidationRule[] rules = entry.getValue().toArray(new ValidationRule[0]);
                copy.put(entry.getKey(), Arrays.asList(rules));
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    /** Returns errors whose {@code all()} lists can be changed by the caller. */
    private static final class ReturnsLiveList extends ReferenceValidator {

        ReturnsLiveList(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            return new LiveErrors(super.errors());
        }
    }

    /** Errors that answer every question like the source, except that the lists are mutable. */
    private static final class LiveErrors implements ValidationErrors {

        private final ValidationErrors source;
        private final List<ValidationError> all;
        private final Map<String, FieldErrors> byField = new LinkedHashMap<>();

        LiveErrors(ValidationErrors source) {
            this.source = source;
            this.all = new ArrayList<>(source.all());
            for (String field : source.fields()) {
                FieldErrors own = source.field(field);
                byField.put(field, new LiveFieldErrors(own, new ArrayList<>(own.all())));
            }
        }

        @Override
        public FieldErrors field(String name) {
            FieldErrors live = byField.get(name);
            return live == null ? source.field(name) : live;
        }

        @Override
        public boolean has(String name) {
            return source.has(name);
        }

        @Override
        public Set<String> fields() {
            return source.fields();
        }

        @Override
        public List<ValidationError> all() {
            return all;
        }

        @Override
        public boolean isEmpty() {
            return source.isEmpty();
        }

        @Override
        public int count() {
            return source.count();
        }

        @Override
        public Map<String, List<ValidationError>> toMap() {
            return source.toMap();
        }
    }

    /** The errors of one field, answered like the source but with a mutable {@code all()}. */
    private static final class LiveFieldErrors implements FieldErrors {

        private final FieldErrors source;
        private final List<ValidationError> all;

        LiveFieldErrors(FieldErrors source, List<ValidationError> all) {
            this.source = source;
            this.all = all;
        }

        @Override
        public Optional<ValidationError> rule(String ruleName) {
            return source.rule(ruleName);
        }

        @Override
        public List<String> rules() {
            return source.rules();
        }

        @Override
        public Optional<ValidationError> first() {
            return source.first();
        }

        @Override
        public List<ValidationError> all() {
            return all;
        }
    }

    /** Returns a bag whose texts end with the input value of the field. */
    private static final class MessageHoldsInput extends ReferenceValidator {

        MessageHoldsInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public MessageBag getMessageBag() {
            MessageBag held = new InMemoryMessageBag();
            for (ValidationError error : errors().all()) {
                held.add(error.field(), error.message() + " " + error.input());
            }
            return held;
        }
    }

    /** Returns errors whose {@code toString()} prints the input value. */
    private static final class ToStringPrintsInput extends ReferenceValidator {

        ToStringPrintsInput(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        public ValidationErrors errors() {
            List<ValidationError> printing = new ArrayList<>();
            for (ValidationError error : super.errors().all()) {
                printing.add(new PrintsInputError(error));
            }
            return ReferenceErrors.of(printing);
        }
    }

    /** An error that answers like its source, except that {@code toString()} prints the input. */
    private static final class PrintsInputError implements ValidationError {

        private final ValidationError source;

        PrintsInputError(ValidationError source) {
            this.source = source;
        }

        @Override
        public String field() {
            return source.field();
        }

        @Override
        public Object input() {
            return source.input();
        }

        @Override
        public String message() {
            return source.message();
        }

        @Override
        public ValidationRule rule() {
            return source.rule();
        }

        @Override
        public Optional<String> messageKey() {
            return source.messageKey();
        }

        @Override
        public Map<String, String> parameters() {
            return source.parameters();
        }

        @Override
        public String ruleKey() {
            return source.ruleKey();
        }

        @Override
        public String toString() {
            return "ValidationError{input=" + source.input() + "}";
        }
    }
}

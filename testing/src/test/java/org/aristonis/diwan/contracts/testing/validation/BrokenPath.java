// --- about start ---
// desc: Test-only broken validators for the wildcard and path checks: star expansion, list index
// grammar, and how a map key is matched.
// outline: BrokenPath, cases, CallsWithStarPath, RunsImplicitOnEmpty, StringOrder,
// ThrowsOnScalarItem, OnlyFirstStar, ReadsIndexWith, ParsesWithParseInt, IndexByFind,
// IndexGrammarOnMapKeys, CompilesKeyAsPattern
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.aristonis.diwan.contracts.validation.ReferencePaths;
import org.aristonis.diwan.contracts.validation.ReferenceValidator;
import org.aristonis.diwan.contracts.validation.ValidationRule;

/**
 * The broken variants of the reference validator that break how a rule key is read: how a star
 * expands, which list indexes name an item, and how a map key is matched.
 *
 * <p>Each variant is a nested subclass of {@link ReferenceValidator} that overrides one of the
 * path steps ({@code expand}, {@code present}, {@code lookup}) or one step of a run, and is
 * built through a {@link ReferenceFactory}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenPath {

    private static final Object MISSING = new Object();

    private static final Pattern INDEX_BY_FIND = Pattern.compile("^(0|[1-9][0-9]*)$");

    private BrokenPath() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Factory>> cases() {
        List<BrokenCase<Factory>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "CallsWithStarPath",
                        new ReferenceFactory(CallsWithStarPath::new),
                        "validator.wildcard.concretePathPerItem",
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.wildcard.nonContainerItemIsMissing",
                        "validator.wildcard.twoStarsCrossProduct",
                        "validator.type.failedCastSkipsListRules",
                        "validator.stopsOnFailure.failedCastStopsOnlyItsPath",
                        "validator.wildcard.pathByPath",
                        "validator.input.missingCallsValidateMissing"));
        cases.add(
                new BrokenCase<>(
                        "RunsImplicitOnEmpty",
                        new ReferenceFactory(RunsImplicitOnEmpty::new),
                        "validator.wildcard.emptyListRunsNothing",
                        "validator.wildcard.nonContainerItemIsMissing"));
        cases.add(
                new BrokenCase<>(
                        "StringOrder",
                        new ReferenceFactory(StringOrder::new),
                        "validator.wildcard.concretePathPerItem",
                        "validator.wildcard.mapValuesAndListOrder"));
        cases.add(
                new BrokenCase<>(
                        "ThrowsOnScalarItem",
                        new ReferenceFactory(ThrowsOnScalarItem::new),
                        "validator.wildcard.nonContainerItemIsMissing"));
        cases.add(
                new BrokenCase<>(
                        "OnlyFirstStar",
                        new ReferenceFactory(OnlyFirstStar::new),
                        "validator.wildcard.twoStarsCrossProduct",
                        "validator.fields.starReadsTheSameItem"));
        cases.add(
                new BrokenCase<>(
                        "ParsesWithParseInt",
                        new ReferenceFactory(ParsesWithParseInt::new),
                        "validator.path.indexPlainDigitsOnly",
                        "validator.casts.pathGrammar"));
        cases.add(
                new BrokenCase<>(
                        "IndexByFind",
                        new ReferenceFactory(IndexByFind::new),
                        "validator.path.indexPlainDigitsOnly"));
        cases.add(
                new BrokenCase<>(
                        "IndexGrammarOnMapKeys",
                        new ReferenceFactory(IndexGrammarOnMapKeys::new),
                        "validator.wildcard.mapValuesAndListOrder",
                        "validator.casts.pathGrammar"));
        cases.add(
                new BrokenCase<>(
                        "CompilesKeyAsPattern",
                        new ReferenceFactory(CompilesKeyAsPattern::new),
                        "validator.wildcard.concretePathPerItem",
                        "validator.casts.pathGrammar"));
        return cases;
    }

    /** Calls a rule with the key as written, star included; errors still go to the item. */
    private static final class CallsWithStarPath extends ReferenceValidator {

        private String ruleKey = "";

        CallsWithStarPath(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected void runRuleList(String key, List<ValidationRule> rules) {
            ruleKey = key;
            super.runRuleList(key, rules);
        }

        @Override
        protected void callFieldRule(
                ValidationRule rule, String path, Object value, Failures failures) {
            super.callFieldRule(rule, ruleKey, value, failures);
        }

        @Override
        protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
            super.callMissingRule(rule, ruleKey, failures);
        }
    }

    /** Hands a starred key to the rules as it is when the star has no item to expand to. */
    private static final class RunsImplicitOnEmpty extends ReferenceValidator {

        RunsImplicitOnEmpty(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<String> expand(String ruleKey) {
            List<String> paths = super.expand(ruleKey);
            return paths.isEmpty() ? Collections.singletonList(ruleKey) : paths;
        }
    }

    /** Orders the expanded paths as text, so item 10 comes before item 2. */
    private static final class StringOrder extends ReferenceValidator {

        StringOrder(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<String> expand(String ruleKey) {
            List<String> paths = new ArrayList<>(super.expand(ruleKey));
            Collections.sort(paths);
            return paths;
        }
    }

    /** Treats every item under a star as a container, so a scalar or null item throws. */
    private static final class ThrowsOnScalarItem extends ReferenceValidator {

        ThrowsOnScalarItem(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<String> expand(String ruleKey) {
            List<String> segments = Arrays.asList(ruleKey.split("\\."));
            for (int star = 0; star < segments.size() - 1; star++) {
                if (segments.get(star).equals("*")) {
                    requireContainerItems(String.join(".", segments.subList(0, star + 1)));
                }
            }
            return super.expand(ruleKey);
        }

        private void requireContainerItems(String itemKey) {
            for (String itemPath : super.expand(itemKey)) {
                Object item = lookup(itemPath);
                if (!(item instanceof Map<?, ?>) && !(item instanceof List<?>)) {
                    throw new ClassCastException("an item is not a container");
                }
            }
        }
    }

    /** Expands the first star of a key and leaves any later star as it is. */
    private static final class OnlyFirstStar extends ReferenceValidator {

        OnlyFirstStar(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected List<String> expand(String ruleKey) {
            List<String> segments = Arrays.asList(ruleKey.split("\\."));
            int first = segments.indexOf("*");
            if (first < 0 || first == segments.lastIndexOf("*")) {
                return super.expand(ruleKey);
            }
            String head = String.join(".", segments.subList(0, first + 1));
            String tail = String.join(".", segments.subList(first + 1, segments.size()));
            List<String> paths = new ArrayList<>();
            for (String path : super.expand(head)) {
                paths.add(path + "." + tail);
            }
            return paths;
        }
    }

    /**
     * Reads every list index of a path with a reader of its own, over its own copy of the data.
     */
    private static class ReadsIndexWith extends ReferenceValidator {

        private final Map<String, Object> own;
        private final ToIntFunction<String> index;

        ReadsIndexWith(
                Map<String, Object> data,
                Map<String, List<ValidationRule>> rules,
                ToIntFunction<String> index) {
            super(data, rules);
            this.own = ReferencePaths.unmodifiableDeep(data);
            this.index = index;
        }

        @Override
        protected List<String> expand(String ruleKey) {
            return ReferencePaths.expand(own, ruleKey, index);
        }

        @Override
        protected boolean present(String path) {
            return ReferencePaths.present(own, path, index);
        }

        @Override
        protected Object lookup(String path) {
            return ReferencePaths.lookup(own, path, index);
        }
    }

    /** Reads a list index with {@code Integer.parseInt}, so {@code 01} and {@code +1} pass. */
    private static final class ParsesWithParseInt extends ReadsIndexWith {

        ParsesWithParseInt(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules, Integer::parseInt);
        }
    }

    /** Checks a list index with {@code find()} and {@code $}, so {@code 1} and a newline pass. */
    private static final class IndexByFind extends ReadsIndexWith {

        IndexByFind(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules, IndexByFind::readByFind);
        }

        private static int readByFind(String segment) {
            Matcher matcher = INDEX_BY_FIND.matcher(segment);
            if (!matcher.find()) {
                return -1;
            }
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException beyondInt) {
                return -1;
            }
        }
    }

    /** Applies the list index grammar to map keys too, so a key such as {@code 01} is missing. */
    private static final class IndexGrammarOnMapKeys extends ReferenceValidator {

        IndexGrammarOnMapKeys(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
        }

        @Override
        protected boolean present(String path) {
            return !hasLeadingZeroNumber(path) && super.present(path);
        }

        @Override
        protected Object lookup(String path) {
            return present(path) ? super.lookup(path) : null;
        }

        private static boolean hasLeadingZeroNumber(String path) {
            for (String segment : path.split("\\.")) {
                if (segment.length() > 1 && segment.charAt(0) == '0' && isDigits(segment)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean isDigits(String segment) {
            for (int at = 0; at < segment.length(); at++) {
                char digit = segment.charAt(at);
                if (digit < '0' || digit > '9') {
                    return false;
                }
            }
            return true;
        }
    }

    /** Takes each map key of a path as a regular expression, so {@code a+b} names no key. */
    private static final class CompilesKeyAsPattern extends ReferenceValidator {

        private final Map<String, Object> own;

        CompilesKeyAsPattern(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
            super(data, rules);
            this.own = ReferencePaths.unmodifiableDeep(data);
        }

        @Override
        protected boolean present(String path) {
            return resolve(path) != MISSING;
        }

        @Override
        protected Object lookup(String path) {
            Object found = resolve(path);
            return found == MISSING ? null : found;
        }

        private Object resolve(String path) {
            Object current = own;
            for (String segment : path.split("\\.")) {
                if (current instanceof Map<?, ?>) {
                    current = valueOfMatchingKey((Map<?, ?>) current, segment);
                } else if (current instanceof List<?>) {
                    current = itemAt((List<?>) current, segment);
                } else {
                    return MISSING;
                }
                if (current == MISSING) {
                    return MISSING;
                }
            }
            return current;
        }

        private static Object valueOfMatchingKey(Map<?, ?> map, String segment) {
            Pattern pattern;
            try {
                pattern = Pattern.compile(segment);
            } catch (PatternSyntaxException invalid) {
                return MISSING;
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (pattern.matcher(String.valueOf(entry.getKey())).matches()) {
                    return entry.getValue();
                }
            }
            return MISSING;
        }

        private static Object itemAt(List<?> list, String segment) {
            int position = ReferencePaths.indexOf(segment);
            return position >= 0 && position < list.size() ? list.get(position) : MISSING;
        }
    }
}

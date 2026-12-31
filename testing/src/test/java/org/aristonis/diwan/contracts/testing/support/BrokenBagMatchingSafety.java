// --- about start ---
// desc: Broken message bags for the matching, read, copy, null and safety rules of the bag kit,
// each paired with the checks it must fail.
// outline: BrokenBagMatchingSafety, cases, ExactKeyWinsAlone, StarStopsAtLineTerminators,
// IgnoresTrailingLineFeed, StarStopsAtDots, PrefixMatching, IgnoresCase, CompilesRegex,
// SortsMatches, LoneStarFirstOnly, NoMatchGivesAll, AllInAddOrder, KeysSorted, ToMapSorted,
// CountsKeys, NotEmptyAlwaysTrue, ForgetLeavesKey, ForgetUnknownReturnsNull, KeepsFirstSlot,
// KeysModifiable, GetModifiable, AllModifiable, MatchingModifiable, ToMapModifiable,
// LiveKeysReadOnly, LiveKeysModifiable, HasAcceptsNull, FirstAcceptsNull, ToStringPrintsMessages,
// ThrowsWithMarker
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken message bags for the matching, read, copy, null and safety rules of the bag kit.
 *
 * <p>Each case is one bag that breaks a single rule, with the exact set of kit checks it must
 * fail. The scope {@code bag.} selects the bag checks; the matching, read, copy, null and
 * safety checks are the ones these bags are judged by. The list holds 29 cases, pinned by the
 * runner; the bag that returns live keys serves two cases, one read-only and one modifiable.
 *
 * <p>Thread safety: the holder has no state; every bag is a fresh, unshared object.
 */
final class BrokenBagMatchingSafety {

    /** The marker text the throwing bag puts in its exceptions. */
    static final String SECRET = "secret-value-42";

    private static final String SCOPE = "bag.";

    /**
     * The check-name prefixes of this family; the runner compares failed names only within
     * these prefixes.
     */
    static final List<String> PREFIXES = List.of(
            "bag.matching.", "bag.read.", "bag.copy.", "bag.null.", "bag.safety.");

    private BrokenBagMatchingSafety() {}

    /**
     * Lists every broken bag of this family.
     *
     * @return the cases, in a fixed order, never {@code null}
     */
    static List<BrokenCase<Supplier<MessageBag>>> cases() {
        List<BrokenCase<Supplier<MessageBag>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("ExactKeyWinsAlone", SCOPE, ExactKeyWinsAlone::new,
                "bag.matching.keyEqualToPatternIsMatched"));
        cases.add(new BrokenCase<>("StarStopsAtLineTerminators",
                SCOPE, StarStopsAtLineTerminators::new,
                "bag.matching.lineTerminatorsAreText"));
        cases.add(new BrokenCase<>("IgnoresTrailingLineFeed", SCOPE, IgnoresTrailingLineFeed::new,
                "bag.matching.lineTerminatorsAreText"));
        cases.add(new BrokenCase<>("StarStopsAtDots", SCOPE, StarStopsAtDots::new,
                "bag.matching.starMatchesAnyText"));
        cases.add(new BrokenCase<>("PrefixMatching", SCOPE, PrefixMatching::new,
                "bag.matching.wholeKeyMustMatch", "bag.matching.lineTerminatorsAreText"));
        cases.add(new BrokenCase<>("IgnoresCase", SCOPE, IgnoresCase::new,
                "bag.matching.caseSensitive"));
        cases.add(new BrokenCase<>("CompilesRegex", SCOPE, CompilesRegex::new,
                "bag.matching.noRegex", "bag.matching.lineTerminatorsAreText"));
        cases.add(new BrokenCase<>("SortsMatches", SCOPE, SortsMatches::new,
                "bag.matching.keyEqualToPatternIsMatched",
                "bag.matching.starMatchesAnyText",
                "bag.matching.lineTerminatorsAreText",
                "bag.matching.insertionOrder",
                "bag.matching.starAloneListsAll"));
        cases.add(new BrokenCase<>("LoneStarFirstOnly", SCOPE, LoneStarFirstOnly::new,
                "bag.matching.starAloneListsAll"));
        cases.add(new BrokenCase<>("NoMatchGivesAll", SCOPE, NoMatchGivesAll::new,
                "bag.matching.noMatchIsEmpty"));
        cases.add(new BrokenCase<>("AllInAddOrder", SCOPE, AllInAddOrder::new,
                "bag.read.allInKeyOrder"));
        cases.add(new BrokenCase<>("KeysSorted", SCOPE, KeysSorted::new,
                "bag.read.keysInInsertionOrder",
                "bag.read.forgetThenAddGoesLast",
                "bag.read.numericLookingKeysStayDistinct"));
        cases.add(new BrokenCase<>("ToMapSorted", SCOPE, ToMapSorted::new,
                "bag.read.toMapKeysToMessages"));
        cases.add(new BrokenCase<>("CountsKeys", SCOPE, CountsKeys::new,
                "bag.read.countIsMessages"));
        cases.add(new BrokenCase<>("NotEmptyAlwaysTrue", SCOPE, NotEmptyAlwaysTrue::new,
                "bag.read.isEmptyFollowsCount"));
        cases.add(new BrokenCase<>("ForgetLeavesKey", SCOPE, ForgetLeavesKey::new,
                "bag.read.forgetRemovesKey"));
        cases.add(new BrokenCase<>("ForgetUnknownReturnsNull",
                SCOPE, ForgetUnknownReturnsNull::new,
                "bag.read.forgetUnknownKey"));
        cases.add(new BrokenCase<>("KeepsFirstSlot", SCOPE, KeepsFirstSlot::new,
                "bag.read.forgetThenAddGoesLast"));
        cases.add(new BrokenCase<>("KeysModifiable", SCOPE, KeysModifiable::new,
                "bag.copy.keysUnmodifiable"));
        cases.add(new BrokenCase<>("GetModifiable", SCOPE, GetModifiable::new,
                "bag.copy.getUnmodifiable"));
        cases.add(new BrokenCase<>("AllModifiable", SCOPE, AllModifiable::new,
                "bag.copy.allUnmodifiable"));
        cases.add(new BrokenCase<>("MatchingModifiable", SCOPE, MatchingModifiable::new,
                "bag.copy.matchingUnmodifiable"));
        cases.add(new BrokenCase<>("ToMapModifiable", SCOPE, ToMapModifiable::new,
                "bag.copy.toMapUnmodifiable"));
        cases.add(new BrokenCase<>("LiveKeysReadOnly", SCOPE, () -> new LiveKeys(true),
                "bag.copy.resultsDoNotFollowBag"));
        cases.add(new BrokenCase<>("LiveKeysModifiable", SCOPE, () -> new LiveKeys(false),
                "bag.copy.keysUnmodifiable", "bag.copy.resultsDoNotFollowBag"));
        cases.add(new BrokenCase<>("HasAcceptsNull", SCOPE, HasAcceptsNull::new,
                "bag.null.readArguments"));
        cases.add(new BrokenCase<>("FirstAcceptsNull", SCOPE, FirstAcceptsNull::new,
                "bag.null.readArguments"));
        cases.add(new BrokenCase<>("ToStringPrintsMessages", SCOPE, ToStringPrintsMessages::new,
                "bag.safety.toStringHasNoMessage"));
        cases.add(new BrokenCase<>("ThrowsWithMarker", SCOPE, ThrowsWithMarker::new,
                "bag.safety.toStringHasNoMessage",
                "bag.read.allInKeyOrder",
                "bag.read.keysInInsertionOrder",
                "bag.read.toMapKeysToMessages",
                "bag.read.forgetRemovesKey",
                "bag.read.forgetThenAddGoesLast",
                "bag.read.numericLookingKeysStayDistinct",
                "bag.matching.keyEqualToPatternIsMatched",
                "bag.matching.starMatchesAnyText",
                "bag.matching.lineTerminatorsAreText",
                "bag.matching.wholeKeyMustMatch",
                "bag.matching.caseSensitive",
                "bag.matching.noRegex",
                "bag.matching.insertionOrder",
                "bag.matching.starAloneListsAll",
                "bag.matching.noMatchIsEmpty",
                "bag.copy.keysUnmodifiable",
                "bag.copy.getUnmodifiable",
                "bag.copy.allUnmodifiable",
                "bag.copy.matchingUnmodifiable",
                "bag.copy.toMapUnmodifiable",
                "bag.copy.resultsDoNotFollowBag",
                "bag.null.readArguments"));
        return cases;
    }

    private static Map<String, List<String>> collect(MessageBag bag, Predicate<String> test) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String key : bag.keys()) {
            if (test.test(key)) {
                result.put(key, bag.get(key));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static Map<String, List<String>> freeze(Map<String, List<String>> source) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : source.entrySet()) {
            result.put(entry.getKey(),
                    Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(result);
    }

    private static int dotsIn(String text) {
        int dots = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '.') {
                dots++;
            }
        }
        return dots;
    }

    private static class ExactKeyWinsAlone extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            if (has(pattern)) {
                return collect(this, pattern::equals);
            }
            return super.matching(pattern);
        }
    }

    private static class StarStopsAtLineTerminators extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            return collect(this, key -> !hasLineTerminator(key) && matchesPattern(pattern, key));
        }

        private static boolean hasLineTerminator(String key) {
            return key.indexOf('\n') >= 0 || key.indexOf('\r') >= 0
                    || key.indexOf('\u2028') >= 0 || key.indexOf('\u0085') >= 0;
        }
    }

    private static class IgnoresTrailingLineFeed extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            return collect(this, key -> matchesPattern(pattern, withoutTrailingLineFeed(key)));
        }

        private static String withoutTrailingLineFeed(String key) {
            return key.endsWith("\n") ? key.substring(0, key.length() - 1) : key;
        }
    }

    private static class StarStopsAtDots extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            if (has(pattern)) {
                return super.matching(pattern);
            }
            int dots = dotsIn(pattern);
            return collect(this, key -> matchesPattern(pattern, key) && dotsIn(key) == dots);
        }
    }

    private static class PrefixMatching extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            return has(pattern) ? super.matching(pattern) : super.matching(pattern + "*");
        }
    }

    private static class IgnoresCase extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            if (has(pattern)) {
                return super.matching(pattern);
            }
            String lowerPattern = pattern.toLowerCase(Locale.ROOT);
            return collect(this,
                    key -> matchesPattern(lowerPattern, key.toLowerCase(Locale.ROOT)));
        }
    }

    private static class CompilesRegex extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Objects.requireNonNull(pattern, "pattern");
            if (has(pattern)) {
                return super.matching(pattern);
            }
            Pattern regex = Pattern.compile(pattern.replace("*", ".*"));
            return collect(this, key -> regex.matcher(key).matches());
        }
    }

    private static class SortsMatches extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            return Collections.unmodifiableMap(new TreeMap<>(super.matching(pattern)));
        }
    }

    private static class LoneStarFirstOnly extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Map<String, List<String>> all = super.matching(pattern);
            if (!"*".equals(pattern) || all.size() < 2) {
                return all;
            }
            Map<String, List<String>> first = new LinkedHashMap<>();
            Map.Entry<String, List<String>> entry = all.entrySet().iterator().next();
            first.put(entry.getKey(), entry.getValue());
            return Collections.unmodifiableMap(first);
        }
    }

    private static class NoMatchGivesAll extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            Map<String, List<String>> found = super.matching(pattern);
            return found.isEmpty() ? super.matching("*") : found;
        }
    }

    // ---- read bags ----

    private static class AllInAddOrder extends InMemoryMessageBag {
        private final List<String> order = new ArrayList<>();

        @Override
        public MessageBag add(String key, String message) {
            boolean isNew = !get(key).contains(message);
            super.add(key, message);
            if (isNew) {
                order.add(message);
            }
            return this;
        }

        @Override
        public List<String> all() {
            return Collections.unmodifiableList(new ArrayList<>(order));
        }
    }

    private static class KeysSorted extends InMemoryMessageBag {
        @Override
        public Set<String> keys() {
            return Collections.unmodifiableSet(new TreeSet<>(super.keys()));
        }
    }

    private static class ToMapSorted extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> toMap() {
            return Collections.unmodifiableMap(new TreeMap<>(super.toMap()));
        }
    }

    private static class CountsKeys extends InMemoryMessageBag {
        @Override
        public int count() {
            return keys().size();
        }
    }

    private static class NotEmptyAlwaysTrue extends InMemoryMessageBag {
        @Override
        public boolean isNotEmpty() {
            return true;
        }
    }

    private static class ForgetLeavesKey extends InMemoryMessageBag {
        private final Set<String> forgotten = new LinkedHashSet<>();

        @Override
        public MessageBag forget(String key) {
            super.forget(key);
            forgotten.add(key);
            return this;
        }

        @Override
        public Set<String> keys() {
            Set<String> result = new LinkedHashSet<>(super.keys());
            result.addAll(forgotten);
            return Collections.unmodifiableSet(result);
        }
    }

    private static class ForgetUnknownReturnsNull extends InMemoryMessageBag {
        @Override
        public MessageBag forget(String key) {
            if (!has(key)) {
                return null;
            }
            return super.forget(key);
        }
    }

    private static class KeepsFirstSlot extends InMemoryMessageBag {
        private final Set<String> everAdded = new LinkedHashSet<>();

        @Override
        public MessageBag add(String key, String message) {
            super.add(key, message);
            everAdded.add(key);
            return this;
        }

        @Override
        public Set<String> keys() {
            Set<String> live = super.keys();
            Set<String> result = new LinkedHashSet<>();
            for (String key : everAdded) {
                if (live.contains(key)) {
                    result.add(key);
                }
            }
            return Collections.unmodifiableSet(result);
        }
    }

    // ---- copy bags ----

    private static class KeysModifiable extends InMemoryMessageBag {
        @Override
        public Set<String> keys() {
            return new LinkedHashSet<>(super.keys());
        }
    }

    private static class GetModifiable extends InMemoryMessageBag {
        @Override
        public List<String> get(String key) {
            return new ArrayList<>(super.get(key));
        }

        @Override
        public Map<String, List<String>> matching(String pattern) {
            return freeze(super.matching(pattern));
        }

        @Override
        public Map<String, List<String>> toMap() {
            return freeze(super.toMap());
        }
    }

    private static class AllModifiable extends InMemoryMessageBag {
        @Override
        public List<String> all() {
            return new ArrayList<>(super.all());
        }
    }

    private static class MatchingModifiable extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> matching(String pattern) {
            return new LinkedHashMap<>(super.matching(pattern));
        }
    }

    private static class ToMapModifiable extends InMemoryMessageBag {
        @Override
        public Map<String, List<String>> toMap() {
            return new LinkedHashMap<>(super.toMap());
        }
    }

    private static class LiveKeys extends InMemoryMessageBag {
        private final Set<String> own = new LinkedHashSet<>();
        private final boolean isReadOnly;

        LiveKeys(boolean isReadOnly) {
            this.isReadOnly = isReadOnly;
        }

        @Override
        public MessageBag add(String key, String message) {
            super.add(key, message);
            own.add(key);
            return this;
        }

        @Override
        public MessageBag forget(String key) {
            super.forget(key);
            own.remove(key);
            return this;
        }

        @Override
        public Set<String> keys() {
            return isReadOnly ? Collections.unmodifiableSet(own) : own;
        }
    }

    // ---- null and safety bags ----

    private static class HasAcceptsNull extends InMemoryMessageBag {
        @Override
        public boolean has(String key) {
            return key != null && super.has(key);
        }
    }

    private static class FirstAcceptsNull extends InMemoryMessageBag {
        @Override
        public Optional<String> first(String key) {
            return key == null ? Optional.empty() : super.first(key);
        }
    }

    private static class ToStringPrintsMessages extends InMemoryMessageBag {
        @Override
        public String toString() {
            return getClass().getSimpleName() + all();
        }
    }

    static class ThrowsWithMarker extends InMemoryMessageBag {
        @Override
        public Set<String> keys() {
            throw new IllegalStateException(SECRET);
        }

        @Override
        public List<String> get(String key) {
            throw new IllegalStateException(SECRET);
        }

        @Override
        public Map<String, List<String>> matching(String pattern) {
            throw new IllegalStateException(SECRET);
        }

        @Override
        public List<String> all() {
            throw new IllegalStateException(SECRET);
        }

        @Override
        public Map<String, List<String>> toMap() {
            throw new IllegalStateException(SECRET);
        }

        @Override
        public String toString() {
            throw new IllegalStateException(SECRET);
        }
    }
}

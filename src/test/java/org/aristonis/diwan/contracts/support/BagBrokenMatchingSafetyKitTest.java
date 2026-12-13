// --- about start ---
// desc: Tests that each matching, read, copy, null and safety rule of the message bag kit fails
// by name on a bag that breaks only that rule.
// outline: BagBrokenMatchingSafetyKitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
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
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.config.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.MessageBagContract;
import org.junit.jupiter.api.Test;

class BagBrokenMatchingSafetyKitTest {

    private static final String SECRET = "secret-value-42";
    private static final int OWN_CHECK_COUNT = 26;
    private static final List<String> OWN_PREFIXES = Arrays.asList(
            "bag.matching.", "bag.read.", "bag.copy.", "bag.null.", "bag.safety.");

    private static List<ContractCheck> ownChecks(Supplier<? extends MessageBag> factory) {
        return new MessageBagContract(factory).checks().stream()
                .filter(check -> OWN_PREFIXES.stream().anyMatch(check.name()::startsWith))
                .collect(Collectors.toList());
    }

    private static Set<String> failedOwn(Supplier<? extends MessageBag> factory) {
        return KitCheckNames.failedNames(ownChecks(factory));
    }

    private static Set<String> setOf(String... names) {
        return new HashSet<>(Arrays.asList(names));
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

    @Test
    void ownGroupsHoldTheShippedCheckCount() {
        // Act
        List<ContractCheck> checks = ownChecks(InMemoryMessageBag::new);

        // Assert
        assertEquals(OWN_CHECK_COUNT, checks.size());
    }

    @Test
    void correctBagPassesEveryOwnCheck() {
        // Act
        Set<String> failed = failedOwn(InMemoryMessageBag::new);

        // Assert
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    // ---- matching ----

    @Test
    void bagReturningOnlyTheKeyEqualToThePatternFailsKeyEqualToPatternIsMatched() {
        // Act
        Set<String> failed = failedOwn(ExactKeyWinsAlone::new);

        // Assert
        assertEquals(setOf("bag.matching.keyEqualToPatternIsMatched"), failed);
    }

    @Test
    void bagWhoseStarStopsAtLineTerminatorsFailsLineTerminatorsAreText() {
        // Act
        Set<String> failed = failedOwn(StarStopsAtLineTerminators::new);

        // Assert
        assertEquals(setOf("bag.matching.lineTerminatorsAreText"), failed);
    }

    @Test
    void bagIgnoringATrailingLineFeedFailsLineTerminatorsAreText() {
        // Act
        Set<String> failed = failedOwn(IgnoresTrailingLineFeed::new);

        // Assert
        assertEquals(setOf("bag.matching.lineTerminatorsAreText"), failed);
    }

    @Test
    void bagWhoseStarStopsAtDotsFailsStarMatchesAnyText() {
        // Act
        Set<String> failed = failedOwn(StarStopsAtDots::new);

        // Assert
        assertEquals(setOf("bag.matching.starMatchesAnyText"), failed);
    }

    @Test
    void bagMatchingKeyPrefixesFailsWholeKeyMustMatch() {
        // Act
        Set<String> failed = failedOwn(PrefixMatching::new);

        // Assert
        assertEquals(setOf("bag.matching.wholeKeyMustMatch",
                "bag.matching.lineTerminatorsAreText"), failed);
    }

    @Test
    void bagIgnoringCaseFailsCaseSensitive() {
        // Act
        Set<String> failed = failedOwn(IgnoresCase::new);

        // Assert
        assertEquals(setOf("bag.matching.caseSensitive"), failed);
    }

    @Test
    void bagCompilingPatternAsRegexFailsNoRegex() {
        // Act
        Set<String> failed = failedOwn(CompilesRegex::new);

        // Assert
        assertEquals(setOf("bag.matching.noRegex", "bag.matching.lineTerminatorsAreText"),
                failed);
    }

    @Test
    void bagSortingMatchedKeysFailsTheOrderRules() {
        // Act
        Set<String> failed = failedOwn(SortsMatches::new);

        // Assert
        assertEquals(setOf("bag.matching.keyEqualToPatternIsMatched",
                "bag.matching.starMatchesAnyText", "bag.matching.lineTerminatorsAreText",
                "bag.matching.insertionOrder", "bag.matching.starAloneListsAll"), failed);
    }

    @Test
    void bagListingOneKeyForLoneStarFailsStarAloneListsAll() {
        // Act
        Set<String> failed = failedOwn(LoneStarFirstOnly::new);

        // Assert
        assertEquals(setOf("bag.matching.starAloneListsAll"), failed);
    }

    @Test
    void bagFallingBackToAllOnNoMatchFailsNoMatchIsEmpty() {
        // Act
        Set<String> failed = failedOwn(NoMatchGivesAll::new);

        // Assert
        assertEquals(setOf("bag.matching.noMatchIsEmpty"), failed);
    }

    // ---- read ----

    @Test
    void bagListingMessagesInAddOrderFailsAllInKeyOrder() {
        // Act
        Set<String> failed = failedOwn(AllInAddOrder::new);

        // Assert
        assertEquals(setOf("bag.read.allInKeyOrder"), failed);
    }

    @Test
    void bagSortingKeysFailsKeyOrderRules() {
        // Act
        Set<String> failed = failedOwn(KeysSorted::new);

        // Assert
        assertEquals(setOf("bag.read.keysInInsertionOrder", "bag.read.forgetThenAddGoesLast",
                "bag.read.numericLookingKeysStayDistinct"), failed);
    }

    @Test
    void bagSortingToMapFailsToMapKeysToMessages() {
        // Act
        Set<String> failed = failedOwn(ToMapSorted::new);

        // Assert
        assertEquals(setOf("bag.read.toMapKeysToMessages"), failed);
    }

    @Test
    void bagCountingKeysFailsCountIsMessages() {
        // Act
        Set<String> failed = failedOwn(CountsKeys::new);

        // Assert
        assertEquals(setOf("bag.read.countIsMessages"), failed);
    }

    @Test
    void bagWithAlwaysTrueIsNotEmptyFailsIsEmptyFollowsCount() {
        // Act
        Set<String> failed = failedOwn(NotEmptyAlwaysTrue::new);

        // Assert
        assertEquals(setOf("bag.read.isEmptyFollowsCount"), failed);
    }

    @Test
    void bagKeepingForgottenKeyFailsForgetRemovesKey() {
        // Act
        Set<String> failed = failedOwn(ForgetLeavesKey::new);

        // Assert
        assertEquals(setOf("bag.read.forgetRemovesKey"), failed);
    }

    @Test
    void bagReturningNullOnForgetOfUnknownKeyFailsForgetUnknownKey() {
        // Act
        Set<String> failed = failedOwn(ForgetUnknownReturnsNull::new);

        // Assert
        assertEquals(setOf("bag.read.forgetUnknownKey"), failed);
    }

    @Test
    void bagKeepingFirstSlotOfForgottenKeyFailsForgetThenAddGoesLast() {
        // Act
        Set<String> failed = failedOwn(KeepsFirstSlot::new);

        // Assert
        assertEquals(setOf("bag.read.forgetThenAddGoesLast"), failed);
    }

    // ---- copy ----

    @Test
    void bagWithModifiableKeysFailsKeysUnmodifiable() {
        // Act
        Set<String> failed = failedOwn(KeysModifiable::new);

        // Assert
        assertEquals(setOf("bag.copy.keysUnmodifiable"), failed);
    }

    @Test
    void bagWithModifiableGetListFailsGetUnmodifiable() {
        // Act
        Set<String> failed = failedOwn(GetModifiable::new);

        // Assert
        assertEquals(setOf("bag.copy.getUnmodifiable"), failed);
    }

    @Test
    void bagWithModifiableAllFailsAllUnmodifiable() {
        // Act
        Set<String> failed = failedOwn(AllModifiable::new);

        // Assert
        assertEquals(setOf("bag.copy.allUnmodifiable"), failed);
    }

    @Test
    void bagWithModifiableMatchingMapFailsMatchingUnmodifiable() {
        // Act
        Set<String> failed = failedOwn(MatchingModifiable::new);

        // Assert
        assertEquals(setOf("bag.copy.matchingUnmodifiable"), failed);
    }

    @Test
    void bagWithModifiableToMapFailsToMapUnmodifiable() {
        // Act
        Set<String> failed = failedOwn(ToMapModifiable::new);

        // Assert
        assertEquals(setOf("bag.copy.toMapUnmodifiable"), failed);
    }

    @Test
    void bagReturningLiveReadOnlyKeysFailsResultsDoNotFollowBag() {
        // Act
        Set<String> failed = failedOwn(() -> new LiveKeys(true));

        // Assert
        assertEquals(setOf("bag.copy.resultsDoNotFollowBag"), failed);
    }

    @Test
    void bagReturningLiveModifiableKeysFailsBothCopyRules() {
        // Act
        Set<String> failed = failedOwn(() -> new LiveKeys(false));

        // Assert
        assertEquals(setOf("bag.copy.keysUnmodifiable", "bag.copy.resultsDoNotFollowBag"),
                failed);
    }

    // ---- null and safety ----

    @Test
    void bagAcceptingNullInHasFailsReadArguments() {
        // Act
        Set<String> failed = failedOwn(HasAcceptsNull::new);

        // Assert
        assertEquals(setOf("bag.null.readArguments"), failed);
    }

    @Test
    void bagAcceptingNullInFirstFailsReadArguments() {
        // Act
        Set<String> failed = failedOwn(FirstAcceptsNull::new);

        // Assert
        assertEquals(setOf("bag.null.readArguments"), failed);
    }

    @Test
    void bagPrintingMessagesInToStringFailsToStringHasNoMessage() {
        // Act
        Set<String> failed = failedOwn(ToStringPrintsMessages::new);

        // Assert
        assertEquals(setOf("bag.safety.toStringHasNoMessage"), failed);
    }

    @Test
    void bagThrowingFromToStringFailsToStringHasNoMessage() {
        // Act
        Set<String> failed = failedOwn(ThrowsWithMarker::new);

        // Assert
        assertTrue(failed.contains("bag.safety.toStringHasNoMessage"), "failed: " + failed);
    }

    @Test
    void throwingBagLeavesNoMarkerValueInTheTrace() {
        // Arrange
        MessageBagContract kit = new MessageBagContract(ThrowsWithMarker::new);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        KitFailureTrace.assertNoValue(failure, SECRET);
    }

    // ---- matching bags ----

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

    private static class ThrowsWithMarker extends InMemoryMessageBag {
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

// --- about start ---
// desc: Tests the add, merge, has, first and get rules of the bag kit: one broken bag per rule
// fails exactly that rule.
// outline: BagBrokenAddMergeReadKitTest
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.MessageBagContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class BagBrokenAddMergeReadKitTest {

    private static final List<String> PREFIXES = List.of(
            "bag.add.", "bag.merge.", "bag.has.", "bag.first.", "bag.get.");
    private static final int TABLE_CHECK_COUNT = 26;

    private static boolean isInTable(ContractCheck check) {
        return PREFIXES.stream().anyMatch(prefix -> check.name().startsWith(prefix));
    }

    private static List<ContractCheck> tableChecks(Supplier<? extends MessageBag> factory) {
        return new MessageBagContract(factory).checks().stream()
                .filter(BagBrokenAddMergeReadKitTest::isInTable)
                .collect(Collectors.toList());
    }

    private static Arguments row(Supplier<MessageBag> factory, String... failing) {
        Set<String> expected = new LinkedHashSet<>();
        Collections.addAll(expected, failing);
        return Arguments.of(expected, factory);
    }

    static Stream<Arguments> brokenBags() {
        return Stream.of(
                row(StoresChangedText::new, "bag.add.storesMessage", "bag.add.emptyKeyIsAKey"),
                row(DuplicatesOnAdd::new, "bag.add.skipsSameMessageUnderKey"),
                row(DropsMessageHeldUnderOtherKey::new,
                        "bag.add.sameMessageUnderOtherKey", "bag.merge.selfMergeChangesNothing"),
                row(IgnoresCaseOnAdd::new, "bag.add.differsByCase"),
                row(AddReturnsOtherBag::new, "bag.add.returnsSameBag"),
                row(AddWrongKeyInError::new, "bag.add.emptyMessageRejected"),
                row(AddLeavesKeyOnError::new, "bag.add.emptyMessageLeavesBagUnchanged"),
                row(AddDropsEmptyKey::new, "bag.add.emptyKeyIsAKey"),
                row(AddAcceptsNullKey::new, "bag.add.nullArguments"),
                row(MergeKeepsDuplicates::new,
                        "bag.merge.skipsDuplicates", "bag.merge.selfMergeChangesNothing"),
                row(MergeIgnoresProvider::new, "bag.merge.fromProvider"),
                row(MergeReturnsOtherBag::new, "bag.merge.returnsSameBag"),
                row(MergeDropsEmptyMessages::new,
                        "bag.merge.emptyMessageRejected", "bag.merge.emptyMessageAddsNothing"),
                row(MergeNotAtomic::new, "bag.merge.emptyMessageAddsNothing"),
                row(MergeCreatesKeyForEmptyList::new, "bag.merge.emptyListCreatesNoKey"),
                row(MergeKeepsSource::new, "bag.merge.copiesSource", "bag.merge.readsSourceOnce"),
                row(MergeReadsSourceTwice::new, "bag.merge.readsSourceOnce"),
                row(SelfMergeDropsKeys::new, "bag.merge.selfMergeChangesNothing"),
                row(MergeAcceptsNullProvider::new, "bag.merge.nullArguments"),
                row(HasOneKeyTrueForAny::new, "bag.has.oneKey"),
                row(HasAnyKeyEnough::new, "bag.has.allKeysNeeded"),
                row(HasEmptyCollectionFalse::new, "bag.has.emptyCollectionIsTrue"),
                row(FirstNullOnEmptyBag::new, "bag.first.emptyBag"),
                row(FirstOfKeyIsLast::new, "bag.first.ofBagAndKey"),
                row(GetReadsPattern::new, "bag.get.exactKeyOnly"),
                row(GetSorted::new, "bag.get.messagesInAddOrder"));
    }

    @Test
    void tableCoversEveryAddMergeHasFirstAndGetCheck() {
        // Arrange
        Set<String> covered = new LinkedHashSet<>();
        brokenBags().forEach(arguments -> {
            @SuppressWarnings("unchecked")
            Set<String> names = (Set<String>) arguments.get()[0];
            covered.addAll(names);
        });

        // Act
        Set<String> existing = tableChecks(InMemoryMessageBag::new).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Assert
        assertEquals(TABLE_CHECK_COUNT, existing.size());
        assertEquals(existing, covered);
    }

    @Test
    void correctBagPassesTheTableChecks() {
        // Arrange
        List<ContractCheck> checks = tableChecks(InMemoryMessageBag::new);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertFalse(checks.isEmpty());
        assertEquals(Collections.emptySet(), failed);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenBags")
    void brokenBagFailsExactlyTheBrokenRule(
            Set<String> expected, Supplier<MessageBag> factory) {
        // Arrange
        List<ContractCheck> checks = tableChecks(factory);

        // Act
        Set<String> failed = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(expected, failed);
    }

    private static List<String> plus(List<String> base, List<String> extra) {
        if (extra == null) {
            return base;
        }
        List<String> all = new ArrayList<>(base);
        all.addAll(extra);
        return Collections.unmodifiableList(all);
    }

    private static class StoresChangedText extends InMemoryMessageBag {
        private boolean isMerged;

        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            isMerged = true;
            return super.merge(source);
        }

        @Override
        public List<String> get(String key) {
            List<String> list = super.get(key);
            if (!isMerged && count() == 1 && list.size() == 1) {
                return Collections.singletonList(list.get(0) + "!");
            }
            return list;
        }
    }

    private static class DuplicatesOnAdd extends InMemoryMessageBag {
        private final Map<String, List<String>> extras = new LinkedHashMap<>();
        private boolean isMerging;

        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            isMerging = true;
            try {
                return super.merge(source);
            } finally {
                isMerging = false;
            }
        }

        @Override
        public MessageBag add(String key, String message) {
            if (!isMerging && get(key).contains(message)) {
                extras.computeIfAbsent(key, k -> new ArrayList<>()).add(message);
            }
            return super.add(key, message);
        }

        @Override
        public List<String> get(String key) {
            List<String> base = super.get(key);
            return plus(base, extras.get(key));
        }
    }

    private static class DropsMessageHeldUnderOtherKey extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            if (message != null && all().contains(message)) {
                return this;
            }
            return super.add(key, message);
        }
    }

    private static class IgnoresCaseOnAdd extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(message, "message");
            for (String held : get(key)) {
                if (held.equalsIgnoreCase(message)) {
                    return this;
                }
            }
            return super.add(key, message);
        }
    }

    private static class AddReturnsOtherBag extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            super.add(key, message);
            return new InMemoryMessageBag();
        }
    }

    private static class AddWrongKeyInError extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            if (message != null && message.isEmpty()) {
                throw new DiwanContractsMessageEmptyException("other");
            }
            return super.add(key, message);
        }
    }

    private static class AddLeavesKeyOnError extends InMemoryMessageBag {
        private final Set<String> leftKeys = new LinkedHashSet<>();

        @Override
        public MessageBag add(String key, String message) {
            try {
                return super.add(key, message);
            } catch (DiwanContractsMessageBagException error) {
                leftKeys.add(key);
                throw error;
            }
        }

        @Override
        public Set<String> keys() {
            Set<String> all = new LinkedHashSet<>(super.keys());
            all.addAll(leftKeys);
            return all;
        }
    }

    private static class AddDropsEmptyKey extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            Objects.requireNonNull(key, "key");
            if (key.isEmpty()) {
                return this;
            }
            return super.add(key, message);
        }
    }

    private static class AddAcceptsNullKey extends InMemoryMessageBag {
        @Override
        public MessageBag add(String key, String message) {
            if (key == null) {
                return this;
            }
            return super.add(key, message);
        }
    }

    private static class MergeKeepsDuplicates extends InMemoryMessageBag {
        private final Map<String, List<String>> extras = new LinkedHashMap<>();

        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            Map<String, List<String>> before = toMap();
            MessageBag result = super.merge(source);
            for (Map.Entry<String, List<String>> entry : source.entrySet()) {
                List<String> held = before.getOrDefault(entry.getKey(), Collections.emptyList());
                for (String message : entry.getValue()) {
                    if (held.contains(message)) {
                        extras.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                                .add(message);
                    }
                }
            }
            return result;
        }

        @Override
        public List<String> get(String key) {
            List<String> base = super.get(key);
            return plus(base, extras.get(key));
        }
    }

    private static class MergeIgnoresProvider extends InMemoryMessageBag {
        @Override
        public MessageBag merge(MessageProvider provider) {
            Objects.requireNonNull(provider, "provider");
            return this;
        }
    }

    private static class MergeReturnsOtherBag extends InMemoryMessageBag {
        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            super.merge(source);
            return new InMemoryMessageBag();
        }
    }

    private static class MergeDropsEmptyMessages extends InMemoryMessageBag {
        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            Objects.requireNonNull(source, "messages");
            Map<String, List<String>> kept = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> entry : source.entrySet()) {
                List<String> copy = new ArrayList<>(entry.getValue());
                copy.removeIf(String::isEmpty);
                kept.put(entry.getKey(), copy);
            }
            return super.merge(kept);
        }
    }

    private static class MergeNotAtomic extends InMemoryMessageBag {
        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            Objects.requireNonNull(source, "messages");
            for (Map.Entry<String, List<String>> entry : source.entrySet()) {
                for (String message : entry.getValue()) {
                    add(entry.getKey(), message);
                }
            }
            return this;
        }
    }

    private static class MergeCreatesKeyForEmptyList extends InMemoryMessageBag {
        private final Set<String> emptyKeys = new LinkedHashSet<>();

        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            MessageBag result = super.merge(source);
            for (Map.Entry<String, List<String>> entry : source.entrySet()) {
                if (entry.getValue().isEmpty()) {
                    emptyKeys.add(entry.getKey());
                }
            }
            return result;
        }

        @Override
        public Set<String> keys() {
            Set<String> all = new LinkedHashSet<>(super.keys());
            all.addAll(emptyKeys);
            return all;
        }
    }

    private static class MergeKeepsSource extends InMemoryMessageBag {
        private Map<String, List<String>> live;

        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            MessageBag result = super.merge(source);
            live = source;
            return result;
        }

        @Override
        public Set<String> keys() {
            Set<String> all = new LinkedHashSet<>(super.keys());
            if (live != null) {
                for (Map.Entry<String, List<String>> entry : live.entrySet()) {
                    if (!entry.getValue().isEmpty()) {
                        all.add(entry.getKey());
                    }
                }
            }
            return all;
        }

        @Override
        public List<String> get(String key) {
            if (live != null && live.containsKey(key)) {
                return Collections.unmodifiableList(new ArrayList<>(live.get(key)));
            }
            return super.get(key);
        }
    }

    private static class MergeReadsSourceTwice extends InMemoryMessageBag {
        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            Objects.requireNonNull(source, "messages");
            for (Map.Entry<String, List<String>> entry : source.entrySet()) {
                for (String message : entry.getValue()) {
                    if (message.isEmpty()) {
                        throw new DiwanContractsMessageEmptyException(entry.getKey());
                    }
                }
            }
            return super.merge(source);
        }
    }

    private static class SelfMergeDropsKeys extends InMemoryMessageBag {
        @Override
        public MessageBag merge(Map<String, List<String>> source) {
            Objects.requireNonNull(source, "messages");
            if (!source.isEmpty() && source.equals(toMap())) {
                for (String key : source.keySet()) {
                    forget(key);
                    break;
                }
                return this;
            }
            return super.merge(source);
        }
    }

    private static class MergeAcceptsNullProvider extends InMemoryMessageBag {
        @Override
        public MessageBag merge(MessageProvider provider) {
            if (provider == null) {
                return this;
            }
            return super.merge(provider);
        }
    }

    private static class HasOneKeyTrueForAny extends InMemoryMessageBag {
        @Override
        public boolean has(String key) {
            Objects.requireNonNull(key, "key");
            return !isEmpty();
        }

        @Override
        public boolean has(java.util.Collection<String> wanted) {
            Objects.requireNonNull(wanted, "keys");
            return keys().containsAll(wanted);
        }
    }

    private static class HasAnyKeyEnough extends InMemoryMessageBag {
        @Override
        public boolean has(java.util.Collection<String> wanted) {
            Objects.requireNonNull(wanted, "keys");
            if (wanted.isEmpty()) {
                return true;
            }
            for (String key : wanted) {
                if (has(key)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static class HasEmptyCollectionFalse extends InMemoryMessageBag {
        @Override
        public boolean has(java.util.Collection<String> wanted) {
            return !wanted.isEmpty() && super.has(wanted);
        }
    }

    private static class FirstNullOnEmptyBag extends InMemoryMessageBag {
        @Override
        public Optional<String> first() {
            if (isEmpty()) {
                return null;
            }
            return super.first();
        }
    }

    private static class FirstOfKeyIsLast extends InMemoryMessageBag {
        @Override
        public Optional<String> first(String key) {
            List<String> list = get(key);
            if (list.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(list.get(list.size() - 1));
        }
    }

    private static class GetReadsPattern extends InMemoryMessageBag {
        @Override
        public List<String> get(String key) {
            if (key.indexOf('*') < 0) {
                return super.get(key);
            }
            List<String> result = new ArrayList<>();
            for (String held : keys()) {
                if (matchesPattern(key, held)) {
                    result.addAll(super.get(held));
                }
            }
            return result;
        }
    }

    private static class GetSorted extends InMemoryMessageBag {
        @Override
        public List<String> get(String key) {
            List<String> sorted = new ArrayList<>(super.get(key));
            Collections.sort(sorted);
            return Collections.unmodifiableList(sorted);
        }
    }
}

// --- about start ---
// desc: Broken message bags for the add, merge, has, first and get rules of the bag kit, each
// paired with the checks it must fail.
// outline: BrokenBagAddMergeRead, cases, plus, StoresChangedText, DuplicatesOnAdd,
// DropsMessageHeldUnderOtherKey, IgnoresCaseOnAdd, AddReturnsOtherBag, AddWrongKeyInError,
// AddLeavesKeyOnError, AddDropsEmptyKey, AddAcceptsNullKey, MergeKeepsDuplicates,
// MergeIgnoresProvider, MergeReturnsOtherBag, MergeDropsEmptyMessages, MergeNotAtomic,
// MergeCreatesKeyForEmptyList, MergeKeepsSource, MergeReadsSourceTwice, SelfMergeDropsKeys,
// MergeAcceptsNullProvider, HasOneKeyTrueForAny, HasAnyKeyEnough, HasEmptyCollectionFalse,
// FirstNullOnEmptyBag, FirstOfKeyIsLast, GetReadsPattern, GetSorted
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.DiwanContractsMessageBagException;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.support.MessageProvider;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken message bags for the add, merge, has, first and get rules of the bag kit.
 *
 * <p>Each case is one bag that breaks a single rule, with the exact set of kit checks it must
 * fail. The scope {@code bag.} selects the bag checks; the add, merge, has, first and get
 * checks are the ones these bags are judged by. The list holds 26 cases; the runner pins that
 * count.
 */
final class BrokenBagAddMergeRead {

    private static final String SCOPE = "bag.";

    /** The check families of this table; the runner compares failed names only within them. */
    static final List<String> PREFIXES = List.of(
            "bag.add.", "bag.merge.", "bag.has.", "bag.first.", "bag.get.");

    /** The number of checks the prefixes cover; every one is broken by at least one row. */
    static final int TABLE_CHECK_COUNT = 26;

    private BrokenBagAddMergeRead() {}

    /**
     * Lists every broken bag of this family.
     *
     * @return the cases, in a fixed order, never {@code null}
     */
    static List<BrokenCase<Supplier<MessageBag>>> cases() {
        List<BrokenCase<Supplier<MessageBag>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("StoresChangedText", SCOPE, StoresChangedText::new,
                "bag.add.storesMessage", "bag.add.emptyKeyIsAKey"));
        cases.add(new BrokenCase<>("DuplicatesOnAdd", SCOPE, DuplicatesOnAdd::new,
                "bag.add.skipsSameMessageUnderKey"));
        cases.add(new BrokenCase<>("DropsMessageHeldUnderOtherKey",
                SCOPE, DropsMessageHeldUnderOtherKey::new,
                "bag.add.sameMessageUnderOtherKey", "bag.merge.selfMergeChangesNothing"));
        cases.add(new BrokenCase<>("IgnoresCaseOnAdd", SCOPE, IgnoresCaseOnAdd::new,
                "bag.add.differsByCase"));
        cases.add(new BrokenCase<>("AddReturnsOtherBag", SCOPE, AddReturnsOtherBag::new,
                "bag.add.returnsSameBag"));
        cases.add(new BrokenCase<>("AddWrongKeyInError", SCOPE, AddWrongKeyInError::new,
                "bag.add.emptyMessageRejected"));
        cases.add(new BrokenCase<>("AddLeavesKeyOnError", SCOPE, AddLeavesKeyOnError::new,
                "bag.add.emptyMessageLeavesBagUnchanged"));
        cases.add(new BrokenCase<>("AddDropsEmptyKey", SCOPE, AddDropsEmptyKey::new,
                "bag.add.emptyKeyIsAKey"));
        cases.add(new BrokenCase<>("AddAcceptsNullKey", SCOPE, AddAcceptsNullKey::new,
                "bag.add.nullArguments"));
        cases.add(new BrokenCase<>("MergeKeepsDuplicates", SCOPE, MergeKeepsDuplicates::new,
                "bag.merge.skipsDuplicates", "bag.merge.selfMergeChangesNothing"));
        cases.add(new BrokenCase<>("MergeIgnoresProvider", SCOPE, MergeIgnoresProvider::new,
                "bag.merge.fromProvider"));
        cases.add(new BrokenCase<>("MergeReturnsOtherBag", SCOPE, MergeReturnsOtherBag::new,
                "bag.merge.returnsSameBag"));
        cases.add(new BrokenCase<>("MergeDropsEmptyMessages", SCOPE, MergeDropsEmptyMessages::new,
                "bag.merge.emptyMessageRejected", "bag.merge.emptyMessageAddsNothing"));
        cases.add(new BrokenCase<>("MergeNotAtomic", SCOPE, MergeNotAtomic::new,
                "bag.merge.emptyMessageAddsNothing"));
        cases.add(new BrokenCase<>("MergeCreatesKeyForEmptyList",
                SCOPE, MergeCreatesKeyForEmptyList::new,
                "bag.merge.emptyListCreatesNoKey"));
        cases.add(new BrokenCase<>("MergeKeepsSource", SCOPE, MergeKeepsSource::new,
                "bag.merge.copiesSource", "bag.merge.readsSourceOnce"));
        cases.add(new BrokenCase<>("MergeReadsSourceTwice", SCOPE, MergeReadsSourceTwice::new,
                "bag.merge.readsSourceOnce"));
        cases.add(new BrokenCase<>("SelfMergeDropsKeys", SCOPE, SelfMergeDropsKeys::new,
                "bag.merge.selfMergeChangesNothing"));
        cases.add(new BrokenCase<>("MergeAcceptsNullProvider",
                SCOPE, MergeAcceptsNullProvider::new,
                "bag.merge.nullArguments"));
        cases.add(new BrokenCase<>("HasOneKeyTrueForAny", SCOPE, HasOneKeyTrueForAny::new,
                "bag.has.oneKey"));
        cases.add(new BrokenCase<>("HasAnyKeyEnough", SCOPE, HasAnyKeyEnough::new,
                "bag.has.allKeysNeeded"));
        cases.add(new BrokenCase<>("HasEmptyCollectionFalse", SCOPE, HasEmptyCollectionFalse::new,
                "bag.has.emptyCollectionIsTrue"));
        cases.add(new BrokenCase<>("FirstNullOnEmptyBag", SCOPE, FirstNullOnEmptyBag::new,
                "bag.first.emptyBag"));
        cases.add(new BrokenCase<>("FirstOfKeyIsLast", SCOPE, FirstOfKeyIsLast::new,
                "bag.first.ofBagAndKey"));
        cases.add(new BrokenCase<>("GetReadsPattern", SCOPE, GetReadsPattern::new,
                "bag.get.exactKeyOnly"));
        cases.add(new BrokenCase<>("GetSorted", SCOPE, GetSorted::new,
                "bag.get.messagesInAddOrder"));
        return Collections.unmodifiableList(cases);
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
        public boolean has(Collection<String> wanted) {
            Objects.requireNonNull(wanted, "keys");
            return keys().containsAll(wanted);
        }
    }

    private static class HasAnyKeyEnough extends InMemoryMessageBag {
        @Override
        public boolean has(Collection<String> wanted) {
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
        public boolean has(Collection<String> wanted) {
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

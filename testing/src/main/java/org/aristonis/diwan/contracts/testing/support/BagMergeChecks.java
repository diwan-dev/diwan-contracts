// --- about start ---
// desc: The merge-rule checks of the message bag contract: duplicates, providers, copying.
// outline: BagMergeChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.bag;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.list;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.support.MessageProvider;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the merge rules of a message bag: skipped duplicates, merging from a provider, the
 * returned bag, empty messages, empty lists, copying, a single read of the source, merging a bag
 * into itself and null arguments.
 *
 * <p>Check names have the shape {@code bag.merge.<rule>} and never change once shipped.
 *
 * <p>Thread safety: this class holds no state; its methods are safe to call from any thread.
 */
final class BagMergeChecks {

    private static final String KEY = "a";
    private static final String FIRST = "m";
    private static final String SECOND = "n";

    private BagMergeChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty message bag; each check builds its
     *     own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("bag.merge.skipsDuplicates", () -> skipsDuplicates(factory)));
        checks.add(new ContractCheck("bag.merge.fromProvider", () -> fromProvider(factory)));
        checks.add(new ContractCheck(
                "bag.merge.returnsSameBag", () -> returnsSameBag(factory)));
        checks.add(new ContractCheck(
                "bag.merge.emptyMessageRejected", () -> emptyMessageRejected(factory)));
        checks.add(new ContractCheck(
                "bag.merge.emptyMessageAddsNothing", () -> emptyMessageAddsNothing(factory)));
        checks.add(new ContractCheck(
                "bag.merge.emptyListCreatesNoKey", () -> emptyListCreatesNoKey(factory)));
        checks.add(new ContractCheck("bag.merge.copiesSource", () -> copiesSource(factory)));
        checks.add(new ContractCheck(
                "bag.merge.readsSourceOnce", () -> readsSourceOnce(factory)));
        checks.add(new ContractCheck(
                "bag.merge.selfMergeChangesNothing", () -> selfMergeChangesNothing(factory)));
        checks.add(new ContractCheck("bag.merge.nullArguments", () -> nullArguments(factory)));
        return Collections.unmodifiableList(checks);
    }

    /** A mutable map holding one key with a mutable list of the given messages. */
    private static Map<String, List<String>> source(String... messages) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(KEY, new ArrayList<>(Arrays.asList(messages)));
        return map;
    }

    private static void skipsDuplicates(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add(KEY, FIRST);

        bag.merge(source(FIRST, SECOND));

        Verify.isTrue(Arrays.asList(FIRST, SECOND).equals(bag.get(KEY)),
                "merge must skip a message the key already holds and keep the order");
    }

    private static void fromProvider(Supplier<? extends MessageBag> factory) {
        MessageBag viaMap = bag(factory);
        viaMap.add(KEY, FIRST);
        viaMap.merge(source(FIRST, SECOND));
        MessageBag viaProvider = bag(factory);
        viaProvider.add(KEY, FIRST);
        MessageBag other = bag(factory);
        other.add(KEY, FIRST);
        other.add(KEY, SECOND);
        MessageProvider provider = () -> other;

        viaProvider.merge(provider);

        Verify.isTrue(viaMap.get(KEY).equals(viaProvider.get(KEY)),
                "merge from a provider must give the same result as merge from a map");
    }

    private static void returnsSameBag(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        MessageBag other = bag(factory);
        other.add(KEY, FIRST);

        MessageBag fromMap = bag.merge(source(FIRST));
        MessageBag fromProvider = bag.merge((MessageProvider) () -> other);

        Verify.isTrue(fromMap == bag, "merge from a map must return the same bag");
        Verify.isTrue(fromProvider == bag, "merge from a provider must return the same bag");
    }

    private static void emptyMessageRejected(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Map<String, List<String>> map = source("");

        Verify.expectCoded(
                DiwanContractsMessageEmptyException.class,
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                () -> bag.merge(map));
    }

    private static void emptyMessageAddsNothing(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Map<String, List<String>> map = source(FIRST, "");

        Verify.expectCoded(
                DiwanContractsMessageEmptyException.class,
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                () -> bag.merge(map));

        Verify.isTrue(bag.keys().isEmpty() && bag.isEmpty() && bag.count() == 0,
                "a rejected merge must add nothing to the bag");
    }

    private static void emptyListCreatesNoKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);

        bag.merge(source());

        Verify.isTrue(bag.keys().isEmpty(), "an empty list in a merge must not create a key");
    }

    private static void copiesSource(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Map<String, List<String>> map = source(FIRST);
        bag.merge(map);

        map.get(KEY).add(SECOND);
        map.put("b", new ArrayList<>(Arrays.asList(SECOND)));
        map.get(KEY).set(0, SECOND);

        Verify.isTrue(Arrays.asList(FIRST).equals(bag.get(KEY)),
                "the bag must not follow a change of the merged list");
        Verify.isTrue(bag.keys().size() == 1 && bag.keys().contains(KEY),
                "the bag must not follow a change of the merged map");
    }

    private static void readsSourceOnce(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(KEY, new ShiftingList());

        bag.merge(map);

        Verify.isTrue(list(FIRST).equals(bag.get(KEY)),
                "merge must read each source list once and keep exactly what that read gave");
        Verify.same(Integer.valueOf(1), bag.count(), "the count of the bag");
    }

    private static void selfMergeChangesNothing(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add(KEY, FIRST);
        bag.add(KEY, SECOND);
        bag.add("b", FIRST);
        Map<String, List<String>> before = bag.toMap();

        bag.merge(bag.toMap());
        bag.merge((MessageProvider) () -> bag);

        Verify.isTrue(before.equals(bag.toMap()),
                "merging a bag into itself must change none of its messages");
        Verify.same(list(KEY, "b"), new ArrayList<>(bag.keys()),
                "the keys of the bag after merging it into itself");
        Verify.same(Integer.valueOf(3), bag.count(), "the count of the bag");
    }

    /**
     * A list that answers a different content from its second traversal on: the first traversal
     * sees {@code FIRST}, every later one sees {@code SECOND}.
     */
    private static final class ShiftingList extends AbstractList<String> {

        private int traversals;

        private List<String> current() {
            traversals++;
            return Collections.singletonList(traversals == 1 ? FIRST : SECOND);
        }

        @Override
        public Iterator<String> iterator() {
            return current().iterator();
        }

        @Override
        public Object[] toArray() {
            return current().toArray();
        }

        @Override
        public <T> T[] toArray(T[] target) {
            return current().toArray(target);
        }

        @Override
        public String get(int index) {
            return Collections.singletonList(FIRST).get(index);
        }

        @Override
        public int size() {
            return 1;
        }
    }

    private static void nullArguments(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Map<String, List<String>> nullList = new LinkedHashMap<>();
        nullList.put(KEY, null);
        Map<String, List<String>> nullMessage = source((String) null);

        Verify.expectNpe(() -> bag.merge((Map<String, List<String>>) null));
        Verify.expectNpe(() -> bag.merge((MessageProvider) null));
        Verify.expectNpe(() -> bag.merge(nullList));
        Verify.expectNpe(() -> bag.merge(nullMessage));
    }
}

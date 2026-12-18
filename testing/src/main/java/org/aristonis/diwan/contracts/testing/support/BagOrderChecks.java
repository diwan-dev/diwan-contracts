// --- about start ---
// desc: The whole-bag read and forget checks of the message bag contract: order, count, forget.
// outline: BagOrderChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.bag;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.list;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the whole-bag read rules of a message bag: key and message order, {@code toMap},
 * {@code count}, {@code isEmpty}, {@code forget} and keys that look like numbers.
 *
 * <p>Check names have the shape {@code bag.read.<rule>} and never change once shipped.
 *
 * <p>Thread safety: this class is stateless and safe to use from any thread.
 */
final class BagOrderChecks {

    private BagOrderChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty bag; each check builds its own
     *     instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("bag.read.allInKeyOrder", () -> allInKeyOrder(factory)));
        checks.add(new ContractCheck(
                "bag.read.keysInInsertionOrder", () -> keysInInsertionOrder(factory)));
        checks.add(new ContractCheck(
                "bag.read.toMapKeysToMessages", () -> toMapKeysToMessages(factory)));
        checks.add(new ContractCheck("bag.read.countIsMessages", () -> countIsMessages(factory)));
        checks.add(new ContractCheck(
                "bag.read.isEmptyFollowsCount", () -> isEmptyFollowsCount(factory)));
        checks.add(new ContractCheck("bag.read.forgetRemovesKey", () -> forgetRemovesKey(factory)));
        checks.add(new ContractCheck(
                "bag.read.forgetUnknownKey", () -> forgetUnknownKey(factory)));
        checks.add(new ContractCheck(
                "bag.read.forgetThenAddGoesLast", () -> forgetThenAddGoesLast(factory)));
        checks.add(new ContractCheck(
                "bag.read.numericLookingKeysStayDistinct",
                () -> numericLookingKeysStayDistinct(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static List<String> keysOf(MessageBag bag) {
        return new ArrayList<>(bag.keys());
    }

    private static void allInKeyOrder(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("b", "m");
        bag.add("a", "n");
        bag.add("b", "o");
        Verify.isTrue(Arrays.asList("m", "o", "n").equals(bag.all()),
                "all must list the messages key by key in key order");
    }

    private static void keysInInsertionOrder(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("c", "m");
        bag.add("a", "n");
        bag.add("b", "o");
        Verify.isTrue(Arrays.asList("c", "a", "b").equals(keysOf(bag)),
                "keys must iterate in the order the keys were first added");
    }

    private static void toMapKeysToMessages(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("b", "m");
        bag.add("a", "n");
        bag.add("b", "o");
        Map<String, List<String>> expected = new LinkedHashMap<>();
        expected.put("b", Arrays.asList("m", "o"));
        expected.put("a", Collections.singletonList("n"));
        Map<String, List<String>> actual = bag.toMap();
        Verify.isTrue(actual != null && expected.equals(actual),
                "toMap must map each key to its messages");
        Verify.isTrue(Arrays.asList("b", "a").equals(new ArrayList<>(actual.keySet())),
                "toMap must keep the key order of the bag");
    }

    private static void countIsMessages(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("a", "n");
        bag.add("b", "o");
        Verify.isTrue(bag.count() == 3, "count must be the number of messages, not of keys");
    }

    private static void isEmptyFollowsCount(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Verify.isTrue(bag.count() == 0 && bag.isEmpty() && !bag.isNotEmpty(),
                "an empty bag must have count 0, be empty and not be not-empty");
        bag.add("a", "m");
        Verify.isTrue(bag.count() == 1 && !bag.isEmpty() && bag.isNotEmpty(),
                "a bag with a message must not be empty and must be not-empty");
    }

    private static void forgetRemovesKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.forget("a");
        Verify.isTrue(bag.count() == 0, "forget must remove every message of the key");
        Verify.isTrue(bag.isEmpty(), "a bag whose only key was forgotten must be empty");
        Verify.isTrue(bag.keys().isEmpty(), "a forgotten key must leave keys");
    }

    private static void forgetUnknownKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        MessageBag result = bag.forget("x");
        Verify.isTrue(result == bag, "forget must return this bag, even for an unknown key");
        Verify.isTrue(bag.count() == 1 && bag.has("a"),
                "forget of an unknown key must change nothing");
    }

    private static void forgetThenAddGoesLast(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("b", "n");
        bag.forget("a");
        bag.add("a", "o");
        Verify.isTrue(Arrays.asList("b", "a").equals(keysOf(bag)),
                "a key added again after forget must go last in keys");
    }

    private static void numericLookingKeysStayDistinct(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("10", "m");
        bag.add("2", "n");
        bag.add("01", "o");
        bag.add("1", "p");
        Verify.isTrue(list("10", "2", "01", "1").equals(keysOf(bag)),
                "keys that look like numbers must stay four text keys in insertion order");
        Verify.same(Integer.valueOf(4), bag.count(), "the count of the bag");
    }
}

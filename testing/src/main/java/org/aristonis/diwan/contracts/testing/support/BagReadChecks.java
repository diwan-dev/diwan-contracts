// --- about start ---
// desc: The lookup checks of the message bag contract: has, first and get.
// outline: BagReadChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.bag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the lookup rules of a message bag: {@code has}, {@code first} and {@code get}.
 *
 * <p>Check names have the shape {@code bag.<group>.<rule>} and never change once shipped.
 *
 * <p>Thread safety: this class is stateless and safe to use from any thread.
 */
final class BagReadChecks {

    private BagReadChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty bag; each check builds its own
     *     instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("bag.has.oneKey", () -> hasOneKey(factory)));
        checks.add(new ContractCheck("bag.has.allKeysNeeded", () -> hasAllKeysNeeded(factory)));
        checks.add(new ContractCheck(
                "bag.has.emptyCollectionIsTrue", () -> hasEmptyCollectionIsTrue(factory)));
        checks.add(new ContractCheck("bag.first.emptyBag", () -> firstEmptyBag(factory)));
        checks.add(new ContractCheck("bag.first.ofBagAndKey", () -> firstOfBagAndKey(factory)));
        checks.add(new ContractCheck("bag.get.exactKeyOnly", () -> getExactKeyOnly(factory)));
        checks.add(new ContractCheck(
                "bag.get.messagesInAddOrder", () -> getMessagesInAddOrder(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void hasOneKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        Verify.isTrue(bag.has("a"), "has must be true for a key that holds a message");
        Verify.isTrue(!bag.has("b"), "has must be false for a key that holds no message");
    }

    private static void hasAllKeysNeeded(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("b", "n");
        Verify.isTrue(!bag.has(Arrays.asList("a", "c")),
                "has of keys must be false when one is missing");
        Verify.isTrue(bag.has(Arrays.asList("a", "b")),
                "has of keys must be true when all are held");
    }

    private static void hasEmptyCollectionIsTrue(Supplier<? extends MessageBag> factory) {
        Verify.isTrue(bag(factory).has(Collections.<String>emptyList()),
                "has of an empty collection must be true, even on an empty bag");
    }

    private static void firstEmptyBag(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Optional<String> any = bag.first();
        Optional<String> keyed = bag.first("a");
        Verify.isTrue(any != null && !any.isPresent(), "first of an empty bag must be empty");
        Verify.isTrue(keyed != null && !keyed.isPresent(),
                "first of a key on an empty bag must be empty");
    }

    private static void firstOfBagAndKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("b", "o");
        bag.add("b", "p");
        Verify.isTrue(bag.first().isPresent() && "m".equals(bag.first().get()),
                "first must be the first message of the first key");
        Verify.isTrue(bag.first("b").isPresent() && "o".equals(bag.first("b").get()),
                "first of a key must be the first message of that key");
    }

    private static void getExactKeyOnly(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a.b", "m");
        bag.add("a.c", "n");
        List<String> pattern = bag.get("a.*");
        List<String> unknown = bag.get("x");
        Verify.isTrue(pattern != null && pattern.isEmpty(),
                "get must never read a key as a pattern");
        Verify.isTrue(unknown != null && unknown.isEmpty(),
                "get of an unknown key must be empty");
        Verify.isTrue(Collections.singletonList("m").equals(bag.get("a.b")),
                "get must return the messages of the exact key");
    }

    private static void getMessagesInAddOrder(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "z");
        bag.add("a", "b");
        bag.add("a", "m");
        Verify.isTrue(Arrays.asList("z", "b", "m").equals(bag.get("a")),
                "get must return the messages in the order they were added");
    }
}

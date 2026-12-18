// --- about start ---
// desc: The add-rule checks of the message bag contract: storing, duplicates, case and empty text.
// outline: BagAddChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.SECRET;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.bag;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.list;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the add rules of a message bag: a stored message, a repeated message, the same
 * text under another key, letter case, the returned bag, an empty message, the empty key and null
 * arguments.
 *
 * <p>Check names have the shape {@code bag.add.<rule>} and never change once shipped.
 *
 * <p>Thread safety: this class holds no state; the checks it builds each create their own bag.
 */
final class BagAddChecks {

    private BagAddChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty bag; each check builds its own
     *     instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("bag.add.storesMessage", () -> storesMessage(factory)));
        checks.add(new ContractCheck(
                "bag.add.skipsSameMessageUnderKey", () -> skipsSameMessageUnderKey(factory)));
        checks.add(new ContractCheck(
                "bag.add.sameMessageUnderOtherKey", () -> sameMessageUnderOtherKey(factory)));
        checks.add(new ContractCheck("bag.add.differsByCase", () -> differsByCase(factory)));
        checks.add(new ContractCheck("bag.add.returnsSameBag", () -> returnsSameBag(factory)));
        checks.add(new ContractCheck(
                "bag.add.emptyMessageRejected", () -> emptyMessageRejected(factory)));
        checks.add(new ContractCheck(
                "bag.add.emptyMessageLeavesBagUnchanged",
                () -> emptyMessageLeavesBagUnchanged(factory)));
        checks.add(new ContractCheck("bag.add.emptyKeyIsAKey", () -> emptyKeyIsAKey(factory)));
        checks.add(new ContractCheck("bag.add.nullArguments", () -> nullArguments(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void storesMessage(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        Verify.isTrue(list("m").equals(bag.get("a")),
                "the messages under a must be exactly the added ones");
    }

    private static void skipsSameMessageUnderKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("a", "m");
        Verify.same(Integer.valueOf(1), bag.get("a").size(), "the number of messages under a");
        Verify.same(Integer.valueOf(1), bag.count(), "the count of the bag");
    }

    private static void sameMessageUnderOtherKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "m");
        bag.add("b", "m");
        Verify.isTrue(list("m").equals(bag.get("a")),
                "the messages under a must be exactly the added ones");
        Verify.isTrue(list("m").equals(bag.get("b")),
                "the messages under b must be exactly the added ones");
        Verify.same(Integer.valueOf(2), bag.count(), "the count of the bag");
    }

    private static void differsByCase(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("a", "M");
        bag.add("a", "m");
        Verify.isTrue(list("M", "m").equals(bag.get("a")),
                "the messages under a must be exactly the added ones");
        Verify.same(Integer.valueOf(2), bag.count(), "the count of the bag");
    }

    private static void returnsSameBag(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        MessageBag returned = bag.add("a", "m");
        Verify.isTrue(returned == bag, "add must return the same bag instance");
    }

    private static void emptyMessageRejected(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("b", SECRET);
        DiwanContractsMessageEmptyException error = Verify.expectCoded(
                DiwanContractsMessageEmptyException.class,
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                () -> bag.add("a", ""));
        Verify.isTrue(error.errorCode().kind() == ErrorKind.USAGE,
                "an empty message must be a usage error");
        Verify.same("a", error.context().get("key"), "the key in the error context");
        String text = String.valueOf(error.getMessage());
        Verify.isTrue(!text.contains(SECRET), "the error text must hold no message of the bag");
    }

    private static void emptyMessageLeavesBagUnchanged(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Verify.expectCoded(
                DiwanContractsMessageEmptyException.class,
                DiwanContractsErrorCode.MESSAGE_EMPTY,
                () -> bag.add("a", ""));
        Verify.isTrue(bag.keys().isEmpty(), "a rejected add must leave no key in the bag");
        Verify.isTrue(bag.isEmpty(), "a rejected add must leave the bag empty");
    }

    private static void emptyKeyIsAKey(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("", "m");
        Verify.isTrue(bag.has(""), "the empty text must be a key like any other");
        Verify.isTrue(list("m").equals(bag.get("")),
                "the messages under the empty key must be exactly the added ones");
        Verify.isTrue(bag.keys().contains(""), "keys must list the empty key");
        Verify.same(Integer.valueOf(1), bag.count(), "the count of the bag");
        bag.add(".a", "n");
        bag.add("a.", "o");
        Verify.isTrue(list("n").equals(bag.get(".a")) && list("o").equals(bag.get("a.")),
                "a key that starts or ends with a dot must be a plain key");
        Verify.same(Integer.valueOf(3), bag.count(), "the count of the bag with dotted keys");
    }

    private static void nullArguments(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        Verify.expectNpe(() -> bag.add(null, "m"));
        Verify.expectNpe(() -> bag.add("a", null));
    }
}

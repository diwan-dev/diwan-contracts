// --- about start ---
// desc: The pattern-matching checks of the message bag contract: wildcard, literal text, order.
// outline: BagMatchingChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.bag;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.list;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of {@code matching(pattern)} on a message bag: the star wildcard, a key equal to the
 * pattern, line terminators, whole-key and case rules, literal characters, order and the empty
 * result.
 *
 * <p>Check names have the shape {@code bag.matching.<rule>} and never change once shipped.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class BagMatchingChecks {

    private static final String MESSAGE = "message";

    private BagMatchingChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty bag; each check builds its own
     *     instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(
                "bag.matching.keyEqualToPatternIsMatched",
                () -> keyEqualToPatternIsMatched(factory)));
        checks.add(new ContractCheck(
                "bag.matching.starMatchesAnyText", () -> starMatchesAnyText(factory)));
        checks.add(new ContractCheck(
                "bag.matching.lineTerminatorsAreText", () -> lineTerminatorsAreText(factory)));
        checks.add(new ContractCheck(
                "bag.matching.wholeKeyMustMatch", () -> wholeKeyMustMatch(factory)));
        checks.add(new ContractCheck("bag.matching.caseSensitive", () -> caseSensitive(factory)));
        checks.add(new ContractCheck("bag.matching.noRegex", () -> noRegex(factory)));
        checks.add(new ContractCheck("bag.matching.insertionOrder", () -> insertionOrder(factory)));
        checks.add(new ContractCheck(
                "bag.matching.starAloneListsAll", () -> starAloneListsAll(factory)));
        checks.add(new ContractCheck("bag.matching.noMatchIsEmpty", () -> noMatchIsEmpty(factory)));
        return Collections.unmodifiableList(checks);
    }

    /** Builds a fresh bag with one message under each key, in the given order. */
    private static MessageBag bagWith(Supplier<? extends MessageBag> factory, String... keys) {
        MessageBag bag = bag(factory);
        for (String key : keys) {
            bag.add(key, MESSAGE);
        }
        return bag;
    }

    /** Runs {@code matching} and rejects a null result. */
    private static Map<String, List<String>> match(MessageBag bag, String pattern) {
        Map<String, List<String>> result = bag.matching(pattern);
        Verify.isTrue(result != null, "matching must never return null");
        return result;
    }

    private static List<String> keysOf(Map<String, List<String>> result) {
        return new ArrayList<>(result.keySet());
    }

    private static void keyEqualToPatternIsMatched(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "a.1.b", "a.*.b", "A.1.b", "a(1)+b", "a.x.b");
        List<String> keys = keysOf(match(bag, "a.*.b"));
        Verify.same(list("a.1.b", "a.*.b", "a.x.b"), keys,
                "a key equal to the pattern must be matched like any other key, with no special "
                        + "treatment");
    }

    private static void lineTerminatorsAreText(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "a.\n.b", "a.\r.b", "a.\u2028.b", "a.\u0085.b",
                "a.1.b\n");
        List<String> keys = keysOf(match(bag, "a.*.b"));
        Verify.same(list("a.\n.b", "a.\r.b", "a.\u2028.b", "a.\u0085.b"), keys,
                "a star must match a line terminator, and a trailing line feed is part of the key");
    }

    private static void starMatchesAnyText(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "a.1.b", "a.x.b", "a.x.y.b", "a..b", "other");
        List<String> keys = keysOf(match(bag, "a.*.b"));
        Verify.same(list("a.1.b", "a.x.b", "a.x.y.b", "a..b"), keys,
                "the keys a star matches, dots and the empty text included");
    }

    private static void wholeKeyMustMatch(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "xa.1.b", "a.1.bc", "a.1.b");
        List<String> keys = keysOf(match(bag, "a.*.b"));
        Verify.same(list("a.1.b"), keys, "the keys matched as whole keys");
    }

    private static void caseSensitive(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "A.1.b", "a.1.b");
        List<String> keys = keysOf(match(bag, "a.*.b"));
        Verify.same(list("a.1.b"), keys, "the keys matched case-sensitively");
    }

    private static void noRegex(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "a(1)+b", "a(x)+b", "a1b");
        List<String> keys = keysOf(match(bag, "a(*)+b"));
        Verify.same(list("a(1)+b", "a(x)+b"), keys,
                "the keys matched with dot, plus and parenthesis taken literally");
    }

    private static void insertionOrder(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bag(factory);
        bag.add("k.c", "first");
        bag.add("k.a", "second");
        bag.add("k.c", "third");
        bag.add("k.b", "fourth");
        Map<String, List<String>> result = match(bag, "k.*");
        Verify.same(list("k.c", "k.a", "k.b"), keysOf(result), "the order of the keys");
        Verify.same(list("first", "third"), new ArrayList<>(result.get("k.c")),
                "the order of the messages of one key");
    }

    private static void starAloneListsAll(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "c", "a", "b");
        List<String> keys = keysOf(match(bag, "*"));
        Verify.same(list("c", "a", "b"), keys, "the keys a lone star lists");
    }

    private static void noMatchIsEmpty(Supplier<? extends MessageBag> factory) {
        MessageBag bag = bagWith(factory, "a.1.b");
        Map<String, List<String>> result = match(bag, "z.*");
        Verify.isTrue(result.isEmpty(), "a pattern with no match must give an empty map");
    }
}

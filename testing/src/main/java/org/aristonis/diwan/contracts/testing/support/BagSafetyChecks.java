// --- about start ---
// desc: The copy, null and safety checks of the message bag contract.
// outline: BagSafetyChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.BAG;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.KEY_MARKER;
import static org.aristonis.diwan.contracts.testing.support.BagChecks.SECRET;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the copy rules, the null rules and the safety rules of a message bag.
 *
 * <p>Check names have the shape {@code bag.<group>.<rule>} and never change once shipped. Every
 * check builds its own bag from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class BagSafetyChecks {

    private static final String KEY = "name";
    private static final String OTHER_KEY = "email";
    private static final String MESSAGE = "required";
    private static final String LATER = "later";

    private BagSafetyChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of an empty bag; each check builds its own
     *     instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends MessageBag> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("bag.copy.keysUnmodifiable", () -> keysUnmodifiable(factory)));
        checks.add(new ContractCheck("bag.copy.getUnmodifiable", () -> getUnmodifiable(factory)));
        checks.add(new ContractCheck("bag.copy.allUnmodifiable", () -> allUnmodifiable(factory)));
        checks.add(new ContractCheck("bag.copy.matchingUnmodifiable",
                () -> matchingUnmodifiable(factory)));
        checks.add(new ContractCheck("bag.copy.toMapUnmodifiable",
                () -> toMapUnmodifiable(factory)));
        checks.add(new ContractCheck("bag.copy.resultsDoNotFollowBag",
                () -> resultsDoNotFollowBag(factory)));
        checks.add(new ContractCheck("bag.null.readArguments", () -> readArguments(factory)));
        checks.add(new ContractCheck("bag.safety.toStringHasNoMessage",
                () -> toStringHasNoMessage(factory)));
        return checks;
    }

    private static MessageBag filled(Supplier<? extends MessageBag> factory) {
        MessageBag bag = Verify.built(factory, BAG);
        bag.add(KEY, MESSAGE);
        bag.add(OTHER_KEY, MESSAGE);
        return bag;
    }

    private static void expectUnsupported(Runnable change, String what) {
        try {
            change.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        Verify.fail(what + " accepted a change");
    }

    private static void keysUnmodifiable(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        expectUnsupported(() -> bag.keys().add(LATER), "keys()");
    }

    private static void getUnmodifiable(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        expectUnsupported(() -> bag.get(KEY).add(LATER), "get(key)");
    }

    private static void allUnmodifiable(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        expectUnsupported(() -> bag.all().add(LATER), "all()");
    }

    private static void matchingUnmodifiable(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        expectUnsupported(() -> bag.matching("*").put(LATER, new ArrayList<>()),
                "matching(pattern)");
        expectUnsupported(() -> bag.matching("*").get(KEY).add(LATER),
                "a message list of matching(pattern)");
    }

    private static void toMapUnmodifiable(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        expectUnsupported(() -> bag.toMap().put(LATER, new ArrayList<>()), "toMap()");
        expectUnsupported(() -> bag.toMap().get(KEY).add(LATER),
                "a message list of toMap()");
    }

    private static void resultsDoNotFollowBag(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        Set<String> keys = bag.keys();
        List<String> got = bag.get(KEY);
        List<String> all = bag.all();
        Map<String, List<String>> matching = bag.matching("*");
        Map<String, List<String>> map = bag.toMap();
        int matchingSize = matching.size();
        int mapSize = map.size();
        int matchingListSize = matching.get(KEY).size();
        int mapListSize = map.get(KEY).size();
        bag.add(KEY, LATER);
        bag.add(LATER, LATER);
        Verify.isTrue(keys.size() == 2, "the copy of keys() was not kept");
        Verify.isTrue(got.size() == 1, "the copy of get(key) was not kept");
        Verify.isTrue(all.size() == 2, "the copy of all() was not kept");
        Verify.isTrue(matching.size() == matchingSize && map.size() == mapSize,
                "a result of matching or toMap followed a later add");
        Verify.isTrue(matching.get(KEY).size() == matchingListSize
                && map.get(KEY).size() == mapListSize,
                "a message list of matching or toMap followed a later add");
    }

    private static void readArguments(Supplier<? extends MessageBag> factory) {
        MessageBag bag = filled(factory);
        Verify.expectNpe(() -> bag.has((String) null));
        Verify.expectNpe(() -> bag.has((List<String>) null));
        Verify.expectNpe(() -> bag.has(Arrays.asList(KEY, null)));
        Verify.expectNpe(() -> bag.first(null));
        Verify.expectNpe(() -> bag.get(null));
        Verify.expectNpe(() -> bag.matching(null));
        Verify.expectNpe(() -> bag.forget(null));
    }

    private static void toStringHasNoMessage(Supplier<? extends MessageBag> factory) {
        MessageBag bag = Verify.built(factory, BAG);
        bag.add(KEY_MARKER, SECRET);
        String text = bag.toString();
        Verify.isTrue(text != null, "toString returned null");
        Verify.isTrue(!text.contains(SECRET), "toString contains a message of the bag");
        Verify.isTrue(!text.contains(KEY_MARKER), "toString contains a key of the bag");
    }
}

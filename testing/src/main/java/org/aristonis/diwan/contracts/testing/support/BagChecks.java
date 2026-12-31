// --- about start ---
// desc: Shared constants and helpers of the message bag check groups.
// outline: BagChecks, bag, list
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The constants and helpers that the message bag check groups share, kept in one place so no group
 * repeats them.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class BagChecks {

    /** A message text that no failure text, error text or {@code toString} may print. */
    static final String SECRET = "secret-value-42";

    /** A key text that no {@code toString} may print. */
    static final String KEY_MARKER = "key-marker-17";

    /** The name of the thing under test, used in failure texts. */
    static final String BAG = "message bag";

    private BagChecks() {}

    /**
     * Builds one fresh bag from the factory and rejects a null result.
     *
     * @param factory the implementation's factory of an empty bag
     * @return the new bag; never null
     * @throws AssertionError if the factory returns {@code null}
     */
    static MessageBag bag(Supplier<? extends MessageBag> factory) {
        return Verify.built(factory, BAG);
    }

    /**
     * Builds a plain mutable list, so it compares equal to the list a bag returns.
     *
     * @param values the elements, in order
     * @return a new list of the elements; never null
     */
    static List<String> list(String... values) {
        List<String> result = new ArrayList<>();
        Collections.addAll(result, values);
        return result;
    }
}

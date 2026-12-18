// --- about start ---
// desc: Test fixture that is a Jsonable returning fixed texts in call order, the last text
// repeating, or raising a given exception on every call.
// outline: FixedJsonable, toJson
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.aristonis.diwan.contracts.support.Jsonable;

/**
 * A {@link Jsonable} for the tests that returns fixed texts, one per call.
 *
 * <p>The first call returns the first text, the second call the second text, and so on. The last
 * text repeats once the list is used up. A text may be {@code null}, and a call that reaches it
 * returns {@code null}. When an exception is given, every call throws it and returns nothing.
 *
 * <p>Thread safety: the call counter is atomic, so the fixture may be called from several threads.
 * Which text a given thread gets then depends on the order of the calls.
 */
public final class FixedJsonable implements Jsonable {

    private final List<String> texts;
    private final RuntimeException failure;
    private final AtomicInteger calls = new AtomicInteger();

    /**
     * Creates a fixture that returns the given texts and never throws.
     *
     * @param texts the texts in call order; not empty, and an entry may be null
     * @throws IllegalArgumentException if the list is empty
     */
    public FixedJsonable(List<String> texts) {
        this(texts, null);
    }

    /**
     * Creates a fixture that returns the given texts, or throws the given exception.
     *
     * @param texts the texts in call order; not empty, and an entry may be null
     * @param failure the exception every call throws, or null to return the texts
     * @throws IllegalArgumentException if the list is empty
     */
    public FixedJsonable(List<String> texts, RuntimeException failure) {
        if (texts.isEmpty()) {
            throw new IllegalArgumentException("texts must not be empty");
        }
        this.texts = Collections.unmodifiableList(new ArrayList<>(texts));
        this.failure = failure;
    }

    /**
     * Returns the next fixed text, or throws the fixed exception.
     *
     * @return the next text in call order, which may be null
     * @throws RuntimeException the fixed exception, when one was given
     */
    @Override
    public String toJson() {
        if (failure != null) {
            throw failure;
        }
        int index = Math.min(calls.getAndIncrement(), texts.size() - 1);
        return texts.get(index);
    }
}

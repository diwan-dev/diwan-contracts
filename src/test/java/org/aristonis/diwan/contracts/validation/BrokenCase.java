// --- about start ---
// desc: Test-only pairing of a broken Factory with the checks it must fail.
// outline: BrokenCase, name, factory, expectedFailed
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One broken variant of the reference validator, with the check names it must trip.
 *
 * <p>Holder classes build a list of these; each case names one defect and the exact set of
 * checks that fail when the defect is present.
 *
 * <p>Thread safety: immutable after construction; the factory is shared only when it is.
 */
final class BrokenCase {

    private final String name;
    private final Factory factory;
    private final List<String> expectedFailed;

    /**
     * Creates a case for one broken variant.
     *
     * @param name the acceptance name of the variant, never {@code null}
     * @param factory the factory that builds the broken validator, never {@code null}
     * @param expectedFailed the check names that must fail, in any order
     */
    BrokenCase(String name, Factory factory, String... expectedFailed) {
        this.name = Objects.requireNonNull(name, "name");
        this.factory = Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(expectedFailed, "expectedFailed");
        List<String> copy = new ArrayList<>();
        for (String check : expectedFailed) {
            copy.add(Objects.requireNonNull(check, "expected check"));
        }
        this.expectedFailed = Collections.unmodifiableList(copy);
    }

    /**
     * Returns the acceptance name of the variant.
     *
     * @return the variant name, never {@code null}
     */
    String name() {
        return name;
    }

    /**
     * Returns the factory that builds the broken validator.
     *
     * @return the factory, never {@code null}
     */
    Factory factory() {
        return factory;
    }

    /**
     * Returns the check names that must fail for this variant.
     *
     * @return an unmodifiable list of check names in the order given
     */
    List<String> expectedFailed() {
        return expectedFailed;
    }
}

// --- about start ---
// desc: Test-only pairing of a broken kernel factory with the checks it must fail.
// outline: BrokenKernelCase, name, factory, expectedFailed
// --- about end ---
package org.aristonis.diwan.contracts.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.aristonis.diwan.contracts.testing.KernelFixture;

/**
 * One broken variant of the reference console kernel, with the check names it must trip.
 *
 * <p>Holder classes build a list of these; each case names one defect and the exact set of
 * checks that fail when the defect is present.
 *
 * <p>Thread safety: immutable after construction; the factory is shared only when it is.
 */
final class BrokenKernelCase {

    private final String name;
    private final Function<KernelFixture, ? extends ConsoleKernel> factory;
    private final List<String> expectedFailed;

    /**
     * Creates a case for one broken kernel variant.
     *
     * @param name the acceptance name of the variant, never {@code null}
     * @param factory the factory that builds the broken kernel from the kit fixture, never
     *     {@code null}
     * @param expectedFailed the check names that must fail, in any order
     * @throws NullPointerException if any argument or any check name is {@code null}
     */
    BrokenKernelCase(
            String name,
            Function<KernelFixture, ? extends ConsoleKernel> factory,
            String... expectedFailed) {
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
     * Returns the factory that builds the broken kernel from the kit fixture.
     *
     * @return the factory, never {@code null}
     */
    Function<KernelFixture, ? extends ConsoleKernel> factory() {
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

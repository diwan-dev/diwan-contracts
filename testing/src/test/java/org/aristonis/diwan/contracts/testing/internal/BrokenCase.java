// --- about start ---
// desc: Test-only pairing of a broken variant's factory with the checks it must fail, shared by
// every kit.
// outline: BrokenCase, name, scope, covers, factory, expectedFailed
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * One broken variant of a reference implementation, with the check names it must trip.
 *
 * <p>Holder classes build a list of these; each case names one defect and the exact set of
 * checks that fail when the defect is present. The scope is a check-name prefix: only checks
 * whose name starts with it take part in the comparison, so a variant of one check family is
 * not judged against the checks of another. An empty scope means every check.
 *
 * <p>Thread safety: immutable after construction; the factory is shared only when it is.
 *
 * @param <F> the factory type that builds the broken variant for the kit under test
 */
public final class BrokenCase<F> {

    private final String name;
    private final String scope;
    private final F factory;
    private final Set<String> expectedFailed;

    /**
     * Creates a case that is compared against every check of the kit.
     *
     * @param name the acceptance name of the variant, never {@code null}
     * @param factory the factory that builds the broken variant, never {@code null}
     * @param expectedFailed the check names that must fail, in any order, never {@code null}
     * @throws NullPointerException if an argument or one of the check names is {@code null}
     */
    public BrokenCase(String name, F factory, String... expectedFailed) {
        this(name, "", factory, expectedFailed);
    }

    /**
     * Creates a case that is compared only against the checks whose name starts with a prefix.
     *
     * @param name the acceptance name of the variant, never {@code null}
     * @param scope the check-name prefix that selects the checks; empty means all, never
     *     {@code null}
     * @param factory the factory that builds the broken variant, never {@code null}
     * @param expectedFailed the check names that must fail, in any order, never {@code null}
     * @throws NullPointerException if an argument or one of the check names is {@code null}
     */
    public BrokenCase(String name, String scope, F factory, String... expectedFailed) {
        this.name = Objects.requireNonNull(name, "name");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.factory = Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(expectedFailed, "expectedFailed");
        Set<String> copy = new LinkedHashSet<>();
        for (String check : expectedFailed) {
            copy.add(Objects.requireNonNull(check, "expected check"));
        }
        this.expectedFailed = Collections.unmodifiableSet(copy);
    }

    /**
     * Returns the acceptance name of the variant.
     *
     * @return the variant name, never {@code null}
     */
    public String name() {
        return name;
    }

    /**
     * Returns the check-name prefix that selects the checks this case is compared against.
     *
     * @return the prefix; empty when every check counts, never {@code null}
     */
    public String scope() {
        return scope;
    }

    /**
     * Tells whether a check takes part in this case.
     *
     * @param checkName the name of a kit check, never {@code null}
     * @return {@code true} when the scope is empty or the name starts with the scope
     */
    public boolean covers(String checkName) {
        return checkName.startsWith(scope);
    }

    /**
     * Returns the factory that builds the broken variant.
     *
     * @return the factory, never {@code null}
     */
    public F factory() {
        return factory;
    }

    /**
     * Returns the check names that must fail for this variant.
     *
     * @return an unmodifiable set of check names in the order given
     */
    public Set<String> expectedFailed() {
        return expectedFailed;
    }
}

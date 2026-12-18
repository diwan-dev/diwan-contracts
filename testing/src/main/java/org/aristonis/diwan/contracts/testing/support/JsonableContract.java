// --- about start ---
// desc: Runs every rule of the Jsonable contract against one fixture, as plain checks;
// the expected value is validated when the kit is created.
// outline: JsonableContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The contract test kit for {@link Jsonable}: it runs every rule of the Jsonable contract
 * against one fixture that the client supplies through a factory, together with the value that
 * the fixture's text must parse to.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework
 * can run it and the kit adds no dependency. It is composition and not a base class to extend,
 * because a test framework finds tests by annotation and a base class without annotations would
 * run nothing.
 *
 * <p>The factory returns a fixture on every call, for example the lambda
 * {@code () -> new Invoice("A-1", 12)}. The expected value is the parsed form of the fixture's
 * text: {@code null}, a {@code String}, a {@code Boolean}, a number, a {@code Map} with
 * {@code String} keys or a {@code List}, nested as needed. For the text {@code {"a":1}} the
 * expected value is a map with the key {@code "a"} and a number equal to one. Numbers are
 * compared by value, not by Java type.
 *
 * <p>The kit makes five checks, in this order:
 * <ul>
 *   <li>{@code jsonable.content.notNull}: {@code toJson} does not return {@code null}.
 *   <li>{@code jsonable.content.matchesExpected}: the text is one valid JSON value and it
 *       equals the expected value.
 *   <li>{@code jsonable.text.compact}: no whitespace sits outside the strings of the text.
 *   <li>{@code jsonable.text.noLeadingOrTrailingText}: the text has no leading or trailing
 *       space, tab or line end, and no line end anywhere.
 *   <li>{@code jsonable.repeat.sameValueEachCall}: two calls on the same fixture give text
 *       that parses to the same value.
 * </ul>
 * Every check reads the content first, so a stub that returns {@code null} or the wrong value
 * fails every check.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new JsonableContract(() -> new Invoice("A-1", 12), expected).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that
 *       makes one test per check.
 *   <li>Kotest: {@code JsonableContract({ Invoice("A-1", 12) }, expected).checks()
 *       .forEach { test(it.name()) { it.run() } }}.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar.
 * Add it in test scope. The runtime jar never holds the kit.
 *
 * <p>The contract is one-shot per fixture: the kit checks one fixture and one expected value,
 * so run one kit per fixture. A type with several shapes of output, such as an empty and a
 * filled one, gets one kit for each shape.
 *
 * <p>The kit moves with the contract version. When the rules of a contract grow, the matching
 * checks change in the same version, and the check names never change or disappear once
 * shipped.
 *
 * <p><strong>Thread safety:</strong> a kit instance is immutable after construction, so one
 * instance may be shared between threads. The checks hold no state and call the factory on the
 * thread that runs them, so the factory must be safe to call from every thread that runs a
 * check.
 */
public final class JsonableContract {

    private final List<ContractCheck> checks;

    /**
     * Creates the kit for one fixture and the value its text must parse to.
     *
     * @param factory a supplier of a fresh fixture; it returns a usable instance on every call
     * @param expected the value that the fixture's text parses to: {@code null}, a
     *     {@code String}, a {@code Boolean}, a number, a {@code Map} with {@code String} keys
     *     or a {@code List}, nested as needed
     * @throws NullPointerException if {@code factory} is {@code null}
     * @throws IllegalArgumentException if {@code expected} holds a value of a type that the kit
     *     does not compare
     */
    public JsonableContract(Supplier<? extends Jsonable> factory, Object expected) {
        Objects.requireNonNull(factory, "factory");
        this.checks = JsonableChecks.of(factory, expected);
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code jsonable.<group>.<rule>} and never change or
     * disappear once shipped. The groups come in the fixed order content, text and repeat.
     * The checks hold no state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        return checks;
    }

    /**
     * Runs every check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message of the error lists each
     * failed rule by name and detail, one per line, and each failure is also attached as a
     * suppressed error.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(checks, "jsonable");
    }
}

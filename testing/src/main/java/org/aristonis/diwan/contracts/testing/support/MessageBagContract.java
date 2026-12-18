// --- about start ---
// desc: Runs every rule of the MessageBag contract against an implementation, as plain checks.
// outline: MessageBagContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The contract test kit for {@link MessageBag}: it runs every rule of the message bag contract
 * against an implementation that the client supplies through a factory.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend, because
 * a test framework finds tests by annotation and a base class without annotations would run
 * nothing.
 *
 * <p>The factory returns a fresh, empty bag on every call, for example the constructor reference
 * {@code MyBag::new} or the lambda {@code () -> new MyBag()}. It must not return a shared
 * instance, because checks write to the bag and share no state only when each one gets its own.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new MessageBagContract(MyBag::new).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code MessageBagContract { MyBag() }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p>Each check builds its own bag from the factory, so checks share no state and may run in any
 * order. No check depends on the JVM default locale or changes it.
 *
 * <p>The kit moves with the contract version. When the rules of a contract grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one. A check name never changes once shipped.
 *
 * <p>Thread safety: {@link #checks()} is safe to call from any thread. A check runs on the thread
 * that calls it, and the bag under test belongs to the caller.
 */
public final class MessageBagContract {

    private final Supplier<? extends MessageBag> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a supplier of a new, empty bag; it returns a fresh instance on every call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public MessageBagContract(Supplier<? extends MessageBag> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code bag.<group>.<rule>} and never change or disappear once
     * shipped. Every call builds the list again; the checks hold no state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(BagAddChecks.of(factory));
        all.addAll(BagMergeChecks.of(factory));
        all.addAll(BagReadChecks.of(factory));
        all.addAll(BagOrderChecks.of(factory));
        all.addAll(BagMatchingChecks.of(factory));
        all.addAll(BagSafetyChecks.of(factory));
        return Collections.unmodifiableList(all);
    }

    /**
     * Runs every check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message of the error lists each failed
     * rule by name and detail, one per line, and each failure is also attached as a suppressed
     * error.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(checks(), "bag");
    }
}

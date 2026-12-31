// --- about start ---
// desc: Runs every rule of the JsonEncoder contract against an implementation, as plain checks;
// verifyAll skips the locale check through KitLocale; the depth checks read maxDepth().
// outline: JsonEncoderContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;

/**
 * The contract test kit for {@link JsonEncoder}: it runs every rule of the encoder contract
 * against an implementation that the client supplies through a factory.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend, because
 * a test framework finds tests by annotation and a base class without annotations would run
 * nothing.
 *
 * <p>The factory returns an encoder on every call, for example the constructor reference
 * {@code MyEncoder::new} or the lambda {@code () -> new MyEncoder()}. The encoder may be new or
 * shared, because an encoder holds no per-call state; a check never relies on one instance
 * remembering an earlier call.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new JsonEncoderContract(MyEncoder::new).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code JsonEncoderContract { MyEncoder() }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p><strong>One check sets the JVM default locale</strong> for the whole process to prove that
 * numbers and escapes are written the same way in every locale, and restores it afterwards. That
 * check is {@code encoder.locale.numbersAndEscapesIgnoreLocale}. It is part of {@link #checks()}
 * but {@link #verifyAll()} leaves it out, so run it on its own, never in parallel with tests that
 * depend on the default locale.
 *
 * <p>The depth checks read the limit from {@link JsonEncoder#maxDepth()} of the encoder under
 * test, so an encoder with a raised or a lowered limit passes when it refuses exactly the levels
 * it reports. A limit outside 1 to 1024 fails the depth checks with a fixed message before any
 * value is built.
 *
 * <p>The kit moves with the contract version. When the rules of a contract grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one. A check name never changes once shipped.
 *
 * <p>Thread safety: {@link #checks()} is safe to call from any thread. A check runs on the thread
 * that calls it; the thread group of checks starts its own threads and joins them before it
 * returns. The one locale check changes process-wide state, so it must not run in parallel with
 * other tests.
 */
public final class JsonEncoderContract {

    /** The names of the checks that set the JVM default locale; {@code verifyAll} skips them. */
    private static final Set<String> LOCALE_CHECKS =
            Collections.singleton(EncoderKit.LOCALE_CHECK);

    private final Supplier<? extends JsonEncoder> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a supplier of an encoder; it returns a usable encoder on every call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public JsonEncoderContract(Supplier<? extends JsonEncoder> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code encoder.<group>.<rule>} and never change or disappear
     * once shipped. The groups come in the fixed order values, shape, text, number, failure,
     * depth, safety, thread and locale. Every call builds the list again; the checks hold no
     * state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(EncoderValueChecks.of(factory));
        all.addAll(EncoderShapeChecks.of(factory));
        all.addAll(EncoderTextChecks.of(factory));
        all.addAll(EncoderNumberChecks.of(factory));
        all.addAll(EncoderFailureChecks.of(factory));
        all.addAll(EncoderDepthChecks.of(factory));
        all.addAll(EncoderSafetyChecks.of(factory));
        all.addAll(EncoderThreadChecks.of(factory));
        all.addAll(EncoderLocaleChecks.of(factory));
        return Collections.unmodifiableList(all);
    }

    /**
     * Runs every check except the locale check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message of the error lists each failed
     * rule by name and detail, one per line, and each failure is also attached as a suppressed
     * error.
     *
     * <p>The check {@code encoder.locale.numbersAndEscapesIgnoreLocale} is not run, because it
     * sets the JVM default locale. Run it on its own, from {@link #checks()}, and never in
     * parallel with tests that depend on the default locale.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(KitLocale.without(checks(), LOCALE_CHECKS), "encoder");
    }
}

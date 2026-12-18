// --- about start ---
// desc: Runs every rule of the ConfigSource contract against an implementation, as plain checks;
// verifyAll skips the locale checks through KitLocale.
// outline: ConfigSourceContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;

/**
 * The contract test kit for {@link ConfigSource}: it runs every rule of the source contract
 * against an implementation that the client supplies through a factory.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend, because
 * a test framework finds tests by annotation and a base class without annotations would run
 * nothing. The kit compares converted results of one type, such as the {@code int} 30 against the
 * {@code int} 30, and never compares an {@code Integer} against a {@code Long} or a {@code String}.
 * It runs against the final behavior of the implementation, so an implementation that overrides a
 * default read must keep the same strict rules.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new ConfigSourceContract(MySource::new).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code ConfigSourceContract { MySource(it) }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 * </ul>
 *
 * <p>The {@code source.depth.} group reads {@link ConfigSource#maxKeyDepth()} and builds keys of
 * exactly that many segments, and of one more. The other groups use keys of up to 4 segments, so a
 * source whose {@code maxKeyDepth()} is below 4 fails some checks of the other groups; run the
 * depth group on its own for such a source, by filtering {@link #checks()} on that prefix.
 *
 * <p>The {@code source.snapshot.} group checks {@link ConfigSource#snapshot(String)} and {@link
 * ConfigSource#prefix()}: reads, full keys in errors, depth, odd branches and read-only results.
 *
 * <p>The kit builds fixed sources, so it does not prove that a snapshot of a changing source is
 * fixed; the repository kit does. An implementation with a configurable key depth limit also runs
 * this kit with a factory whose limit is not the default.
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p>Each check builds its own instance from the factory, so checks share no state and may run in
 * any order. <strong>One check sets the JVM default locale</strong> for the whole process to prove
 * that a value is read the same way in every locale, and restores it afterwards. That check is
 * {@code source.typed.enumTurkishLocale}. It is part of {@link #checks()} but {@link #verifyAll()}
 * leaves it out, so run it on its own, never in parallel with tests that depend on the default
 * locale.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one.
 */
public final class ConfigSourceContract {

    /** The names of the checks that set the JVM default locale; {@code verifyAll} skips them. */
    static final Set<String> LOCALE_CHECKS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("source.typed.enumTurkishLocale")));

    private final Function<Map<String, String>, ? extends ConfigSource> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a function from flat dot keys and their text values to a new, built source;
     *     it returns a fresh source on every call, and a map value may be {@code null} for a
     *     stored null
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public ConfigSourceContract(Function<Map<String, String>, ? extends ConfigSource> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code source.<group>.<rule>}. A name outside the
     * {@code source.grammar.} group never changes or disappears once shipped. The checks of the
     * {@code source.grammar.} group hold the rejections a later release may accept, so their names
     * may change in a minor release, and a client that wants only the stable rules can filter them
     * out by that prefix. The list includes {@code source.typed.enumTurkishLocale}, which sets the
     * JVM default locale. Every call builds the list again; the checks hold no state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(SourceReadChecks.of(factory));
        all.addAll(SourceTypedChecks.of(factory));
        all.addAll(SourceGrammarChecks.of(factory));
        all.addAll(SourceListChecks.of(factory));
        all.addAll(SourceSafetyChecks.of(factory));
        all.addAll(SourceDepthChecks.of(factory));
        all.addAll(SourceShapeChecks.of(factory));
        all.addAll(SourceSnapshotChecks.of(factory));
        return Collections.unmodifiableList(all);
    }

    /**
     * Runs every check except the locale check and reports all the broken rules together.
     *
     * <p>The method does not stop at the first failure. The message of the error lists each failed
     * rule by name and detail, one per line, and each failure is also attached as a suppressed
     * error.
     *
     * <p>The check {@code source.typed.enumTurkishLocale} is not run, because it sets the JVM
     * default locale. Run it on its own, from {@link #checks()}, and never in parallel with tests
     * that depend on the default locale.
     *
     * @throws AssertionError if at least one rule is broken
     */
    public void verifyAll() {
        ContractCheck.verifyAll(withoutLocaleChecks(checks()), "source");
    }

    /**
     * Drops the checks that set the JVM default locale from a list of checks.
     *
     * @param checks the checks to filter; not null
     * @return a new list in the same order without the locale checks; never null
     */
    static List<ContractCheck> withoutLocaleChecks(List<ContractCheck> checks) {
        return KitLocale.without(checks, LOCALE_CHECKS);
    }
}

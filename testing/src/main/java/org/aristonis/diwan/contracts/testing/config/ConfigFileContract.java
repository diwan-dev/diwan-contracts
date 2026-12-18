// --- about start ---
// desc: Runs every rule of the ConfigFile contract against an implementation, as plain checks.
// outline: ConfigFileContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigFile;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The contract test kit for {@link ConfigFile}: it runs every rule of the config file contract
 * against an implementation that the client supplies through a factory.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend.
 *
 * <p>The four checks prove these rules:
 * <ul>
 *   <li>{@code configFile.key.oneSegment}: {@code key()} is one plain name, not null, not empty,
 *       with no dot, no whitespace and no control character, checked untrimmed (a trailing newline
 *       fails), and it gives the same text on every call.
 *   <li>{@code configFile.values.neverNull}: {@code values(env)} never returns null.
 *   <li>{@code configFile.values.passesCopyTree}: the tree passes {@code ConfigValues.copyTree}.
 *   <li>{@code configFile.values.sameOnTwoCalls}: two calls give two different map objects whose
 *       content is equal and whose entries are in the same order, at every level.
 * </ul>
 *
 * <p>The kit calls {@code values} with an env that holds no name at all. A correct {@code
 * ConfigFile} never throws on an empty env: it never calls {@code env.require()}, and a key with
 * no default is left out of the map or put as null in a {@code LinkedHashMap}. A required key
 * fails in the consuming package, not in the {@code ConfigFile}. A file that throws a {@code
 * DiwanContractsConfigException} on the empty env fails {@code configFile.values.passesCopyTree},
 * and the failure text says that a {@code ConfigFile} must not require env names.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new ConfigFileContract(DatabaseConfigFile::new).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code ConfigFileContract { MyConfigFile() }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p>Each check builds its own instance from the factory, so checks share no state and may run in
 * any order. The kit never sets the JVM default locale, so every check is part of
 * {@link #verifyAll()}. A failure names a rule, an error code or a path of keys, and never holds a
 * config value. A check name never changes or disappears once shipped.
 */
public final class ConfigFileContract {

    private final Supplier<? extends ConfigFile> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a supplier of a new, built config file; it returns a fresh instance on every
     *     call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public ConfigFileContract(Supplier<? extends ConfigFile> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code configFile.<group>.<rule>} and never change once shipped.
     * Every call builds the list again; the checks hold no state of their own.
     *
     * @return the four checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        return ConfigFileChecks.of(factory);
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
        ContractCheck.verifyAll(checks(), "configFile");
    }
}

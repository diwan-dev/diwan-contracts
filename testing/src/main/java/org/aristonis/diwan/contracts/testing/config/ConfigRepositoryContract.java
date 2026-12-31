// --- about start ---
// desc: Runs every rule of the ConfigRepository contract against an implementation, as plain
// checks.
// outline: ConfigRepositoryContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The contract test kit for {@link ConfigRepository}: it runs every rule of the repository
 * contract, and every rule of the {@link org.aristonis.diwan.contracts.config.ConfigSource}
 * contract that a repository also keeps, against an implementation that the client supplies
 * through a factory.
 *
 * <p>The kit is plain Java and works like {@link ConfigSourceContract}: a failed rule is an
 * {@link AssertionError}, so any test framework can run it and the kit adds no dependency. It is
 * composition and not a base class to extend. Client use is the same as there: one test method
 * that calls {@code new ConfigRepositoryContract(MyRepository::new).verifyAll()}, or a dynamic
 * test per element of {@link #checks()}, each calling {@link ContractCheck#run()} and named by
 * {@link ContractCheck#name()}.
 *
 * <p>The factory returns a fresh, empty repository on every call, for example the constructor
 * reference {@code MyRepository::new} or the lambda {@code () -> new MyRepository()}. It must not
 * return a shared instance, because checks write to the repository and share no state only when
 * each one gets its own. The source checks fill their repository through
 * {@link ConfigRepository#setAll(Map)} from flat dot keys and text values, so the repository must
 * accept that form. The kit writes a key with a {@code 0} segment after its siblings, so a node
 * that has keys besides {@code 0} stays a map, as it is in the source; a node whose only key is
 * {@code 0} becomes a list, and the source checks use no such shape below it.
 *
 * <p>Each repository check builds its own instance from the factory, so checks may run in any
 * order. <strong>One source check sets the JVM default locale</strong> for the whole process:
 * {@code source.typed.enumTurkishLocale}. It is part of {@link #checks()} but {@link #verifyAll()}
 * leaves it out, so run it on its own and never in parallel with tests that depend on the default
 * locale.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one.
 */
public final class ConfigRepositoryContract {

    private final Supplier<? extends ConfigRepository> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a supplier of a new, empty repository; it returns a fresh instance on every
     *     call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public ConfigRepositoryContract(Supplier<? extends ConfigRepository> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The source rules come first and keep their {@code source.<group>.<rule>} names; each
     * runs against a repository that the kit fills with {@code setAll}. The repository rules
     * follow, named {@code repository.<group>.<rule>}; the {@code source.depth.} and
     * {@code repository.depth.} groups read {@code maxKeyDepth()} of the implementation, so a
     * limit outside 3 to 1024 fails every check of both. A name outside the
     * {@code source.grammar.} group never changes or disappears once shipped. The checks of the
     * {@code source.grammar.} group hold the rejections a later release may accept, so their
     * names may change in a minor release, and a client that wants only the stable rules can
     * filter them out by that prefix.
     * The list includes {@code source.typed.enumTurkishLocale}, which sets the JVM default locale.
     * Every call builds the list again; the checks hold no state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        Function<Map<String, String>, ConfigRepository> filled =
                entries -> filledRepository(entries);
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(SourceReadChecks.of(filled));
        all.addAll(SourceTypedChecks.of(filled));
        all.addAll(SourceGrammarChecks.of(filled));
        all.addAll(SourceListChecks.of(filled));
        all.addAll(SourceSafetyChecks.of(filled));
        all.addAll(SourceDepthChecks.of(filled));
        all.addAll(SourceSnapshotChecks.of(filled));
        all.addAll(RepositoryHasChecks.of(factory));
        all.addAll(RepositorySetChecks.of(factory));
        all.addAll(RepositorySetAllChecks.of(factory));
        all.addAll(RepositoryListChecks.of(factory));
        all.addAll(RepositoryViewChecks.of(factory));
        all.addAll(RepositorySnapshotChecks.of(factory));
        all.addAll(RepositoryConcurrencyChecks.of(factory));
        all.addAll(RepositoryDepthChecks.of(factory));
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
        ContractCheck.verifyAll(ConfigSourceContract.withoutLocaleChecks(checks()), "repository");
    }

    private ConfigRepository filledRepository(Map<String, String> entries) {
        ConfigRepository repository = factory.get();
        repository.setAll(flatSourceOrder(entries));
        return repository;
    }

    // setAll writes the entries in order, and index 0 written first on a new node makes a list.
    // Keys with a 0 segment go after their siblings, so a node with other keys stays a map as in
    // the flat source; the order inside each part is kept.
    private static Map<String, String> flatSourceOrder(Map<String, String> entries) {
        Map<String, String> ordered = new LinkedHashMap<>();
        Map<String, String> zeroLast = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            boolean hasZero = ("." + entry.getKey() + ".").contains(".0.");
            (hasZero ? zeroLast : ordered).put(entry.getKey(), entry.getValue());
        }
        ordered.putAll(zeroLast);
        return ordered;
    }
}

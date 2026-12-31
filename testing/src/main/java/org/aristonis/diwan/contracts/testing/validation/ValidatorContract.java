// --- about start ---
// desc: Runs every rule of the validation Factory and Validator contract against an
// implementation, as plain checks.
// outline: ValidatorContract, checks, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.validation.Factory;

/**
 * The contract test kit for {@link Factory} and the validators it makes: it runs every rule of the
 * validator contract against an implementation that the client supplies through a factory.
 *
 * <p>The kit is plain Java. A failed rule is an {@link AssertionError}, so any test framework can
 * run it and the kit adds no dependency. It is composition and not a base class to extend, because
 * a test framework finds tests by annotation and a base class without annotations would run
 * nothing.
 *
 * <p>The kit runs 127 checks, named {@code validator.<group>.<rule>}. The group {@code type}
 * checks the type rule: it runs first among the rules of its list that are not implicit, a failed
 * cast skips the other rules of that list, those rules and the validated data hold the cast value,
 * the input stays unchanged, a field missing from the input stays out of the result, the last list
 * in run order keeps its cast, and a list with two type rules is refused. The groups
 * {@code allowsNull}, {@code stopsOnFailure} and {@code implicit} check which rules of a path are
 * skipped, and the group {@code stopOnFirstFailure} checks where a run ends. The group
 * {@code casts} checks the cast values a field-aware rule reads: each field is cast once, a
 * missing, failed, null or untyped field is told apart, a star names the item of the current
 * call, the errors and throws of a cast made on demand reach the run, the maps and lists handed
 * out are read-only, and a type rule gets no view. The group {@code fields} checks the calls a
 * field-aware rule gets and its view: a present null is told from a missing field, {@code get}
 * gives read-only input values, each star stands for the item of the rule key of the holding
 * list, {@code ruleKey} gives that key, and a mistaken path throws before a cast runs.
 *
 * <p>The supplier returns a validation factory, for example the constructor reference
 * {@code MyFactory::new} or the lambda {@code () -> new MyFactory()}. The kit calls it for every
 * check, so it must return a fresh factory each time and not a shared instance. A supplier that
 * returns {@code null} fails the check that asked for the factory.
 *
 * <p>Client use, one of:
 * <ul>
 *   <li>JUnit: one test method that calls
 *       {@code new ValidatorContract(MyFactory::new).verifyAll()}, or a
 *       {@code @TestFactory} that makes one dynamic test per element of {@link #checks()},
 *       each calling {@link ContractCheck#run()} and named by {@link ContractCheck#name()}.
 *   <li>TestNG: a test method that calls {@code verifyAll()}, or a {@code @Factory} that makes one
 *       test per check.
 *   <li>Kotest: {@code ValidatorContract { MyFactory() }.checks().forEach { test(it.name()) {
 *       it.run() } }}.
 * </ul>
 *
 * <p>The kit is published as the separate testing artifact {@code
 * org.aristonis:diwan-contracts-testing:<version>}, in the same version as the contracts jar. Add
 * it in test scope. The runtime jar never holds the kit.
 *
 * <p>Each check builds its own validator from the factory, so checks share no state and may run in
 * any order. No check depends on the JVM default locale or changes it.
 *
 * <p>The kit moves with the contract version. When the rules of a contract grow, the matching
 * checks change in the same release, and the release notes name them, so a new version of the kit
 * can fail an implementation that passed the old one. A check name never changes once shipped.
 *
 * <p>The kit does not pin six rules of the validator contract, so no check fails when an
 * implementation breaks them. A null argument to {@code make} throws {@link NullPointerException}.
 * The copy of the input that the validator keeps is random-access. Concurrent {@code make} calls
 * on one factory are safe. A {@link VirtualMachineError} passes through the run unstored, also
 * from a cast made on demand, and every result call after it is refused. A null or an empty
 * message given to {@code fail} during a cast throws at that call. A {@code fail} call with a
 * null message key, parameters map, parameter name or parameter value, or with an empty message
 * key, is refused and records nothing. An implementation must test these rules itself. The kit
 * also does not check the {@code toString()} of the validator.
 *
 * <p>Thread safety: {@link #checks()} is safe to call from any thread. A check runs on the thread
 * that calls it, and the validator under test belongs to the caller.
 */
public final class ValidatorContract {

    private final Supplier<? extends Factory> factory;

    /**
     * Creates the kit for one implementation.
     *
     * @param factory a supplier of a new validation factory; it returns a fresh instance on every
     *     call
     * @throws NullPointerException if {@code factory} is {@code null}
     */
    public ValidatorContract(Supplier<? extends Factory> factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * Returns one check per rule, so a test framework can report each rule on its own.
     *
     * <p>The names have the shape {@code validator.<group>.<rule>} and never change or disappear
     * once shipped. Every call builds the list again; the checks hold no state of their own.
     *
     * @return the checks in a fixed order; never null, and unmodifiable
     */
    public List<ContractCheck> checks() {
        List<ContractCheck> all = new ArrayList<>();
        all.addAll(ValidatorRunChecks.of(factory));
        all.addAll(ValidatorRegisterChecks.of(factory));
        all.addAll(ValidatorReportChecks.of(factory));
        all.addAll(ValidatorInputChecks.of(factory));
        all.addAll(ValidatorPathChecks.of(factory));
        all.addAll(ValidatorContentChecks.of(factory));
        all.addAll(ValidatorResultChecks.of(factory));
        all.addAll(ValidatorTypeChecks.of(factory));
        all.addAll(ValidatorFieldStopChecks.of(factory));
        all.addAll(ValidatorRunStopChecks.of(factory));
        all.addAll(ValidatorCastChecks.of(factory));
        all.addAll(ValidatorCastPathChecks.of(factory));
        all.addAll(ValidatorFieldChecks.of(factory));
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
        ContractCheck.verifyAll(checks(), "validator");
    }
}

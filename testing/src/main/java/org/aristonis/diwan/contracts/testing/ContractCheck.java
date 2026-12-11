// --- about start ---
// desc: One named rule of the contract test kit, run as a plain method that throws AssertionError.
// outline: ContractCheck, name, run, toString, verifyAll
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One rule of a contract, with a stable name and a body that throws {@link AssertionError} when the
 * implementation under test breaks the rule.
 *
 * <p>A client never creates a check: the kit builds them and hands them out through
 * the {@code checks()} method of a kit class, so the set of rules stays the kit's own. The name
 * has the shape {@code <contract>.<group>.<rule>}, such as {@code source.read.missingIsEmpty} or
 * {@code repository.write.storedNullIsNotText}, and never changes once shipped, so a test report
 * or a build history can track a rule by it. The kit moves with the contract version: when the
 * forms a contract accepts grow, the matching checks change in the same release, and the release
 * notes name them.
 *
 * <p>A check is stateless and safe to run more than once, on any thread. Each run builds its own
 * instance of the implementation under test, so runs share nothing.
 */
public final class ContractCheck {

    private static final String PREFIX = "rule ";

    private final String name;
    private final Runnable body;

    /**
     * Creates a check; only the kit creates one, so there is no extension point.
     *
     * @param name the stable rule name, such as {@code source.read.missingIsEmpty}; not blank
     * @param body the rule, which throws an {@link AssertionError} when it is broken
     * @throws NullPointerException if {@code name} or {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    ContractCheck(String name, Runnable body) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(body, "body");
        if (name.trim().isEmpty()) {
            throw new IllegalArgumentException("a check needs a name");
        }
        this.name = name;
        this.body = body;
    }

    /**
     * Returns the stable name of the rule.
     *
     * @return the rule name, such as {@code source.read.missingIsEmpty}; never null or blank
     */
    public String name() {
        return name;
    }

    /**
     * Runs the rule once against a fresh instance of the implementation under test.
     *
     * <p>Every failure has the message {@code rule <name>: <detail>} and keeps the original failure
     * as its cause, so the stack trace of the implementation is there for debugging. When the
     * implementation throws an unexpected {@link RuntimeException}, the message names the class of
     * the exception and never repeats its text, because that text can quote a configuration value.
     * The cause is kept as it is, so a test runner that prints causes prints that text; treat the
     * output of a failed run as sensitive when the configuration holds secrets.
     *
     * @throws AssertionError if the implementation breaks the rule or throws unexpectedly
     */
    public void run() {
        try {
            body.run();
        } catch (AssertionError failure) {
            throw new AssertionError(PREFIX + name + ": " + failure.getMessage(), failure);
        } catch (RuntimeException failure) {
            throw new AssertionError(
                    PREFIX + name + ": threw " + failure.getClass().getName(), failure);
        }
    }

    /**
     * Returns the rule name, so a test report that prints the check shows the rule.
     *
     * @return the rule name; never null
     */
    @Override
    public String toString() {
        return name;
    }

    /**
     * Runs every check and reports all the broken rules together, as one error.
     *
     * <p>The run does not stop at the first failure. The message is {@code N of M <label> rules
     * failed:} followed by one line per failed rule, and each failure is also attached as a
     * suppressed error. Nothing is thrown when every check passes.
     *
     * @param checks the checks to run, in order; not null
     * @param label the word in the message that names the kind of rule, such as {@code source}
     * @throws AssertionError if at least one check fails
     */
    static void verifyAll(List<ContractCheck> checks, String label) {
        List<AssertionError> failures = new ArrayList<>();
        for (ContractCheck check : checks) {
            try {
                check.run();
            } catch (AssertionError failure) {
                failures.add(failure);
            }
        }
        if (failures.isEmpty()) {
            return;
        }
        StringBuilder message = new StringBuilder();
        message.append(failures.size()).append(" of ").append(checks.size())
                .append(' ').append(label).append(" rules failed:");
        for (AssertionError failure : failures) {
            message.append('\n').append(failure.getMessage());
        }
        AssertionError combined = new AssertionError(message.toString());
        failures.forEach(combined::addSuppressed);
        throw combined;
    }
}

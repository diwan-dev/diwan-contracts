// --- about start ---
// desc: Test-only Validator that runs its rules once, in overridable steps, and stores the result.
// outline: ReferenceValidator, run, runRule, runAtPath, callFieldRule, callAfterRule, sneaky
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;

/**
 * A reference {@link Validator} used only by tests: the first result call runs every rule once.
 *
 * <p>The class is not final so that a test can build a validator with one defect: each step of
 * a run is a protected method, and a subclass overrides the one it breaks. The default of
 * every step is the correct behaviour.
 *
 * <p>Thread safety: not thread safe; a test owns one instance.
 */
public class ReferenceValidator implements Validator {

    private final Map<String, Object> data;
    private final List<Map.Entry<String, List<ValidationRule>>> runList = new ArrayList<>();
    private final List<Map.Entry<String, List<ValidationRule>>> pending = new ArrayList<>();
    private final List<ValidationRule> afterRules = new ArrayList<>();
    private final List<ValidationError> recorded = new ArrayList<>();
    private final Map<String, List<ValidationRule>> failed = new LinkedHashMap<>();
    private final InMemoryMessageBag bag = new InMemoryMessageBag();
    private boolean ran;
    private boolean running;
    private Throwable failure;

    /**
     * Creates a validator over a copy of the data.
     *
     * @param data the input data, copied and made read-only
     * @param rules the rules by rule key, in rule order
     */
    protected ReferenceValidator(Map<String, Object> data,
            Map<String, List<ValidationRule>> rules) {
        this.data = ReferencePaths.unmodifiableDeep(data);
        runList.addAll(rules.entrySet());
    }

    @Override
    public boolean fails() {
        run();
        return !recorded.isEmpty();
    }

    @Override
    public Map<String, Object> validate() {
        return validated();
    }

    @Override
    public Map<String, Object> validated() {
        run();
        if (!recorded.isEmpty()) {
            throw new DiwanContractsValidationFailedException(errors());
        }
        List<String> paths = presentRuledPaths();
        Map<String, Object> result = new LinkedHashMap<>();
        for (String path : paths) {
            if (!hasRuledDescendant(paths, path)) {
                ReferencePaths.put(data, result, path, ReferencePaths.deepCopy(lookup(path)));
            }
        }
        return ReferencePaths.unmodifiableDeep(ReferencePaths.settle(result));
    }

    private List<String> presentRuledPaths() {
        List<String> paths = new ArrayList<>();
        for (Map.Entry<String, List<ValidationRule>> entry : runList) {
            for (String path : expand(entry.getKey())) {
                if (present(path) && !paths.contains(path)) {
                    paths.add(path);
                }
            }
        }
        return paths;
    }

    private static boolean hasRuledDescendant(List<String> paths, String path) {
        for (String other : paths) {
            if (other.startsWith(path + ".")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Map<String, List<ValidationRule>> failed() {
        run();
        Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<ValidationRule>> entry : failed.entrySet()) {
            List<ValidationRule> rules = new ArrayList<>(entry.getValue());
            copy.put(entry.getKey(), Collections.unmodifiableList(rules));
        }
        return Collections.unmodifiableMap(copy);
    }

    @Override
    public Validator sometimes(
            String attribute,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition) {
        Objects.requireNonNull(attribute, "attribute");
        return sometimes(Collections.singletonList(attribute), rules, condition);
    }

    @Override
    public Validator sometimes(
            Collection<String> attributes,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition) {
        Objects.requireNonNull(attributes, "attributes");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(condition, "condition");
        if (ran) {
            throw new DiwanContractsValidationAlreadyRunException();
        }
        if (condition.test(data)) {
            for (String attribute : attributes) {
                pending.add(
                        new AbstractMap.SimpleImmutableEntry<>(
                                Objects.requireNonNull(attribute, "attribute"),
                                new ArrayList<>(rules)));
            }
        }
        return this;
    }

    @Override
    public Validator after(ValidationRule rule) {
        Objects.requireNonNull(rule, "rule");
        if (ran) {
            throw new DiwanContractsValidationAlreadyRunException();
        }
        afterRules.add(rule);
        return this;
    }

    @Override
    public ValidationErrors errors() {
        run();
        return ReferenceErrors.of(recorded);
    }

    @Override
    public MessageBag getMessageBag() {
        run();
        return bag;
    }

    /** Runs every rule once; later calls replay the stored result or failure. */
    protected void run() {
        if (running) {
            throw new DiwanContractsValidationRunInProgressException();
        }
        if (ran) {
            if (failure != null) {
                throw sneaky(failure);
            }
            return;
        }
        ran = true;
        running = true;
        try {
            addSometimesRules();
            for (Map.Entry<String, List<ValidationRule>> entry : runList) {
                for (ValidationRule rule : entry.getValue()) {
                    runRule(entry.getKey(), rule);
                }
            }
            runAfterRules();
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable thrown) {
            failure = thrown;
            throw sneaky(thrown);
        } finally {
            running = false;
        }
    }

    /** Rethrows any Throwable without a throws clause, so a stored failure replays as it was. */
    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException sneaky(Throwable thrown) throws T {
        throw (T) thrown;
    }

    /** Moves the rules added by a condition into the run list. */
    protected void addSometimesRules() {
        runList.addAll(pending);
        pending.clear();
    }

    /** Runs the after rules against the whole data. */
    protected void runAfterRules() {
        for (ValidationRule rule : afterRules) {
            callAfterRule(rule, data, new Sink("", rule));
        }
    }

    /** Runs one rule at every path its key expands to. */
    protected void runRule(String ruleKey, ValidationRule rule) {
        for (String path : expand(ruleKey)) {
            runAtPath(path, rule);
        }
    }

    /** Runs one rule at one path, skipping an absent path unless the rule is implicit. */
    protected void runAtPath(String path, ValidationRule rule) {
        boolean isPresent = present(path);
        if (!isPresent && !rule.implicit()) {
            return;
        }
        Object value = isPresent ? lookup(path) : null;
        callFieldRule(rule, path, value, new Sink(path, rule));
    }

    /** Expands a rule key into the concrete data paths. */
    protected List<String> expand(String ruleKey) {
        return ReferencePaths.expand(data, ruleKey);
    }

    /** Reports whether the data holds a value at the path. */
    protected boolean present(String path) {
        return ReferencePaths.present(data, path);
    }

    /** Reads the value at the path. */
    protected Object lookup(String path) {
        return ReferencePaths.lookup(data, path);
    }

    /** Calls a field rule. */
    protected void callFieldRule(ValidationRule rule, String path, Object value,
            Failures failures) {
        callAware(rule);
        rule.validate(path, value, failures);
    }

    /** Calls an after rule. */
    protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
        callAware(rule);
        rule.validate("", value, failures);
    }

    private void callAware(ValidationRule rule) {
        if (rule instanceof ValidatorAwareRule) {
            ((ValidatorAwareRule) rule).setValidator(this);
        }
        if (rule instanceof DataAwareRule) {
            ((DataAwareRule) rule).setData(data);
        }
    }

    /** Records one failure for a field. */
    protected void recordFailure(String field, String text, ValidationRule rule) {
        Objects.requireNonNull(field, "attribute");
        Objects.requireNonNull(text, "message");
        if (text.isEmpty()) {
            throw new DiwanContractsMessageEmptyException(field);
        }
        recorded.add(new ReferenceError(field, lookup(field), text, rule));
        bag.add(field, text);
        List<ValidationRule> rules = failed.computeIfAbsent(field, key -> new ArrayList<>());
        if (!containsSame(rules, rule)) {
            rules.add(rule);
        }
    }

    private static boolean containsSame(List<ValidationRule> rules, ValidationRule rule) {
        for (ValidationRule known : rules) {
            if (known == rule) {
                return true;
            }
        }
        return false;
    }

    /** The sink one rule call reports to; a failure without an attribute goes to its path. */
    private final class Sink implements Failures {

        private final String path;
        private final ValidationRule rule;

        Sink(String path, ValidationRule rule) {
            this.path = path;
            this.rule = rule;
        }

        @Override
        public void fail(String message) {
            recordFailure(path, message, rule);
        }

        @Override
        public void fail(String attribute, String message) {
            recordFailure(attribute, message, rule);
        }
    }
}

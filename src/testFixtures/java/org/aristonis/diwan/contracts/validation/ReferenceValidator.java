// --- about start ---
// desc: Test-only Validator that runs its rules once, type rules first, in overridable steps.
// outline: ReferenceValidator, run, runRuleList, castAtPath, callTypeRule, recordCast,
// runCastAtPath, valueForRule, validatedValue, checkOneTypeRule, requireOneTypeRule, runRule,
// runAtPath, callFieldRule, callAfterRule, sneaky, CountingSink
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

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
    private final Map<String, Object> casts = new LinkedHashMap<>();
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
                Object value = ReferencePaths.deepCopy(validatedValue(path));
                ReferencePaths.put(data, result, path, value);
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
        for (String attribute : attributes) {
            Objects.requireNonNull(attribute, "attribute");
        }
        for (ValidationRule rule : rules) {
            Objects.requireNonNull(rule, "rule");
        }
        checkOneTypeRule(rules);
        if (condition.test(data)) {
            for (String attribute : attributes) {
                pending.add(
                        new AbstractMap.SimpleImmutableEntry<>(
                                attribute, new ArrayList<>(rules)));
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
                runRuleList(entry.getKey(), entry.getValue());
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

    /**
     * Throws when the list holds two or more type rules.
     *
     * @param rules the rule list to check
     * @throws DiwanContractsValidationTypeRuleDuplicateException if the list holds two or more
     *     {@link TypeRule} objects
     */
    protected void checkOneTypeRule(List<ValidationRule> rules) {
        requireOneTypeRule(rules);
    }

    /**
     * Throws when the list holds two or more type rules; shared with {@link ReferenceFactory}.
     *
     * @param rules the rule list to check
     */
    static void requireOneTypeRule(List<ValidationRule> rules) {
        int count = 0;
        for (ValidationRule rule : rules) {
            if (rule instanceof TypeRule<?>) {
                count++;
            }
        }
        if (count > 1) {
            throw new DiwanContractsValidationTypeRuleDuplicateException();
        }
    }

    /**
     * Runs one rule list: the type rule first at every path, then the other rules in list order.
     *
     * @param ruleKey the rule key the list belongs to
     * @param rules the rules of the list
     */
    protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
        TypeRule<?> typeRule = null;
        for (ValidationRule rule : rules) {
            if (rule instanceof TypeRule<?>) {
                typeRule = (TypeRule<?>) rule;
            }
        }
        if (typeRule == null) {
            for (ValidationRule rule : rules) {
                runRule(ruleKey, rule);
            }
            return;
        }
        Map<String, Object> listCasts = new LinkedHashMap<>();
        Set<String> failedPaths = new LinkedHashSet<>();
        for (String path : expand(ruleKey)) {
            castAtPath(path, typeRule, listCasts, failedPaths);
        }
        for (ValidationRule rule : rules) {
            if (rule == typeRule) {
                continue;
            }
            for (String path : expand(ruleKey)) {
                if (failedPaths.contains(path)) {
                    continue;
                }
                if (listCasts.containsKey(path)) {
                    runCastAtPath(path, rule, listCasts.get(path));
                } else {
                    runAtPath(path, rule);
                }
            }
        }
    }

    /**
     * Casts the value at one path, skipping an absent path unless the type rule is implicit.
     *
     * <p>A cast that did not fail goes into {@code listCasts} and is recorded for the result; a
     * cast during which {@code fail} was called goes into {@code failedPaths}.
     *
     * @param path the concrete data path
     * @param rule the type rule of the list
     * @param listCasts the cast values of this list by path, filled by this method
     * @param failedPaths the paths whose cast failed, filled by this method
     */
    protected void castAtPath(String path, TypeRule<?> rule, Map<String, Object> listCasts,
            Set<String> failedPaths) {
        boolean isPresent = present(path);
        if (!isPresent && !rule.implicit()) {
            return;
        }
        Object value = isPresent ? lookup(path) : null;
        CountingSink sink = new CountingSink(new Sink(path, rule));
        Object cast = callTypeRule(rule, path, value, sink);
        if (sink.count > 0) {
            failedPaths.add(path);
            return;
        }
        listCasts.put(path, cast);
        recordCast(path, cast);
    }

    /**
     * Calls the cast of a type rule.
     *
     * @param rule the type rule
     * @param path the concrete data path
     * @param value the input value, null when the path is absent
     * @param failures the sink for the failures of this call
     * @return the cast value
     */
    protected Object callTypeRule(TypeRule<?> rule, String path, Object value,
            Failures failures) {
        callAware(rule);
        return rule.cast(path, value, failures);
    }

    /**
     * Stores a successful cast for the result; a later cast at the same path replaces it.
     *
     * @param path the concrete data path
     * @param cast the cast value, which may be null
     */
    protected void recordCast(String path, Object cast) {
        casts.put(path, cast);
    }

    /**
     * Runs one other rule of a list with a type rule at one path, with the cast value.
     *
     * @param path the concrete data path
     * @param rule the rule to run
     * @param cast the cast value of the path
     */
    protected void runCastAtPath(String path, ValidationRule rule, Object cast) {
        if (!present(path) && !rule.implicit()) {
            return;
        }
        callFieldRule(rule, path, valueForRule(path, cast), new Sink(path, rule));
    }

    /**
     * Picks the value a rule next to a type rule receives.
     *
     * @param path the concrete data path
     * @param cast the cast value of the path
     * @return the cast value
     */
    protected Object valueForRule(String path, Object cast) {
        return cast;
    }

    /**
     * Picks the value the result holds at a path.
     *
     * @param path the concrete data path
     * @return the last cast value of the path, else the input value
     */
    protected Object validatedValue(String path) {
        return casts.containsKey(path) ? casts.get(path) : lookup(path);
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

    /** Counts the failures that pass through to the sink it wraps. */
    private static final class CountingSink implements Failures {

        private final Failures inner;
        private int count;

        CountingSink(Failures inner) {
            this.inner = inner;
        }

        @Override
        public void fail(String message) {
            count++;
            inner.fail(message);
        }

        @Override
        public void fail(String attribute, String message) {
            count++;
            inner.fail(attribute, message);
        }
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

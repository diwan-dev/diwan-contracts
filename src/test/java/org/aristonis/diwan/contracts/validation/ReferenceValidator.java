// --- about start ---
// desc: Test-only Validator that runs its rules once, in steps, and stores the result.
// outline: ReferenceValidator, run, runRule, runAtPath, callAware, runAfterRules, recordFailure,
// finalText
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
import org.aristonis.diwan.contracts.support.MessageBagException;

/**
 * A reference {@link Validator} used only by tests: the first result call runs every rule once.
 *
 * <p>Thread safety: not thread safe; a test owns one instance.
 */
final class ReferenceValidator implements Validator {

    private static final String ATTRIBUTE_PLACEHOLDER = ":attribute";

    private final Map<String, Object> data;
    private final List<Map.Entry<String, List<ValidationRule>>> runList = new ArrayList<>();
    private final List<Map.Entry<String, List<ValidationRule>>> pending = new ArrayList<>();
    private final List<ValidationRule> afterRules = new ArrayList<>();
    private final Map<String, String> messages;
    private final Map<String, String> attributes;
    private final List<ValidationError> recorded = new ArrayList<>();
    private final Map<String, List<ValidationRule>> failed = new LinkedHashMap<>();
    private final InMemoryMessageBag bag = new InMemoryMessageBag();
    private boolean ran;
    private boolean running;
    private RuntimeException failure;

    ReferenceValidator(
            Map<String, Object> data,
            Map<String, List<ValidationRule>> rules,
            Map<String, String> messages,
            Map<String, String> attributes) {
        this.data = ReferencePaths.unmodifiableDeep(data);
        this.messages = messages;
        this.attributes = attributes;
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
            throw ValidationException.failed(errors());
        }
        List<String> paths = presentRuledPaths();
        Map<String, Object> result = new LinkedHashMap<>();
        for (String path : paths) {
            if (!hasRuledDescendant(paths, path)) {
                ReferencePaths.put(
                        result, path, ReferencePaths.deepCopy(ReferencePaths.lookup(data, path)));
            }
        }
        return ReferencePaths.unmodifiableDeep(result);
    }

    private List<String> presentRuledPaths() {
        List<String> paths = new ArrayList<>();
        for (Map.Entry<String, List<ValidationRule>> entry : runList) {
            for (String path : ReferencePaths.expand(data, entry.getKey())) {
                if (ReferencePaths.present(data, path) && !paths.contains(path)) {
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
            throw ValidationException.alreadyRun();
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
            throw ValidationException.alreadyRun();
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

    private void run() {
        if (running) {
            throw ValidationException.runInProgress();
        }
        if (ran) {
            if (failure != null) {
                throw failure;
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
        } catch (RuntimeException thrown) {
            failure = thrown;
            throw thrown;
        } finally {
            running = false;
        }
    }

    private void addSometimesRules() {
        runList.addAll(pending);
        pending.clear();
    }

    private void runAfterRules() {
        for (ValidationRule rule : afterRules) {
            callAware(rule);
            rule.validate("", data, new Sink("", rule));
        }
    }

    private void runRule(String ruleKey, ValidationRule rule) {
        for (String path : ReferencePaths.expand(data, ruleKey)) {
            runAtPath(path, rule);
        }
    }

    private void runAtPath(String path, ValidationRule rule) {
        boolean isPresent = ReferencePaths.present(data, path);
        if (!isPresent && !rule.implicit()) {
            return;
        }
        callAware(rule);
        Object value = isPresent ? ReferencePaths.lookup(data, path) : null;
        rule.validate(path, value, new Sink(path, rule));
    }

    private void callAware(ValidationRule rule) {
        if (rule instanceof ValidatorAwareRule) {
            ((ValidatorAwareRule) rule).setValidator(this);
        }
        if (rule instanceof DataAwareRule) {
            ((DataAwareRule) rule).setData(data);
        }
    }

    private void recordFailure(String field, String text, ValidationRule rule) {
        Objects.requireNonNull(field, "attribute");
        Objects.requireNonNull(text, "message");
        if (text.isEmpty()) {
            throw MessageBagException.emptyMessage(field);
        }
        String shown = finalText(field, rule, text);
        recorded.add(new ReferenceError(field, ReferencePaths.lookup(data, field), shown, rule));
        bag.add(field, shown);
        List<ValidationRule> rules = failed.computeIfAbsent(field, key -> new ArrayList<>());
        if (!containsSame(rules, rule)) {
            rules.add(rule);
        }
    }

    private String finalText(String field, ValidationRule rule, String text) {
        String chosen = messages.getOrDefault(field + "." + rule.ruleName(), text);
        String display = attributes.get(field);
        return display == null ? chosen : chosen.replace(ATTRIBUTE_PLACEHOLDER, display);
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

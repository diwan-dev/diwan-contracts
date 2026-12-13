// --- about start ---
// desc: Test-only Factory that copies its inputs and returns a ReferenceValidator.
// outline: ReferenceFactory, make
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A reference {@link Factory} used only by tests; it copies everything it is given and runs
 * nothing.
 *
 * <p>Thread safety: stateless; safe to share between threads.
 */
final class ReferenceFactory implements Factory {

    @Override
    public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        return make(
                data,
                rules,
                Collections.<String, String>emptyMap(),
                Collections.<String, String>emptyMap());
    }

    @Override
    public Validator make(
            Map<String, Object> data,
            Map<String, List<ValidationRule>> rules,
            Map<String, String> messages,
            Map<String, String> attributes) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(attributes, "attributes");
        return new ReferenceValidator(
                ReferencePaths.deepCopyMap(data),
                copyRules(rules),
                copyTexts(messages),
                copyTexts(attributes));
    }

    private static Map<String, List<ValidationRule>> copyRules(
            Map<String, List<ValidationRule>> rules) {
        Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<ValidationRule>> entry : rules.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "rule key");
            List<ValidationRule> list = new ArrayList<>();
            for (ValidationRule rule : Objects.requireNonNull(entry.getValue(), "rules")) {
                list.add(Objects.requireNonNull(rule, "rule"));
            }
            copy.put(key, list);
        }
        return copy;
    }

    private static Map<String, String> copyTexts(Map<String, String> source) {
        Map<String, String> copy = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : source.entrySet()) {
            copy.put(
                    Objects.requireNonNull(entry.getKey(), "key"),
                    Objects.requireNonNull(entry.getValue(), "text"));
        }
        return copy;
    }
}

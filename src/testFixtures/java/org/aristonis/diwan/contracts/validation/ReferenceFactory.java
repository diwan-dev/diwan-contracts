// --- about start ---
// desc: Test-only Factory that copies its inputs, rejects two type rules, and calls a Maker.
// outline: ReferenceFactory, make, copyData, Maker
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A reference {@link Factory} used only by tests; it copies everything it is given and runs
 * nothing.
 *
 * <p>Thread safety: holds only its {@link Maker}; safe to share between threads when the maker
 * is.
 */
public final class ReferenceFactory implements Factory {

    private final Maker maker;

    /**
     * Creates a factory that builds {@link ReferenceValidator} instances.
     */
    public ReferenceFactory() {
        this(ReferenceValidator::new);
    }

    /**
     * Creates a factory that builds validators through the given maker.
     *
     * @param maker the function that builds a validator from copied inputs
     */
    public ReferenceFactory(Maker maker) {
        this.maker = Objects.requireNonNull(maker, "maker");
    }

    @Override
    public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(rules, "rules");
        return maker.make(copyData(data), copyRules(rules));
    }

    // Keys stay as given, so that the view of a validator finds an item by its real key.
    @SuppressWarnings("unchecked")
    private static Map<String, Object> copyData(Map<String, Object> data) {
        return (Map<String, Object>) copy(data);
    }

    private static Object copy(Object value) {
        if (value instanceof Map<?, ?>) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                copy.put(entry.getKey(), copy(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?>) {
            List<Object> copy = new ArrayList<>();
            for (Object item : (List<?>) value) {
                copy.add(copy(item));
            }
            return copy;
        }
        return value;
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
        for (List<ValidationRule> list : copy.values()) {
            ReferenceValidator.requireOneTypeRule(list);
        }
        return copy;
    }

    /**
     * Builds a {@link ReferenceValidator} from inputs that the factory has already copied.
     */
    @FunctionalInterface
    public interface Maker {

        /**
         * Builds the validator.
         *
         * @param data the copied data
         * @param rules the copied rules in rule order
         * @return the validator built from the inputs
         */
        ReferenceValidator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules);
    }
}

// --- about start ---
// desc: Test-only immutable ValidationError that keeps its input and rule by reference, public
//   so the exception tests in other packages can record failures.
// outline: ReferenceError, messageKey, parameters, ruleKey
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One recorded failure of a reference implementation, used only by tests.
 *
 * <p>The input, the rule and the parameters map are kept by reference, not copied, so the maker
 * of a record hands over the map it wants read back.
 *
 * <p>Thread safety: immutable; safe to share between threads.
 */
public final class ReferenceError implements ValidationError {

    private final String field;
    private final Object input;
    private final String message;
    private final ValidationRule rule;
    private final Optional<String> messageKey;
    private final Map<String, String> parameters;
    private final String ruleKey;

    /**
     * Creates a failure record with no message key and no parameters, whose rule key is the
     * field.
     *
     * @param field the data path of the failed field
     * @param input the raw input value, kept by reference; may be null
     * @param message the failure message
     * @param rule the rule that failed
     */
    public ReferenceError(String field, Object input, String message, ValidationRule rule) {
        this(field, input, message, rule, Optional.empty(), Collections.emptyMap(), field);
    }

    /**
     * Creates a failure record with a message key, parameters and a rule key.
     *
     * @param field the data path of the failed field
     * @param input the raw input value, kept by reference; may be null
     * @param message the failure message
     * @param rule the rule that failed
     * @param messageKey the message key, empty when the failure has none
     * @param parameters the parameters, kept by reference
     * @param ruleKey the rule key the failure belongs to
     */
    ReferenceError(String field, Object input, String message, ValidationRule rule,
            Optional<String> messageKey, Map<String, String> parameters, String ruleKey) {
        this.field = Objects.requireNonNull(field, "field");
        this.input = input;
        this.message = Objects.requireNonNull(message, "message");
        this.rule = Objects.requireNonNull(rule, "rule");
        this.messageKey = Objects.requireNonNull(messageKey, "messageKey");
        this.parameters = Objects.requireNonNull(parameters, "parameters");
        this.ruleKey = Objects.requireNonNull(ruleKey, "ruleKey");
    }

    @Override
    public String field() {
        return field;
    }

    @Override
    public Object input() {
        return input;
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public ValidationRule rule() {
        return rule;
    }

    @Override
    public Optional<String> messageKey() {
        return messageKey;
    }

    @Override
    public Map<String, String> parameters() {
        return parameters;
    }

    @Override
    public String ruleKey() {
        return ruleKey;
    }

    @Override
    public String toString() {
        return "ReferenceError{}";
    }
}

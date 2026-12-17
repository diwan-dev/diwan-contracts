// --- about start ---
// desc: Test-only immutable ValidationError that keeps its input and rule by reference, public
//   so the exception tests in other packages can record failures.
// outline: ReferenceError
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Objects;

/**
 * One recorded failure of a reference implementation, used only by tests.
 *
 * <p>The input and the rule are kept by reference, not copied.
 *
 * <p>Thread safety: immutable; safe to share between threads.
 */
public final class ReferenceError implements ValidationError {

    private final String field;
    private final Object input;
    private final String message;
    private final ValidationRule rule;

    /**
     * Creates a failure record.
     *
     * @param field the data path of the failed field
     * @param input the raw input value, kept by reference; may be null
     * @param message the failure message
     * @param rule the rule that failed
     */
    public ReferenceError(String field, Object input, String message, ValidationRule rule) {
        this.field = Objects.requireNonNull(field, "field");
        this.input = input;
        this.message = Objects.requireNonNull(message, "message");
        this.rule = Objects.requireNonNull(rule, "rule");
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
    public String toString() {
        return "ReferenceError{}";
    }
}

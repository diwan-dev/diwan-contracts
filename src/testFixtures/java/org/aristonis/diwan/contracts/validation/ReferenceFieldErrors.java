// --- about start ---
// desc: Test-only immutable FieldErrors built once from a copy of the given list.
// outline: ReferenceFieldErrors
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The errors of one field in a reference implementation, used only by tests.
 *
 * <p>Thread safety: immutable; safe to share between threads.
 */
final class ReferenceFieldErrors implements FieldErrors {

    private final List<ValidationError> errors;
    private final List<String> ruleNames;

    /**
     * Creates the errors of one field.
     *
     * @param inOrder the errors in failure order; copied, never wrapped
     */
    ReferenceFieldErrors(List<ValidationError> inOrder) {
        Objects.requireNonNull(inOrder, "inOrder");
        this.errors = Collections.unmodifiableList(new ArrayList<>(inOrder));
        Set<String> names = new LinkedHashSet<>();
        for (ValidationError error : errors) {
            names.add(error.rule().ruleName());
        }
        this.ruleNames = Collections.unmodifiableList(new ArrayList<>(names));
    }

    @Override
    public Optional<ValidationError> rule(String ruleName) {
        Objects.requireNonNull(ruleName, "ruleName");
        for (ValidationError error : errors) {
            if (error.rule().ruleName().equals(ruleName)) {
                return Optional.of(error);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<String> rules() {
        return ruleNames;
    }

    @Override
    public Optional<ValidationError> first() {
        return errors.isEmpty() ? Optional.empty() : Optional.of(errors.get(0));
    }

    @Override
    public List<ValidationError> all() {
        return errors;
    }

    @Override
    public String toString() {
        return "ReferenceFieldErrors{errors=" + errors.size() + "}";
    }
}

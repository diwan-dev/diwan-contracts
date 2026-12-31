// --- about start ---
// desc: Test-only ValidatesWhenResolved that validates its data through ReferenceFactory.
// outline: ReferenceFormRequest, validateResolved
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * A form request used only by tests; it checks its data with the reference validator when the
 * container resolves it.
 *
 * <p>Thread safety: not thread safe; a test owns one instance.
 */
final class ReferenceFormRequest implements ValidatesWhenResolved {

    private final Map<String, Object> data;
    private final Map<String, List<ValidationRule>> rules;

    ReferenceFormRequest(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        this.data = Objects.requireNonNull(data, "data");
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    /**
     * Validates the data with the reference validator.
     *
     * <p>It returns normally when every rule passes.
     *
     * @throws DiwanContractsValidationFailedException if a rule fails, with code
     *     {@code VALIDATION_FAILED}
     */
    @Override
    public void validateResolved() {
        Validator validator = new ReferenceFactory().make(data, rules);
        validator.validate();
    }
}

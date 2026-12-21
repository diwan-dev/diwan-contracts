// --- about start ---
// desc: The error of a rule list that holds more than one type rule.
// outline: DiwanContractsValidationTypeRuleDuplicateException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Collections;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when a rule list given to {@code make} or {@code sometimes} holds two or more
 * type rules, code {@code VALIDATION_TYPE_RULE_DUPLICATE}.
 *
 * <p>The context is empty and no cause is attached. The message is constant text.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationTypeRuleDuplicateException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a rule list that holds more than one type rule.
     */
    public DiwanContractsValidationTypeRuleDuplicateException() {
        super(
                DiwanContractsErrorCode.VALIDATION_TYPE_RULE_DUPLICATE,
                "A rule list holds more than one type rule; keep one type rule per field",
                Collections.<String, Object>emptyMap());
    }
}

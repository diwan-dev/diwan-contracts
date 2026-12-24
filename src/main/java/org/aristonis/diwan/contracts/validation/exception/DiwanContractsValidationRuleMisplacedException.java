// --- about start ---
// desc: The error of a rule that cannot work where it was placed.
// outline: DiwanContractsValidationRuleMisplacedException
// --- about end ---
package org.aristonis.diwan.contracts.validation.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;

/**
 * The error raised when a rule cannot work where it was placed, code
 * {@code VALIDATION_RULE_MISPLACED}.
 *
 * <p>There are two causes: the rule asks for a path with more stars than its rule key, or a rule
 * that works on a field is given to {@code after}, which has no field.
 *
 * <p>The context key {@code rule} holds the rule name. The message is constant text, no path,
 * field name or input value is carried, and no cause is attached.
 *
 * <p>Thread safety: immutable after construction, safe to share and to throw across threads.
 */
public final class DiwanContractsValidationRuleMisplacedException
        extends DiwanContractsValidationException {

    private static final long serialVersionUID = 1L;

    private static final String RULE = "rule";

    /**
     * Creates the error for a rule that cannot work where it was placed.
     *
     * @param rule the rule name, the {@code ruleName()} of the rule
     * @throws NullPointerException if {@code rule} is {@code null}
     */
    public DiwanContractsValidationRuleMisplacedException(String rule) {
        super(
                DiwanContractsErrorCode.VALIDATION_RULE_MISPLACED,
                "A rule cannot work where it was placed; ask for no more stars than the rule key"
                        + " has, and give a rule that works on a field to a rule list, not to after",
                context(RULE, Objects.requireNonNull(rule, RULE)));
    }
}

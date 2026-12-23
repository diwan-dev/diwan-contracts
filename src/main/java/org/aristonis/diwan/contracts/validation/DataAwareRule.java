// --- about start ---
// desc: Contract for a validation rule that reads the whole input data set.
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Map;

/**
 * Marks a validation rule that needs the other fields of the input, not only its own value.
 *
 * <p>The validator passes the full input data to the rule before each {@code validate},
 * {@link ValidationRule#validateMissing} or {@link TypeRule#cast} call, so a rule can compare one
 * field with another, for example a confirmation field with its password. The validator builds one
 * read-only copy of the input and passes that same view to every data-aware rule.
 *
 * <p>The view always holds the input values, never cast values. A rule that needs the cast value
 * of another field implements {@link CastAwareRule}.
 *
 * <p>A rule that only needs to read input values implements {@link FieldAwareRule} instead: it
 * holds no state, and its view reads the item of the current field under a wildcard key. A rule
 * may implement both.
 *
 * <p>Thread safety: a rule that implements this interface holds state and is called by one thread
 * at a time. An instance must not be shared between validators.
 */
public interface DataAwareRule {

    /**
     * Gives the rule the input data for the next rule call.
     *
     * <p>The validator calls this on the same thread as the rule call, {@code validate},
     * {@link ValidationRule#validateMissing} or {@link TypeRule#cast}, and before each one, so one
     * rule instance used on two fields is set twice. The argument is the validator's shared
     * read-only view: the rule keeps it without copying.
     *
     * @implSpec An implementation keeps the argument as given and never copies it. The view is
     *     unmodifiable: any attempt to change it throws {@link UnsupportedOperationException}.
     *     Values are null, String, Number, Boolean, a map with non-null keys, a list, or any other
     *     object; any other object is kept by reference and treated as opaque.
     * @param data the input data keyed by field name; never null
     */
    void setData(Map<String, Object> data);
}

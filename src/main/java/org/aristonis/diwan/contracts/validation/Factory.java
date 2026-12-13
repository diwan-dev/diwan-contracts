// --- about start ---
// desc: Contract for building a validator from input data and rules.
// outline: Factory, make
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.List;
import java.util.Map;

/**
 * Builds a {@link Validator} from input data and the rules for its fields.
 *
 * <p>The data must be a tree of maps and lists. A cycle in the data is undefined behaviour: the
 * copy made at {@code make} may not terminate. Rule strings such as {@code required|max:255},
 * {@code extend}, {@code extendImplicit} and replacers are not part of this contract; the
 * diwan-validation package owns them.
 *
 * <ol>
 *   <li>Copy at make. The implementation copies the data (deep: nested maps and lists), the rules
 *       and the two maps when {@code make} is called, so a later change by the caller never
 *       reaches the run. The rule objects themselves are kept by reference.
 *   <li>Run order. The iteration order of {@code rules} is the run order, so callers pass an
 *       insertion-ordered map.
 *   <li>Wildcard. A {@code *} as a whole path segment in a rule key stands for each existing
 *       list item or map value at that place. The rule is called with the concrete path, for
 *       example {@code tags.1}. Two stars give the cross product of both places. A map key that
 *       contains a dot is not supported in a path. An empty list runs nothing, implicit rules
 *       included. A non-container item under {@code items.*.x} counts as missing. The copy the
 *       validator keeps is random-access.
 *   <li>Messages and attributes. A {@code messages} key has the form
 *       {@code <field>.<ruleName>}, split at the last dot, and replaces the text that rule reported
 *       for that field.
 *       {@code attributes} maps a field to a display name that replaces the placeholder
 *       {@code :attribute} in message text; no other placeholder is replaced.
 *   <li>One view. The validator makes one read-only copy of the input and shares it with every
 *       data-aware rule.
 *   <li>Null. A null argument, or a null key or element in {@code rules}, is a
 *       {@link NullPointerException}.
 *   <li>Nothing runs. {@code make} runs no rule; the first result call of the returned validator
 *       does.
 * </ol>
 *
 * <p>Thread safety: the factory is safe for concurrent {@code make} calls; each validator it
 * returns is not.
 */
public interface Factory {

    /**
     * Builds a validator with the default messages and attribute names.
     *
     * @param data the input, a tree of maps and lists; never null
     * @param rules the rules per field path, in run order; never null, with no null key or
     *     element
     * @return a validator that has not run yet; never null
     * @throws NullPointerException if an argument, or a key or element in {@code rules}, is null
     */
    Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules);

    /**
     * Builds a validator with message overrides and attribute display names.
     *
     * @param data the input, a tree of maps and lists; never null
     * @param rules the rules per field path, in run order; never null, with no null key or
     *     element
     * @param messages the message texts keyed {@code <field>.<ruleName>}; never null
     * @param attributes the display name per field, used for {@code :attribute}; never null
     * @return a validator that has not run yet; never null
     * @throws NullPointerException if an argument, or a key or element in {@code rules}, is null
     */
    Validator make(
            Map<String, Object> data,
            Map<String, List<ValidationRule>> rules,
            Map<String, String> messages,
            Map<String, String> attributes);
}

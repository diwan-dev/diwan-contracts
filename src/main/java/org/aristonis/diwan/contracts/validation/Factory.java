// --- about start ---
// desc: Contract for building a validator from input data and rules, with one type rule at most.
// outline: Factory, make
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

/**
 * Builds a {@link Validator} from input data and the rules for its fields.
 *
 * <p>The data must be a tree of maps and lists. A cycle in the data is undefined behaviour: the
 * copy made at {@code make} may not terminate. Rule strings such as {@code required|max:255},
 * {@code extend}, {@code extendImplicit} and replacers are not part of this contract; the
 * diwan-validation package owns them.
 *
 * <ol>
 *   <li>Copy at make. The implementation copies the data (deep: nested maps and lists) and the
 *       rules when {@code make} is called, so a later change by the caller never
 *       reaches the run. The rule objects themselves are kept by reference.
 *   <li>Run order. The iteration order of {@code rules} is the run order, so callers pass an
 *       insertion-ordered map.
 *   <li>Wildcard. A {@code *} as a whole path segment in a rule key stands for each existing
 *       list item or map value at that place. The rule is called with the concrete path, for
 *       example {@code tags.1}. Two stars give the cross product of both places. A rule
 *       key cannot name a map key that contains a dot, because the dot separates its segments; a
 *       star still takes such an entry, and the text of its concrete path is then ambiguous. A
 *       rule key with an empty segment is not supported. An empty list runs nothing, implicit
 *       rules included. A non-container item under {@code items.*.x} counts as missing. The copy the
 *       validator keeps is random-access. The list of a wildcard key runs path by path: it
 *       finishes one concrete path, its cast and then its rules, before it starts the next. A
 *       {@link FieldAwareRule} reads another field of the same item with a star of its own; see
 *       {@link FieldValues}.
 *   <li>List index. This grammar applies only when the segment addresses a list. In a rule key a
 *       list index is {@code 0|[1-9][0-9]*}: ASCII digits, no sign and no leading zero, such as
 *       {@code 0}, {@code 1} or {@code 10}. Any other segment, such as {@code 01}, {@code +1}, a
 *       non-ASCII digit or a number too large for a list, names no list item, so the field
 *       counts as missing. When the segment addresses a map, the grammar does not apply: the
 *       segment is matched against the map keys by {@code equals}, so a key such as {@code 01}
 *       is found.
 *   <li>Rule text. The validator never changes the text a rule reports and never renders text of
 *       its own: {@link ValidationError#message()} is the text as the rule gave it. The
 *       application owns the text its user reads and maps {@link ValidationError#messageKey()}
 *       and {@link ValidationError#parameters()} to it; without a key it falls back to
 *       {@link ValidationRule#ruleName()} or to the message.
 *   <li>One view. The validator makes one read-only copy of the input, and the input values that
 *       every {@link FieldAwareRule} reads through its {@link FieldValues} come from it.
 *   <li>Null. A null argument, or a null key or element in {@code rules}, is a
 *       {@link NullPointerException}.
 *   <li>Type rules. A rule list holds at most one {@link TypeRule}; see {@link TypeRule} and
 *       {@link Validator} for its run order and for the cast values.
 *   <li>Nothing runs. {@code make} runs no rule; the first result call of the returned validator
 *       does.
 * </ol>
 *
 * <p>Thread safety: the factory is safe for concurrent {@code make} calls; each validator it
 * returns is not.
 */
public interface Factory {

    /**
     * Builds a validator from the data and the rules.
     *
     * @param data the input, a tree of maps and lists; never null
     * @param rules the rules per field path, in run order; never null, with no null key or
     *     element
     * @return a validator that has not run yet; never null
     * @throws NullPointerException if an argument, or a key or element in {@code rules}, is null
     * @throws DiwanContractsValidationTypeRuleDuplicateException if a rule list holds more than
     *     one {@link TypeRule}, with code {@code VALIDATION_TYPE_RULE_DUPLICATE}; checked after
     *     the null checks
     * @throws DiwanContractsValidationRuleMisplacedException if the implementation knows that a
     *     rule asks for a path with more stars than the rule key, with code
     *     {@code VALIDATION_RULE_MISPLACED}
     */
    Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules);
}

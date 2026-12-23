// --- about start ---
// desc: Contract for the view of field values after their casts, given to a cast-aware rule.
// outline: CastValues, has, get
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Reads the value of any field as its {@link TypeRule} casts it.
 *
 * <p>The view is valid only during the {@code validate} or
 * {@link ValidationRule#validateMissing} call it was given for. A null value is told apart from a
 * field without a value: see {@link #has}. A missing field and a failed cast both have no
 * value; a rule that must tell them apart also implements {@link DataAwareRule}, because the
 * input holds a field whose cast failed.
 *
 * <ol>
 *   <li>Path. A path is concrete, with dots for nesting, and follows the grammar of
 *       {@link Factory}: a list item is named by {@code 0|[1-9][0-9]*}, and a map key is matched
 *       by {@code equals}, so {@code 01} names no list item and is a plain map key. A path with a
 *       {@code *} segment or an empty segment, a trailing dot included, names nothing. It is
 *       looked up in the input, never inside the cast value of a parent.
 *   <li>Once. A field is cast when it is first asked for or at its own turn, whichever comes
 *       first, whatever the order of the keys. Each rule list casts a path at most once per run,
 *       and a null cast value is kept like any other. A field is cast on demand even when its
 *       own rules are skipped.
 *   <li>Which value. A path with a type rule gives the cast value. When several rule lists with a
 *       type rule reach it, the last list in run order whose type rule is called for the value
 *       decides, lists added by {@code sometimes} included. A path without a type rule of its own
 *       gives the input value, even when paths below it have type rules.
 *   <li>Allowed null. A present null that a rule allows with
 *       {@link ValidationRule#allowsNull()} is not cast by a type rule that is not implicit. An
 *       implicit type rule is called, and its cast value is what the view gives.
 *   <li>Errors. The failures of a cast made on demand are held and recorded under the type rule
 *       at the field's own turn. They are discarded when that turn never comes, because the run
 *       stopped first or the path was skipped.
 *   <li>Throws. A throw from a cast made on demand reaches the asking rule and ends the run even
 *       when the rule catches it; see {@link Validator}.
 * </ol>
 *
 * <p>Thread safety: not thread-safe; it is used by the thread of the rule call only.
 */
public interface CastValues {

    /**
     * Tells whether the path has a value to read.
     *
     * <p>Asking may cast the field.
     *
     * @param path the concrete field path; never null
     * @return false if the field is missing or its cast failed; true otherwise, a null value
     *     included
     * @throws NullPointerException if {@code path} is null
     * @throws RuntimeException if the cast made by this call threw an exception, or an earlier
     *     cast on demand did
     * @throws Error if the cast made by this call threw an error, or an earlier cast on demand
     *     did
     */
    boolean has(String path);

    /**
     * Returns the value at the path, casting the field if it has not been cast yet.
     *
     * <p>Each map and list in the returned value is an unmodifiable copy with the same keys and
     * order, made no later than the first read, so a later change to the object the cast returned
     * does not show in it. Later calls may return the same copy. Any other object is returned as
     * it is.
     *
     * @param path the concrete field path; never null
     * @return the cast value, or the input value when the path has no type rule; null when the
     *     value is null, and also when {@link #has} is false for the path
     * @throws NullPointerException if {@code path} is null
     * @throws RuntimeException if the cast made by this call threw an exception, or an earlier
     *     cast on demand did
     * @throws Error if the cast made by this call threw an error, or an earlier cast on demand
     *     did
     */
    Object get(String path);
}

// --- about start ---
// desc: Contract for the view of the fields, given to a field-aware rule for one call.
// outline: FieldValues, ruleKey, has, get, hasCast, getCast
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;

/**
 * Reads any field of the input, from the point of view of the field a rule is called for.
 *
 * <p>The view gives two kinds of value and tells a field that is present with a null value from a
 * missing one. {@link #has} and {@link #get} read the input values and never run a cast.
 * {@link #hasCast} and {@link #getCast} read the value as the {@link TypeRule} of the path casts
 * it; either may run that cast, and then throws what the cast threw.
 *
 * <p>A rule reads its own field with {@code get(ruleKey())} and a sibling of it with
 * {@code get(ruleKey() + "_confirmation")}; under a rule key with stars, both stay in the item of
 * the call. When the rule key ends in a star, as {@code tags.*} does, the second path is
 * {@code tags.*_confirmation}: its last segment is not a star, so it names a map key of that exact
 * text.
 *
 * <p>A rule checks the type of each value it reads and reports an unexpected one as a failure,
 * never as an exception. It never builds a path from an input value or from a map key of the input:
 * a dot, a star or an empty part in it changes which field the path names, or makes the call throw.
 *
 * <ol>
 *   <li>Path. A path is written like a rule key of {@link Factory}, with dots for nesting, and is
 *       always read from the top of the input. A list item is named by {@code 0|[1-9][0-9]*} and
 *       a map key is matched by {@code equals}, so {@code 01} names no list item and is a plain
 *       map key.
 *   <li>Star. A {@code *} takes the item of the current field. The first star of the path stands
 *       for the item that the first star of the rule key stands for in this call, the second star
 *       for the second, and so on. A rule on {@code items.*.code} that asks for
 *       {@code items.*.type} so reads the type of the same item.
 *   <li>Real keys. A star is filled with the map key or the list position itself, never with its
 *       text, so an item whose key holds a dot, is empty, is null or is not a {@link String} is
 *       found, and no other field is read in its place. Only where one path has a list and the
 *       other a map is the text compared: position 0 and the {@code String} key {@code "0"} name
 *       each other.
 *   <li>Mistakes. They are the same on all four path methods, and each is refused before the
 *       input is read or a cast is run; none reads as a missing field. A null path is a
 *       {@link NullPointerException}. An empty path or a path with an empty segment is an
 *       {@link IllegalArgumentException}, whose message does not quote the path. A path with
 *       more stars than the rule key is a
 *       {@link DiwanContractsValidationRuleMisplacedException}, which names the rule only. An
 *       {@code after} rule has no rule key, so any star in its paths is that error.
 *   <li>Cast path. The cast methods look the path up in the input, never inside the cast value of
 *       a parent.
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
 * <p>The view is valid only during the rule call it was given for; a rule must not keep it.
 *
 * <p>Thread safety: not thread-safe; it is used by the thread of the rule call only.
 */
public interface FieldValues {

    /**
     * Returns the rule key of the rule list that holds the rule.
     *
     * <p>It is the key as written, stars included, and stays that of the rule's own list when the
     * rule runs ahead of it, as an implicit rule does. For rules added by {@code sometimes} it is
     * the attribute given there. For an {@code after} rule this text is empty, while
     * {@link ValidationError#ruleKey()} of its failure is the reported field.
     *
     * @return the rule key; empty for an {@code after} rule, never null
     */
    String ruleKey();

    /**
     * Tells whether the input holds the field, without running a cast.
     *
     * @param path the field path, which may hold stars; never null
     * @return true if the field is present, with a null value included; false if it is missing
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty or has an empty segment
     * @throws DiwanContractsValidationRuleMisplacedException if {@code path} is a path with more
     *     stars than the rule key, with code {@code VALIDATION_RULE_MISPLACED}
     */
    boolean has(String path);

    /**
     * Returns the input value of the field, without running a cast.
     *
     * <p>A map or list is read-only, at every depth: any attempt to change it throws
     * {@link UnsupportedOperationException}. Values are null, String, Number, Boolean, a map, a
     * list, or any other object; any other object is kept by reference and treated as opaque.
     *
     * @param path the field path, which may hold stars; never null
     * @return the input value; null when the value is null, and also when {@link #has} is false
     *     for the path
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty or has an empty segment
     * @throws DiwanContractsValidationRuleMisplacedException if {@code path} is a path with more
     *     stars than the rule key, with code {@code VALIDATION_RULE_MISPLACED}
     */
    Object get(String path);

    /**
     * Tells whether the field has a cast value to read.
     *
     * <p>Asking may cast the field. A missing field and a failed cast both give false;
     * {@link #has} tells them apart.
     *
     * @param path the field path, which may hold stars; never null
     * @return false if the field is missing or its cast failed; true otherwise, a null value
     *     included
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty or has an empty segment
     * @throws DiwanContractsValidationRuleMisplacedException if {@code path} is a path with more
     *     stars than the rule key, with code {@code VALIDATION_RULE_MISPLACED}
     * @throws RuntimeException if the cast made by this call threw an exception, or an earlier
     *     cast on demand did
     * @throws Error if the cast made by this call threw an error, or an earlier cast on demand
     *     did
     */
    boolean hasCast(String path);

    /**
     * Returns the cast value of the field, casting it if it has not been cast yet.
     *
     * <p>Each map and list in the returned value is an unmodifiable copy with the same keys and
     * order, made no later than the first read, so a later change to the object the cast returned
     * does not show in it. Later calls may return the same copy. Any other object is returned as
     * it is.
     *
     * @param path the field path, which may hold stars; never null
     * @return the cast value, or the input value when the path has no type rule; null when the
     *     value is null, and also when {@link #hasCast} is false for the path
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty or has an empty segment
     * @throws DiwanContractsValidationRuleMisplacedException if {@code path} is a path with more
     *     stars than the rule key, with code {@code VALIDATION_RULE_MISPLACED}
     * @throws RuntimeException if the cast made by this call threw an exception, or an earlier
     *     cast on demand did
     * @throws Error if the cast made by this call threw an error, or an earlier cast on demand
     *     did
     */
    Object getCast(String path);
}

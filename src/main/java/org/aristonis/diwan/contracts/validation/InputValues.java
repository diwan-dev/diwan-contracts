// --- about start ---
// desc: Contract for the view of the input fields, given to a field-aware rule for one call.
// outline: InputValues, has, get
// --- about end ---
package org.aristonis.diwan.contracts.validation;

/**
 * Reads any field of the input, from the point of view of the field a rule is called for.
 *
 * <p>The view holds the input values, never cast values, and tells a field that is present with a
 * null value from a missing one.
 *
 * <ol>
 *   <li>Path. A path is written like a rule key of {@link Factory}, with dots for nesting, and is
 *       always read from the top of the input. A list item is named by {@code 0|[1-9][0-9]*} and
 *       a map key is matched by {@code equals}.
 *   <li>Star. A {@code *} takes the item of the current field. The first star of the path stands
 *       for the item that the first star of the rule key stands for in this call, the second star
 *       for the second, and so on. A rule on {@code items.*.code} that asks for
 *       {@code items.*.type} so reads the type of the same item. The rule key is the key of the
 *       rule list that holds the rule.
 *   <li>Real keys. A star is filled with the map key or the list position itself, never with its
 *       text, so an item whose key holds a dot, is empty, is null or is not a {@link String} is
 *       found, and no other field is read in its place. Only where one path has a list and the
 *       other a map is the text compared: position 0 and the {@code String} key {@code "0"} name
 *       each other.
 *   <li>Mistakes. A null path is a {@link NullPointerException}. An empty path, a path with an
 *       empty segment, and a path with more stars than the rule key has are mistakes in the rule
 *       and an {@link IllegalArgumentException}, never a missing field. An {@code after} rule has
 *       no rule key, so it asks for paths without a star. The exception names the asked path and
 *       no key or value of the input.
 * </ol>
 *
 * <p>The view is valid only during the rule call it was given for; a rule must not keep it.
 *
 * <p>Thread safety: not thread-safe; it is used by the thread of the rule call only.
 */
public interface InputValues {

    /**
     * Tells whether the input holds the field.
     *
     * @param path the field path, which may hold stars; never null
     * @return true if the field is present, with a null value included; false if it is missing
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty, has an empty segment or has more
     *     stars than the rule key
     */
    boolean has(String path);

    /**
     * Returns the input value of the field.
     *
     * <p>A map or list is read-only, at every depth.
     *
     * @param path the field path, which may hold stars; never null
     * @return the input value; null when the value is null, and also when {@link #has} is false
     *     for the path
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty, has an empty segment or has more
     *     stars than the rule key
     */
    Object get(String path);
}

// --- about start ---
// desc: A configuration source that can also be changed at run time while other threads read it.
// outline: has, set, setAll, prepend, push, getStringList, toMap
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.support.Arrayable;

/**
 * A {@link ConfigSource} that can be changed at run time while other threads read it.
 *
 * <p>A repository is every read of a source plus four writes and a presence test. {@link
 * #set(String, Object)}, {@link #setAll(Map)}, {@link #prepend(String, Object)} and {@link
 * #push(String, Object)} change the content, and {@link #has(String)} tells whether a key holds
 * anything. Its content is also available as plain data through {@link #toMap()}. A plain
 * {@link ConfigSource} is not an {@link Arrayable}; only a repository is. A repository inherits
 * {@link #maxKeyDepth()} from its source, and {@link #toMap()} never holds a deeper path.
 *
 * <p>The values a repository accepts are these, for {@code set}, {@code setAll}, {@code prepend}
 * and {@code push} alike unless a method says otherwise:
 * <ul>
 *   <li>a {@link String}, an {@link Integer}, a {@link Long}, a finite {@link Double}, a {@link
 *       Boolean}, any {@link Enum} constant, or a {@link java.time.Duration} that is not
 *       negative;
 *   <li>{@code null}, for {@code set} and {@code setAll} only, which stores a {@code null};
 *   <li>a {@link List} of the scalars above, for {@code set} and {@code setAll} only, whose
 *       elements are never {@code null} and never a list.
 * </ul>
 * Anything else, such as a {@link Map}, a custom object, a {@code float}, a {@code short}, a
 * nested list, a {@code null} list element, {@code NaN}, an infinite double or a negative
 * duration, fails with code {@code CONFIG_UNSUPPORTED_VALUE}, also as a list element, and nothing
 * is stored. The text of a stored duration has no sign, so a negative one could not be read back.
 * The accepted forms may grow in a later release. A form
 * rejected today may be accepted later, never the other way round. A nested map is written through
 * {@code setAll} with dot-separated keys; there is no write that takes a map as a value. The
 * repository sets no cap on the length of a list or on the number of keys. {@link ConfigValues}
 * holds the shared copy and text helpers that an implementation uses for these values.
 *
 * <p>A value stored as a scalar reads, through the text view and every typed read, as its native
 * text: an {@link Integer} or a {@link Long} as its decimal digits, a {@link Double} as {@link
 * Double#toString(double)}, a {@link Boolean} as {@code true} or {@code false}, an enum constant
 * as its {@link Enum#name()}, and a {@link java.time.Duration} as its ISO-8601 text. So
 * {@code 30} stored as an {@link Integer}, as a {@link Long} and as the text {@code "30"} give the
 * same text, the same {@code int} and the same {@code long}. The typed reads derive from that text
 * and keep every rule of {@link ConfigSource}: a stored {@code 3.5} or {@code 3.0} read as an
 * {@code int}, a stored {@code 1.0E10} read as a {@code long}, and a stored {@code long} above the
 * {@code int} range read as an {@code int} fail with code {@code CONFIG_VALUE_INVALID} and are
 * never cut. A stored list reads as the indexed children {@code key.0} to {@code key.n-1}: through
 * {@link #get(String)}, {@link #keys(String)} and {@link #getStringList(String)}. The text of the
 * list key itself is empty, as it is for any key that has children.
 *
 * <p>A stored {@code null} reads as empty in the text read and in every typed read, never as the
 * text {@code null} and never as an error, while {@link #has(String)} is {@code true} for it. A
 * {@code null} is a value: setting a key below it is a conflict, as it is below any single value.
 *
 * <p>A repository built from a nested tree, such as the result of {@link
 * ConfigFile#values(ConfigSource)}, reads a {@code null} leaf and an empty map in that tree as not
 * set: {@link #has(String)} is {@code false} for such a key, and setting a key below it is
 * allowed. So a map that holds only these is not set either. An empty list is a stored empty list.
 * This rule is about the tree only: {@code set(key, null)} still stores a {@code null}, as
 * described above.
 *
 * @implSpec An implementation writes ten methods: {@link #get(String)}, {@link #keys(String)},
 *     {@link #getStringList(String)}, {@link #has(String)}, {@link #set(String, Object)},
 *     {@link #setAll(Map)}, {@link #prepend(String, Object)}, {@link #push(String, Object)},
 *     {@link #toMap()} and {@link #snapshot(String)}, which {@link ConfigSource} declares. The
 *     write methods have no default: a default {@code prepend} or
 *     {@code push} built on reads would read the list and write it back in two steps, so two
 *     threads could lose an element, and it would turn typed elements into text. The typed
 *     reads are defaults that derive from {@link #get(String)}, so an implementation that stores
 *     native values needs no override. It follows these rules:
 *     <ol>
 *       <li>Reads and writes are safe to mix across threads without locking by the caller. A read
 *           that runs during a write sees the state before the write or the state after it, never
 *           a mix of the two, never an error and never {@code null}.
 *       <li>Each write takes effect as a whole, and writes from several threads are applied one
 *           after the other, none lost: {@code push} from four threads keeps every element.
 *       <li>{@code set} and {@code setAll} copy the caller's value or map once, with {@link
 *           ConfigValues#copyForSet(String, Object)}, and {@code push} and {@code prepend} check
 *           the element once, with {@link ConfigValues#checkElement(String, Object)}. Each call
 *           validates the copy before the lock, so a concurrent change by the caller cannot slip
 *           past the check. Only then do they take the write lock, check the conflicts against the
 *           stored state and swap in the result. Stored nodes are fresh unmodifiable maps and
 *           lists, never the caller's objects.
 *       <li>A write that fails changes nothing.
 *       <li>The text view and the typed views agree, as described above.
 *       <li>Both of the methods that read more than one element, {@link #getStringList(String)}
 *           and {@link #toMap()}, read one consistent state.
 *       <li>Every method calls {@link ConfigKeys#requireKey(String, int)} or {@link
 *           ConfigKeys#requirePrefix(String, int)} first, with {@link #maxKeyDepth()} as the
 *           limit, as for a {@link ConfigSource}, and a {@code null} key is refused at once with a
 *           {@link NullPointerException}.
 *       <li>{@link #snapshot(String)} is fixed at the call and never shows a mix of two writes;
 *           reading one root once is one way to do it. It returns a read-only {@link
 *           ConfigSource}, never a repository, so the result cannot be written through.
 *       <li>A repository never overrides {@link #prefix()}: it is empty for a repository.
 *     </ol>
 *
 * @implNote The reference approach is an immutable nested tree behind a {@code volatile}
 *     reference, with the writers under one lock and each write replacing the tree by copy on
 *     write. Readers then take the reference once and need no lock, and the tree itself is a valid
 *     result of {@link #toMap()}. It binds no implementation.
 */
public interface ConfigRepository extends ConfigSource, Arrayable<String, Object> {

    /**
     * Tells whether a key holds anything.
     *
     * <p>The answer is {@code true} when the key holds a single value, a stored {@code null}, a
     * list, or children: after {@code set("a.b", 1)} the key {@code a} is present. It is {@code
     * false} only when nothing is stored under the key. This differs from {@link #get(String)},
     * which is empty for a stored {@code null} and for a key that has children.
     *
     * @param key the full dot-separated key; never {@code null}
     * @return {@code true} if the key holds a value, a stored {@code null}, a list or children
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@code key} has more segments than {@link #maxKeyDepth()}
     */
    boolean has(String key);

    /**
     * Stores one value under a key, replacing what was there.
     *
     * <p>The path of the key is created when it does not exist. The value is one of the accepted
     * forms listed on the type: a scalar, {@code null} (a stored {@code null}) or a list of
     * scalars. A list is copied: changing the caller's list afterwards changes nothing in the
     * repository. The write order is fixed: the value is copied once, the copy is validated, then
     * the lock is taken and a fresh unmodifiable tree is swapped in.
     *
     * <p>An index write copies the list, so it costs time in proportion to the list length. To
     * store many elements, call {@code set(key, List)}: one call for the whole list.
     *
     * <p>Setting a key that has children replaces the whole branch, whether the branch holds a map
     * or a list: after {@code a.b} is {@code 1}, {@code set("a", 2)} leaves {@code a} as the
     * single value {@code 2}. A key whose own value is a stored list is replaced the same way.
     *
     * <p>A key below a stored list is an index write. With a stored list under {@code k}, the key
     * {@code k.i} replaces the element when {@code i} is from {@code 0} to {@code size-1}, and
     * appends the value when {@code i} equals {@code size}. A larger index, a negative index, a
     * segment that is not an index, and a bad index form ({@code 01}, {@code +1}, a number too
     * long to be an index, or a digit outside ASCII) are a conflict. The value is
     * checked first as a list element, so {@code null}, a list and a map fail with code {@code
     * CONFIG_UNSUPPORTED_VALUE}, not with a conflict.
     *
     * <p>A list never holds a map, however it is written, so a key below a list index is refused
     * with code {@code CONFIG_UNSUPPORTED_VALUE} and nothing changes. That covers a key below an
     * index of a stored list ({@code s.0.a}, and {@code s.2.a} at the append position of a list
     * of size 2), and a key whose write would create a list at that index: on a missing
     * {@code redis}, the key {@code redis.0.host} is refused, because index {@code 0} on a
     * created node makes a list. The key {@code redis.1.host} on a missing {@code redis} makes a
     * map, because keys that do not start at {@code 0} make a map, and is allowed. The value
     * written at index {@code 0} of a created node is checked as a list element, so
     * {@code set("s.0", null)} on a missing {@code s} fails with {@code
     * CONFIG_UNSUPPORTED_VALUE}. Below a stored list, a segment in index form with more segments
     * after it is refused this way even past the end ({@code s.5.a}), before any index conflict;
     * a segment that is not an index ({@code s.x.a}) is a conflict.
     *
     * <p>The other conflict is a key below a key that holds a single value (after {@code a} is
     * {@code 1}, the key {@code a.b}) or below a stored {@code null}. A conflict changes nothing.
     *
     * <p>A node that a write creates is a list when its keys arrive as {@code 0}, {@code 1} to
     * {@code n-1} in write order, and is otherwise a map that keeps the write order: the keys
     * {@code 1} then {@code 0} give a map. Once {@code 0} has made a list, the next index must be
     * {@code 1}: {@code 0} then {@code 2} is a conflict.
     *
     * @param key the full dot-separated key; never {@code null}
     * @param value the value to store; {@code null} stores a {@code null}
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if {@code key}
     *     is empty or has an empty segment, with code {@code CONFIG_UNSUPPORTED_VALUE} if {@code
     *     value} is outside the accepted forms (a list element that is {@code null} reports the
     *     type {@code null}) or {@code key} lies below a list index, or with code {@code
     *     CONFIG_SET_CONFLICT} if the key lies below a single value or a stored {@code null}, or
     *     is a list index that is negative, not an index, in a bad form or larger than the size of
     *     the stored list
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@code key} has more segments than {@link #maxKeyDepth()}.
     *     A list value is refused the same way when its key already has {@link #maxKeyDepth()}
     *     segments, because its element keys would be one deeper.
     */
    void set(String key, Object value);

    /**
     * Stores many values in one call, all or nothing.
     *
     * <p>Each entry follows the rules of {@link #set(String, Object)}, and the keys are dot keys,
     * so {@code servers.0} and {@code servers.1} write the indexed children of a list. The
     * argument map is copied once and is never changed. A {@code null} value in the map stores a
     * {@code null}.
     *
     * <p>The entries are applied in the iteration order of the given map, with no sort: the order
     * of the keys decides which nodes become lists and the write order of the stored maps, as
     * described for {@link #set(String, Object)}. A map that gives its keys in order, such as one
     * that keeps insertion order, makes a list from the keys {@code key.0} to {@code key.n-1}.
     * A map without a defined order, such as a hash map, gives no defined order or shape.
     * {@code setAll} is the same as calling {@code set} for each entry in that order, all or
     * nothing: if one entry fails, the repository is unchanged. So {@code setAll} with {@code
     * w.0} then {@code w.2} fails with {@code CONFIG_SET_CONFLICT} ({@code w.0} makes a list and
     * {@code w.2} is past its end), and {@code w.1} then {@code w.0} makes a map in the order 1,
     * 0. It gives no cheaper way to build a list: to store a whole list in one call, use {@code
     * set(key, List)}.
     *
     * <p>The checks run in three fixed phases, and nothing is applied unless all of them pass:
     * first every entry's key and value (a malformed or too deep key, an unsupported value), then
     * the clashes inside the map, then the entries in order against the stored state and the
     * earlier entries (a conflict, or a key below a list index). When several entries
     * fail in one phase, which one is reported is not specified. One swap then applies the whole
     * map, so a concurrent read sees none of the entries or all of them.
     *
     * @param values the keys and their values; never {@code null}, with no {@code null} key
     * @throws NullPointerException if {@code values} is {@code null} or holds a {@code null} key
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if a key is
     *     empty or has an empty segment, with code {@code CONFIG_UNSUPPORTED_VALUE} if a value is
     *     outside the accepted forms or a key lies below a list index, with code {@code
     *     CONFIG_KEYS_CLASH} if two keys of the map
     *     lie on one path ({@code a} and {@code a.b}), or with code {@code CONFIG_SET_CONFLICT} if
     *     an entry conflicts with the stored state as described for {@link #set(String, Object)},
     *     including a list index write that is larger than the stored size or past the end of a
     *     list that an earlier entry made
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if a key has more segments than {@link #maxKeyDepth()}.
     *     A list value is refused the same way when its key already has {@link #maxKeyDepth()}
     *     segments; the first phase checks the depth of every entry, so nothing is applied.
     */
    void setAll(Map<String, ?> values);

    /**
     * Puts a value first in the list under a key.
     *
     * <p>A list is whatever reads as a list: a stored list, or a map whose keys are exactly {@code
     * 0} to {@code n-1} in any order, read by index. The result is always stored as a list. Any
     * other map is not a list. When the key is missing, a new list holding only the value is
     * stored. The stored list is replaced and never edited in place, so a list returned earlier
     * by {@link #toMap()} does not change. The value is one scalar of the accepted forms;
     * {@code null} and a list are not accepted here.
     *
     * <p>The list is copied, so the call costs time in proportion to the list length. To store a
     * whole list, call {@link #set(String, Object)} with a list: one call.
     *
     * <p>A key below a list index is refused with code {@code CONFIG_UNSUPPORTED_VALUE} and
     * nothing changes, as described for {@link #set(String, Object)}. So is a key that is an
     * index of a stored list ({@code servers.2}): the new list would be an element, and a list
     * holds no list. {@code prepend} and {@code push} never write by index.
     *
     * @param key the full dot-separated key of the list; never {@code null}
     * @param value the scalar to put first; never {@code null}
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if {@code key}
     *     is empty or has an empty segment, with code {@code CONFIG_UNSUPPORTED_VALUE} if {@code
     *     value} is {@code null}, a list or otherwise outside the accepted scalars, with code
     *     {@code CONFIG_NOT_A_LIST} if the key holds a stored {@code null}, a single value or a
     *     map whose keys are not exactly the indexes {@code 0} to {@code n-1}, or with code {@code
     *     CONFIG_SET_CONFLICT} if a single value or a stored {@code null} above the key blocks its
     *     path
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@code key} has more segments than {@link #maxKeyDepth()}
     */
    void prepend(String key, Object value);

    /**
     * Puts a value last in the list under a key.
     *
     * <p>The rules are those of {@link #prepend(String, Object)}, with the value at the end of the
     * list. Concurrent pushes to one key are applied one after the other and none is lost.
     *
     * <p>Like {@code prepend}, it copies the list, so it costs time in proportion to the list
     * length. To store a whole list, call {@link #set(String, Object)} with a list: one call.
     *
     * @param key the full dot-separated key of the list; never {@code null}
     * @param value the scalar to put last; never {@code null}
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MALFORMED} if {@code key}
     *     is empty or has an empty segment, with code {@code CONFIG_UNSUPPORTED_VALUE} if {@code
     *     value} is {@code null}, a list or otherwise outside the accepted scalars, with code
     *     {@code CONFIG_NOT_A_LIST} if the key holds a stored {@code null}, a single value or a
     *     map whose keys are not exactly the indexes {@code 0} to {@code n-1}, or with code {@code
     *     CONFIG_SET_CONFLICT} if a single value or a stored {@code null}
     *     above the key blocks its path
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@code key} has more segments than {@link #maxKeyDepth()}
     */
    void push(String key, Object value);

    /**
     * Returns the values of the indexed children of a key, in index order, read once.
     *
     * <p>The result and the errors are those of {@link ConfigSource#getStringList(String)}. It is
     * declared again without a default because the default of the source reads the key several
     * times, and in a repository that changes, two of those reads could see two states.
     *
     * @implSpec An implementation reads the state once and builds the whole list from it, so the
     *     list is never a mix of two writes.
     * @param key the full dot-separated key of the list; never {@code null}
     * @return the element texts exactly as stored, in numeric index order, in an unmodifiable
     *     list; empty when the key has no value and no children
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_NOT_A_LIST} if the key holds a
     *     single value or its children are not exactly the indexes {@code 0} to {@code n-1} with a
     *     text each, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or has an
     *     empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@code key} has more segments than {@link #maxKeyDepth()}
     */
    @Override
    List<String> getStringList(String key);

    /**
     * Returns the stored content as a nested, unmodifiable copy.
     *
     * <p>The keys are the first segments, and a branch is a nested unmodifiable {@link Map} of the
     * same shape. A stored list is an unmodifiable {@link List}, and so is a node whose keys were
     * written as {@code 0} to {@code n-1} in that order; a map with index keys in another order
     * stays a map, and both read the same through the text view and {@link
     * #getStringList(String)}. A scalar is returned as
     * stored: a {@link String}, an {@link Integer}, a {@link Long}, a {@link Double}, a {@link
     * Boolean}, an enum constant or a {@link java.time.Duration}. A stored {@code null} is present
     * with the value {@code null}.
     *
     * <p>The keys of every map are iterated in write order. An input without a defined order, such
     * as a hash map, gives no defined order in the result. The result is never {@code null} and
     * has no {@code null} key. Each call returns one consistent read, and a later write never
     * changes a map already returned; a sequence of calls is not atomic, so two calls may see two
     * states.
     * Callers must not modify the result, and any attempt to do so fails.
     *
     * @implSpec An implementation builds the result so that a {@code null} value is kept and every
     *     map iterates in write order. It may return its immutable internal tree when that tree is
     *     never changed after a write, because that is already a valid result.
     * @return the nested copy of the stored content; never {@code null}, empty for an empty
     *     repository
     */
    @Override
    Map<String, Object> toMap();
}

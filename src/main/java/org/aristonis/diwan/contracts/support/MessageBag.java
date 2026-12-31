// --- about start ---
// desc: Contract for a mutable, ordered bag of text messages grouped under flat string keys.
// outline: MessageBag, add, merge, has, first, get, matching, all, forget, count
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;

/**
 * A mutable bag of text messages grouped under flat string keys, such as validation errors by
 * field name.
 *
 * <p>{@link #toMap()} is inherited from {@link Arrayable}: it returns every key with its message
 * list, as an unmodifiable copy. {@code MessageBag} does not extend {@link MessageProvider} on
 * purpose: a bag holds messages, a provider hands one out, and a type that is both says so
 * itself. Display formats are not part of this contract.
 *
 * <p>Keys and messages are stored as given and are not sanitized: a key may hold user text or a
 * newline. A key is raw input, so the caller encodes it before logging and escapes either before
 * displaying it.
 *
 * <p>Implementers should check their type against {@code MessageBagContract} in
 * diwan-contracts-testing: {@code new MessageBagContract(MyBag::new).verifyAll()}.
 *
 * <p>Thread safety: not thread-safe. The caller synchronizes access or uses one bag per thread.
 *
 * @implSpec
 * <ol>
 *   <li>A key is a flat literal string; dots mean nothing. A {@code null} key, message,
 *       collection or map is a {@link NullPointerException}. An empty key is a key like any
 *       other.</li>
 *   <li>A key never holds an empty list and a message is never empty. {@link #add} of
 *       {@code ""} throws {@link DiwanContractsMessageEmptyException} (code
 *       {@code MESSAGE_EMPTY}) and leaves the bag unchanged, so {@code has}, {@code first},
 *       {@code count} and {@code keys} always agree.</li>
 *   <li>{@link #add} stores the message at the end of the key's list unless
 *       {@link String#equals(Object)} finds it already there. The test is case-sensitive and per
 *       key: the same text under another key is stored. It returns this bag.</li>
 *   <li>{@link #merge(MessageProvider)} and {@link #merge(Map)} add each message in map order and
 *       list order exactly as {@code add} does: duplicates are skipped, so merging twice changes
 *       nothing. An empty message anywhere throws {@code MESSAGE_EMPTY} before anything is added
 *       (atomic). An empty list under a key creates no key. Later changes to the argument never
 *       reach the bag.</li>
 *   <li>{@link #has(String)} is true when the key holds a message. {@link #has(Collection)} is
 *       true when every key does; an empty collection gives true. {@link #first()} is the first
 *       message of the first key and {@link #first(String)} the first message of that key; both
 *       are empty when there is none, and never {@code ""}.</li>
 *   <li>{@link #get(String)} reads that exact key only, never a pattern, and gives an empty list
 *       when there is none. {@link #matching(String)}: only {@code *} is a wildcard, matching
 *       any text including dots and the empty text; the whole key must match; matching is
 *       case-sensitive; every other character is literal and a pattern is never turned into a
 *       regular expression. A key equal to the pattern text gets no special treatment: a
 *       {@code *} inside a key matches like any text, so use {@link #get(String)} to read one
 *       key. No match gives an empty map. The cost is bounded by key length times pattern
 *       length per key: each literal segment is searched greedily in order, without
 *       backtracking, so many stars cannot blow up.</li>
 *   <li>Order: {@link #keys()}, {@link #all()}, {@link #toMap()} and {@link #matching(String)}
 *       follow the first-insertion order of keys, then the insertion order of messages inside a
 *       key. {@link #forget(String)} removes the key and its messages (no effect when absent) and
 *       returns this bag; a key added again goes last. {@code all()} lists every message, key by
 *       key. {@link #count()} is the total number of messages, not keys; {@link #isEmpty()} is
 *       {@code count() == 0}; {@link #isNotEmpty()} is its negation.</li>
 *   <li>Every collection returned is an unmodifiable copy, including the lists inside
 *       {@code matching} and {@code toMap}, and it does not follow later changes of the bag.</li>
 *   <li>{@code toString()} prints neither messages nor keys; at most the type name and
 *       counts.</li>
 *   <li>An implementation is mutable and not thread-safe. An implementation that also implements
 *       {@link Map} or {@link List} is the author's problem.</li>
 * </ol>
 */
public interface MessageBag extends Arrayable<String, List<String>> {

    /**
     * Returns the keys that hold at least one message.
     *
     * <p>The set is an unmodifiable copy in first-insertion order of keys.
     *
     * @return the keys in first-insertion order, never null
     */
    Set<String> keys();

    /**
     * Adds a message under a key unless the key already holds the same text.
     *
     * <p>The message goes at the end of the key's list. The comparison is
     * {@link String#equals(Object)} and per key.
     *
     * @param key the key, which may be empty
     * @param message the message text, not empty
     * @return this bag
     * @throws NullPointerException if the key or the message is null
     * @throws DiwanContractsMessageEmptyException if the message is empty; the bag is unchanged
     */
    MessageBag add(String key, String message);

    /**
     * Adds every message of a provider's bag, as {@link #add} does for each.
     *
     * <p>The messages are read once; later changes to the provider's bag never reach this bag.
     * The merge is atomic: when a message is empty nothing is added.
     *
     * @param provider the provider whose bag is read
     * @return this bag
     * @throws NullPointerException if the provider, its bag, a key or a message is null
     * @throws DiwanContractsMessageEmptyException if a message is empty; the bag is unchanged
     */
    MessageBag merge(MessageProvider provider);

    /**
     * Adds every message of a map, as {@link #add} does for each.
     *
     * <p>Messages are added in map order, then list order. An empty list creates no key. The
     * merge is atomic: when a message is empty nothing is added.
     *
     * @param messages the messages by key
     * @return this bag
     * @throws NullPointerException if the map, a key, a list or a message is null
     * @throws DiwanContractsMessageEmptyException if a message is empty; the bag is unchanged
     */
    MessageBag merge(Map<String, List<String>> messages);

    /**
     * Tells whether a key holds a message.
     *
     * @param key the exact key
     * @return {@code true} when the key holds at least one message
     * @throws NullPointerException if the key is null
     */
    boolean has(String key);

    /**
     * Tells whether every given key holds a message.
     *
     * @param keys the exact keys; an empty collection gives {@code true}
     * @return {@code true} when every key holds at least one message
     * @throws NullPointerException if the collection or a key is null
     */
    boolean has(Collection<String> keys);

    /**
     * Returns the first message of the first key.
     *
     * @return the message, or an empty optional when the bag is empty; never {@code ""}
     */
    Optional<String> first();

    /**
     * Returns the first message of a key.
     *
     * @param key the exact key
     * @return the message, or an empty optional when the key holds none; never {@code ""}
     * @throws NullPointerException if the key is null
     */
    Optional<String> first(String key);

    /**
     * Returns the messages of one exact key.
     *
     * <p>The key is never read as a pattern; use {@link #matching(String)} for that.
     *
     * @param key the exact key
     * @return an unmodifiable copy of the messages in insertion order, empty when there are none
     * @throws NullPointerException if the key is null
     */
    List<String> get(String key);

    /**
     * Returns the messages of every key that matches a pattern.
     *
     * <p>Only {@code *} is a wildcard; see the class rules for the exact matching and cost.
     *
     * @param pattern the key pattern, where {@code *} stands for any text
     * @return an unmodifiable copy of the matching keys with unmodifiable message lists, in
     *     first-insertion order; empty when nothing matches
     * @throws NullPointerException if the pattern is null
     */
    Map<String, List<String>> matching(String pattern);

    /**
     * Returns every message, key by key.
     *
     * @return an unmodifiable copy of all messages, never null
     */
    List<String> all();

    /**
     * Removes a key and its messages.
     *
     * <p>Nothing happens when the key is absent. A key added again goes last.
     *
     * @param key the exact key
     * @return this bag
     * @throws NullPointerException if the key is null
     */
    MessageBag forget(String key);

    /**
     * Returns the total number of messages.
     *
     * @return the number of messages over all keys, not the number of keys
     */
    int count();

    /**
     * Tells whether the bag holds no message.
     *
     * @return {@code true} when {@link #count()} is zero
     */
    boolean isEmpty();

    /**
     * Tells whether the bag holds at least one message.
     *
     * @return {@code true} when {@link #count()} is above zero
     */
    boolean isNotEmpty();
}

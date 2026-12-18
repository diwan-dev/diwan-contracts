// --- about start ---
// desc: A read-only source of configuration values addressed by dot-separated keys, narrowed to
// a branch with snapshot.
// outline: DEFAULT_MAX_KEY_DEPTH, maxKeyDepth, get, keys, prefix, snapshot, require,
// get(String, Class), getString, getInt, getLong, getDouble, getBoolean, getEnum, getDuration,
// getStringList
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;

/**
 * A read-only source of configuration values addressed by dot-separated keys.
 *
 * <p>Keys look like {@code database.connections.main.host}. The dot is the only separator and a
 * segment never contains one. A key with dots is always walked as segments, one lookup per
 * segment, and is never taken as a flat literal key; an empty segment is rejected. This is a
 * deliberate rule of this contract, and {@link ConfigKeys} holds the checks. A key or prefix has at
 * most {@link #maxKeyDepth()} segments, counted with the prefix of the source, {@value
 * #DEFAULT_MAX_KEY_DEPTH} unless an implementation overrides it; a deeper one fails with code
 * {@code CONFIG_KEY_TOO_DEEP}.
 *
 * <p>Each call reads one consistent state of the source. Two calls in a row may see different
 * states only when the implementation can change, which a built source never does.
 *
 * <p>A source can be narrowed to one branch with {@link #snapshot(String)}. The result is a
 * source whose keys are relative to a {@link #prefix()}, the dot-separated path of the branch.
 *
 * @implSpec An implementation writes the three abstract methods, {@link #get(String)}, {@link
 *     #keys(String)} and {@link #snapshot(String)}, and nothing else. It follows these rules:
 *     <ol>
 *       <li>No method returns {@code null}: a missing value is an empty result and no children is
 *           an empty set. A {@code null} key or prefix is refused at once with a {@link
 *           NullPointerException}.
 *       <li>Every abstract method checks its argument first, with {@link #maxKeyDepth()} as the
 *           limit: {@link ConfigKeys#requireKey(String, int)} on {@code ConfigKeys.join(prefix(),
 *           key)}, or {@link ConfigKeys#requirePrefix(String, int)} on {@code
 *           ConfigKeys.joinPrefix(prefix(), prefix)}. A malformed or too deep key is one error
 *           everywhere, and a key is counted with the prefix of the source.
 *       <li>The instance is safe for concurrent reads without locking by the caller, and a built
 *           source never changes under a reader.
 *       <li>{@code toString} never contains a configuration value: the type name and at most key
 *           names or counts.
 *       <li>The dot is the only separator, a segment never contains a dot, and a key with dots is
 *           always walked as segments and never taken as a flat literal.
 *       <li>A stored {@code null} reads as empty everywhere.
 *       <li>Typed views derive from the text view: every typed read is built on {@link
 *           #get(String)}.
 *       <li>The accepted value forms may grow in a later release. A form rejected today may be
 *           accepted later, never the other way round.
 *       <li>The result of {@link #snapshot(String)} follows the rules of that method, and its
 *           {@link #prefix()} is the full path of its branch.
 *       <li>A source that wraps a store that can change delegates {@link #getStringList(String)} to
 *           that store or reads one consistent state of it, because the default reads the source
 *           several times. The result of {@link #snapshot(String)} is fixed, so it reads its
 *           own fixed state and never the changing store.
 *     </ol>
 */
public interface ConfigSource {

    /**
     * The default limit of key segments, {@value #DEFAULT_MAX_KEY_DEPTH}.
     *
     * <p>{@link #maxKeyDepth()} returns this value unless an implementation overrides it, so read
     * the method, not the constant, for the limit in force.
     *
     * <p>This is a compile-time constant copied into the class files of its callers, so
     * changing it is a BREAKING change.
     */
    int DEFAULT_MAX_KEY_DEPTH = 32;

    /**
     * Returns the most dot segments a key or a prefix may have in this source.
     *
     * <p>The limit counts the {@link #prefix()} of this source plus the key. A key or prefix with
     * more segments is refused with code {@code CONFIG_KEY_TOO_DEEP}. A list element key such as
     * {@code key.0} counts its index as a segment, so a list sits only where its element keys fit.
     * An implementation may override the value from its own configuration and checks it once,
     * where that configuration is read.
     *
     * @implSpec The value is from 3 to 1024. The default returns {@link #DEFAULT_MAX_KEY_DEPTH}.
     * @return the limit of segments, from 3 to 1024; never throws
     */
    default int maxKeyDepth() {
        return DEFAULT_MAX_KEY_DEPTH;
    }

    /**
     * Returns the text stored under a key.
     *
     * <p>A key with no value, and a key whose stored value is {@code null}, gives an empty result,
     * never {@code null} and never an error. An empty string is a value, so it is returned as
     * {@code Optional.of("")}. A key that has only children and no value of its own is empty, and
     * {@link #keys(String)} still lists those children.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the text exactly as stored, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    Optional<String> get(String key);

    /**
     * Lists the names one level below a prefix.
     *
     * <p>Each name is one segment, without the prefix. For the keys {@code a.b.x}, {@code a.b.y.z}
     * and {@code a.c}, the prefix {@code a} gives {@code b} and {@code c}, the prefix {@code a.b}
     * gives {@code x} and {@code y}, and the empty prefix gives {@code a}. The iteration order is
     * the natural {@link String} order, which compares UTF-16 code units, so {@code "10"} comes
     * before {@code "2"}. A list key shows {@code "0"} to {@code "n-1"} in that string order. A
     * prefix with nothing under it gives an empty set.
     *
     * <p>A source built from flat keys keeps both the value of a key and the keys below it: with
     * {@code a} = {@code x} and {@code a.b} = {@code y}, {@code get("a")} returns {@code x} and
     * {@code keys("a")} lists {@code b}. A repository refuses that shape: {@code setAll} reports
     * {@code CONFIG_KEYS_CLASH}.
     *
     * @implSpec An implementation returns {@code Collections.unmodifiableSet(new TreeSet<>(names))}
     *     or an equivalent set.
     *
     * @param prefix the dot-separated prefix, relative to {@link #prefix()}; the empty prefix names
     *     the top level of this source; never {@code null}
     * @return the child names in natural string order, in an unmodifiable set
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code prefix} is not empty and has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code prefix} has more segments than {@link
     *     #maxKeyDepth()}
     */
    Set<String> keys(String prefix);

    /**
     * Returns the dot-separated path of the branch this source reads, from the root source.
     *
     * <p>The root source has the empty prefix. The result of {@link #snapshot(String)} has the
     * prefix of its parent joined with the prefix asked for. Keys passed to this source are
     * relative to it, and an error names the full key, which is this prefix, a dot and the key.
     *
     * @implSpec The default returns the empty string. An implementation that returns a branch from
     *     {@link #snapshot(String)} overrides it.
     * @return the path of the branch, empty for a root source; never {@code null}
     */
    default String prefix() {
        return "";
    }

    /**
     * Returns a read-only source over one branch, with its values fixed at this call.
     *
     * <p>The keys of the result are relative to {@code prefix}: {@code snapshot(p).get(k)} acts
     * like {@code get(p + "." + k)} on this source, and the same for every other read, errors
     * included. An error names the full key, and the result reports the full path of the branch
     * from {@link #prefix()}. The empty prefix gives the whole source, with the {@link #prefix()}
     * of this source. {@link #maxKeyDepth()} is the same as that of this source, and the depth of
     * a key counts the prefix plus the key. A prefix at the limit is valid, and every key below it
     * is too deep.
     *
     * <p>A prefix that is {@code null} fails with a {@link NullPointerException}. A malformed or
     * too deep prefix fails like the prefix of {@link #keys(String)}. A prefix that is missing,
     * holds only a value or holds a stored {@code null} gives an empty source: the value of the
     * prefix itself stays readable on this source, and a list gives the children {@code 0} to
     * {@code n-1}. No new error code exists for this method.
     *
     * <p>The values are fixed at the call: a later change of this source never shows in the
     * result. The result is immutable or holds a private copy; a source built fixed may return a
     * view of itself. A source over several changing stores fixes each store at its own moment.
     * The return type is always {@link ConfigSource}, never a narrower type.
     *
     * @apiNote Take a snapshot where its values are used. To see later changes, take a new
     *     one.
     * @param prefix the dot-separated prefix of the branch, relative to {@link #prefix()}; the
     *     empty prefix names the whole source; never {@code null}
     * @return a read-only source over the branch with its values fixed at the call; never {@code
     *     null}
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code prefix} is not empty and has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code prefix} has more segments than {@link
     *     #maxKeyDepth()}
     */
    ConfigSource snapshot(String prefix);

    /**
     * Returns the text stored under a key and fails when there is none.
     *
     * <p>A missing key and a stored {@code null} both fail. An empty string is a value, so it is
     * returned without error. The message and the context of the error name the full key, which is
     * the prefix of the source plus the key, and never a value. A key that has only children, or a
     * list, has no text and fails with {@code CONFIG_KEY_MISSING} too, although {@code
     * ConfigRepository.has(String)} is {@code true} for it.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the text exactly as stored, never {@code null}
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_KEY_MISSING} if the key has no
     *     value, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or has an empty
     *     segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default String require(String key) {
        String fullKey = ConfigKeys.join(prefix(), key);
        return get(key).orElseThrow(() -> new DiwanContractsConfigKeyMissingException(fullKey));
    }

    /**
     * Returns the value stored under a key, converted to a supported class.
     *
     * <p>The supported classes are {@link String}, {@code int}, {@code long}, {@code double},
     * {@code boolean} (each also as its boxed class), {@link Duration} and any enum type. A class
     * outside that set, such as {@link java.util.List}, is refused before the key is read. A key
     * with no value and a stored {@code null} give an empty result. A text that cannot be converted
     * fails with an error that names the full key and the type and never the text.
     *
     * @apiNote Prefer the named reads such as {@link #getInt(String)}. From Kotlin, call {@code
     *     getInt} rather than passing {@code Int::class.java}.
     * @implSpec This is the only place a text becomes a typed value: every named read calls it. An
     *     override keeps every rule of the named reads, and the shared test kit checks the final
     *     behaviour. An implementation that stores native values needs no override.
     * @param <T> the asked type
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @param type the class to convert to; never {@code null}
     * @return the converted value, or empty when the key has no value
     * @throws NullPointerException if {@code key} or {@code type} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_UNSUPPORTED_TYPE} if {@code
     *     type} is not supported, with code {@code CONFIG_ENUM_AMBIGUOUS} if an enum type has two
     *     constants whose names differ only by ASCII letter case, with code {@code
     *     CONFIG_KEY_MALFORMED} if {@code key} is empty or has an empty segment, or with code
     *     {@code CONFIG_VALUE_INVALID} if the stored text cannot be converted
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default <T> Optional<T> get(String key, Class<T> type) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(type, "type");
        ConfigConversions.Target target = ConfigConversions.targetOf(type);
        String fullKey = ConfigKeys.join(prefix(), key);
        ConfigKeys.requireKey(fullKey, maxKeyDepth());
        Optional<String> text = get(key);
        if (!text.isPresent()) {
            return Optional.empty();
        }
        return Optional.of(ConfigConversions.convert(fullKey, type, target, text.get()));
    }

    /**
     * Returns the text stored under a key.
     *
     * <p>This is {@link #get(String)} under a name that matches the other named reads. Any text is
     * accepted, including the empty string.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the text exactly as stored, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code CONFIG_KEY_MALFORMED} if
     *     {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<String> getString(String key) {
        return get(key, String.class);
    }

    /**
     * Returns the value stored under a key as an {@code int}.
     *
     * <p>The text must match an optional minus sign and ASCII digits only, so {@code 007} reads
     * {@code 7}. A plus sign, spaces, other scripts' digits, a hex form, a type suffix, a decimal
     * point and a text outside the {@code int} range are rejected. The accepted forms may grow in a
     * later release; a form rejected today may be accepted later, never the other way round.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the value, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text is
     *     not an {@code int}, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or
     *     has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<Integer> getInt(String key) {
        return get(key, int.class);
    }

    /**
     * Returns the value stored under a key as a {@code long}.
     *
     * <p>The text follows the same ASCII grammar as {@link #getInt(String)}, with the {@code long}
     * range, so {@code 007} reads {@code 7}. The accepted forms may grow in a later release.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the value, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text is
     *     not a {@code long}, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or
     *     has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<Long> getLong(String key) {
        return get(key, long.class);
    }

    /**
     * Returns the value stored under a key as a {@code double}.
     *
     * <p>The text must match an optional minus sign, ASCII digits, an optional fraction after a dot
     * and an optional exponent. A plus sign, spaces, a hex form, a type suffix, {@code NaN},
     * {@code Infinity}, a text that overflows to infinity and a text whose non-zero value
     * underflows to zero are rejected. The accepted forms may grow in a later release.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the value, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text is
     *     not a finite {@code double}, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is
     *     empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<Double> getDouble(String key) {
        return get(key, double.class);
    }

    /**
     * Returns the value stored under a key as a {@code boolean}.
     *
     * <p>The text must be {@code true} or {@code false}, in any ASCII letter case. Other words such
     * as {@code yes}, {@code 1} and {@code on} are rejected. The accepted forms may grow in a later
     * release.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the value, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text is
     *     not a boolean, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or has
     *     an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<Boolean> getBoolean(String key) {
        return get(key, boolean.class);
    }

    /**
     * Returns the value stored under a key as a constant of an enum type.
     *
     * <p>The text must equal a constant name, compared without regard to ASCII letter case. An enum
     * type with two constants whose names differ only by ASCII letter case is refused.
     *
     * @param <E> the enum type
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @param type the enum class; never {@code null}
     * @return the constant, or empty when the key has no value
     * @throws NullPointerException if {@code key} or {@code type} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text
     *     names no constant, with code {@code CONFIG_ENUM_AMBIGUOUS} if {@code type} has two
     *     constants whose names differ only by ASCII letter case, or with code {@code
     *     CONFIG_KEY_MALFORMED} if {@code key} is empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default <E extends Enum<E>> Optional<E> getEnum(String key, Class<E> type) {
        return get(key, type);
    }

    /**
     * Returns the value stored under a key as a {@link Duration}.
     *
     * <p>The text must be an ISO-8601 duration in capital letters without a sign, such as {@code
     * PT5S} or {@code P1DT2H}, with a dot for a decimal fraction. A short form such as {@code
     * 5s}, a comma list, a lower-case form and a negative duration are rejected. The accepted forms
     * may grow in a later release.
     *
     * @param key the dot-separated key, relative to {@link #prefix()}; never {@code null}
     * @return the value, or empty when the key has no value
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if the text is
     *     not an accepted duration, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is
     *     empty or has an empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default Optional<Duration> getDuration(String key) {
        return get(key, Duration.class);
    }

    /**
     * Returns the values of the indexed children of a key, in index order.
     *
     * <p>A list is stored as the children {@code key.0}, {@code key.1} up to {@code key.n-1}, with
     * no gap, each index written in canonical form. The values come in numeric index order, so the
     * child {@code key.10} comes after {@code key.2}. The text of each child is one element: it is
     * never split on commas, so {@code a,b} is one element. A key with neither a value nor
     * children gives an empty list, and so does a key whose stored value is {@code null}. The
     * result is never {@code null}, and it is unmodifiable.
     *
     * <p>A key that holds a single value is not a list and is never read as an empty list or split
     * into parts. A gap, an index with a leading zero such as {@code 01}, a negative index, a
     * name that is not an index beside the indexed children, and a child that has no text (a
     * branch or a stored {@code null}) all fail the same way.
     *
     * @implSpec This default makes one call to {@link #get(String)} for the key, one to
     *     {@link #keys(String)} and one to {@link #get(String)} per element, that is n + 1 reads
     *     for n elements. It is correct only for a source that does not change between those
     *     calls. A source that can change overrides it and reads one consistent state; {@code
     *     ConfigRepository} does so. A source that wraps a changing store delegates this method to
     *     that store or reads one consistent state of it.
     *
     * @param key the dot-separated key of the list, relative to {@link #prefix()}; never {@code
     *     null}
     * @return the element texts exactly as stored, in numeric index order, in an unmodifiable
     *     list; empty when the key has no value and no children
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_NOT_A_LIST} if the key holds a
     *     single value or its children are not exactly the indexes {@code 0} to {@code n-1} with a
     *     text each, or with code {@code CONFIG_KEY_MALFORMED} if {@code key} is empty or has an
     *     empty segment
     * @throws DiwanContractsConfigKeyTooDeepException with code {@code CONFIG_KEY_TOO_DEEP}
     *     if {@link #prefix()} plus {@code key} has more segments than {@link
     *     #maxKeyDepth()}
     */
    default List<String> getStringList(String key) {
        String fullKey = ConfigKeys.join(prefix(), key);
        ConfigKeys.requireKey(fullKey, maxKeyDepth());
        if (get(key).isPresent()) {
            throw new DiwanContractsConfigNotAListException(fullKey);
        }
        Set<String> names = keys(key);
        if (names.isEmpty()) {
            return Collections.emptyList();
        }
        OptionalInt size = ConfigKeys.listSize(names);
        if (!size.isPresent()) {
            throw new DiwanContractsConfigNotAListException(fullKey);
        }
        List<String> elements = new ArrayList<>(size.getAsInt());
        for (int index = 0; index < size.getAsInt(); index++) {
            // A child without text is a branch or a stored null: both leave a hole in the list.
            elements.add(get(key + "." + index)
                    .orElseThrow(() -> new DiwanContractsConfigNotAListException(fullKey)));
        }
        return Collections.unmodifiableList(elements);
    }
}

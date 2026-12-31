// --- about start ---
// desc: Contract for a JSON writer that any package accepts per call, with its value model.
// outline: DEFAULT_MAX_DEPTH, encode, encodePretty, maxDepth
// --- about end ---
package org.aristonis.diwan.contracts.support;

import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonInvalidTextException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonKeyNotStringException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;

/**
 * Writes a value as JSON text. This is the extension point for JSON in Diwan.
 *
 * <p>A library or an application implements this interface once, with the JSON library it
 * already uses, and passes the instance to the Diwan code that needs JSON. The caller passes the
 * encoder on each call. There is no registration, no reflection and no discovery: nothing finds
 * an encoder on its own.
 *
 * <p>Rules every implementation follows:
 *
 * <ul>
 *   <li>The only state of an instance is a per-thread depth count, removed when the outermost
 *       call ends. One instance may be shared across threads, and a call stores nothing that
 *       changes the output of a later call.
 *   <li>Neither method returns {@code null}. A value that cannot be written ends in a {@link
 *       DiwanContractsJsonEncodingException}.
 *   <li>The result is text, meaning a sequence of characters; it has no byte form and no
 *       character set.
 * </ul>
 *
 * <p>The value model is closed. An encoder writes exactly these values:
 *
 * <ul>
 *   <li>{@code null}, written as the JSON literal {@code null}.
 *   <li>{@link String}, written as a JSON string.
 *   <li>{@link Boolean}, written as {@code true} or {@code false}.
 *   <li>{@link Byte}, {@link Short}, {@link Integer}, {@link Long} and {@link
 *       java.math.BigInteger}, written as JSON integers.
 *   <li>{@link java.math.BigDecimal}, {@link Float} and {@link Double}, written as JSON
 *       numbers. A {@code Float} is written as the decimal of {@link Float#toString(float)}
 *       and is never widened to a {@code Double} first.
 *   <li>{@link java.util.Map} with {@link String} keys, written as a JSON object in the
 *       iteration order of the map.
 *   <li>{@link java.util.List}, written as a JSON array in list order.
 *   <li>{@link Jsonable}, written as the text of {@link Jsonable#toJson()}.
 *   <li>{@link Arrayable}, written from {@link Arrayable#toMap()} as a JSON object.
 * </ul>
 *
 * <p>A value of any other type ends in {@link DiwanContractsJsonUnsupportedTypeException}, with
 * the code {@code JSON_UNSUPPORTED_TYPE}.
 *
 * <p>Precedence: a value that is {@link Jsonable} is written first. The encoder calls {@code
 * value.toJson(this)} for it, so its own rules reach every nested level. The text is placed as it
 * is and is not parsed again, so the encoder does not check or reformat it. A {@code Jsonable}
 * text is trusted code output: it is never validated, and an implementer escapes strings or uses
 * a writer, and never glues raw user text into it. The text is not HTML-safe. The type order is
 * fixed: {@link Jsonable} through {@code toJson(this)}, then {@link Arrayable} through {@code
 * toMap()}, then {@link java.util.Map}, then {@link java.util.List}, then {@code null}, {@link
 * String}, {@link Boolean} and the numbers. The same order holds for a value at the top level and
 * for a value inside a {@code Map} or a {@code List}.
 *
 * <p>Text rules: strings and keys are text, not bytes. The control characters below U+0020,
 * the quote and the backslash are always escaped, in a value and in a key. A lone or reversed
 * UTF-16 surrogate in a value or in a key is never replaced; the encoder throws {@code
 * JSON_INVALID_TEXT}.
 *
 * <p>Failures: a failure the encoder detects is a {@link DiwanContractsJsonEncodingException} with
 * one of these codes, each raised as its own case class:
 *
 * <ul>
 *   <li>{@link DiwanContractsJsonUnsupportedTypeException}, {@code JSON_UNSUPPORTED_TYPE}: the
 *       value has a type outside the value model.
 *   <li>{@link DiwanContractsJsonNotFiniteException}, {@code JSON_NOT_FINITE}: a {@code Float}
 *       or {@code Double} is NaN or infinite.
 *   <li>{@link DiwanContractsJsonKeyNotStringException}, {@code JSON_KEY_NOT_STRING}: a map key
 *       is {@code null} or is not a {@link String}.
 *   <li>{@link DiwanContractsJsonTooDeepException}, {@code JSON_TOO_DEEP}: the value is nested
 *       deeper than {@link #maxDepth()} levels. The
 *       context depth is the nesting level of the first refused level, so at least {@code
 *       maxDepth() + 1}; the context limit is the value of {@code maxDepth()}.
 *   <li>{@link DiwanContractsJsonInvalidTextException}, {@code JSON_INVALID_TEXT}: a string or
 *       key holds a lone or reversed UTF-16 surrogate.
 * </ul>
 *
 * <p>Every failure the encoder detects itself is one of these five codes. An exception thrown by
 * a user {@code toJson()} or {@code toMap()} passes through unchanged. A {@code null} returned by
 * {@code toJson()} or {@code toMap()} ends in {@code JSON_UNSUPPORTED_TYPE} with the class of
 * that object. An unexpected failure inside the JSON library of an adapter ends in the shared
 * {@code UNKNOWN} code with the context key {@code causeType} set to the class name of the library
 * exception. The library exception is kept as the cause, as in every {@code DiwanException}, so
 * the message of the error holds no library text.
 *
 * <p>Depth: the limit is {@link #maxDepth()} levels, {@value #DEFAULT_MAX_DEPTH} unless an
 * implementation overrides it. An encoder counts depth per instance and
 * per thread, so a nested call made from {@code toJson()} or {@code toMap()} back into the same
 * encoder continues the same count. It restores the count in a {@code finally} block, so a
 * failed call leaves no depth behind for the next call.
 *
 * <p>Error content: an error from an encoder carries the type name at most, and never a value. An
 * adapter must not copy the message of a cause raised by its JSON library, because that message
 * may hold a value.
 *
 * <p>Thread safety: the only state of an instance is a per-thread depth count, removed when the
 * outermost call ends; one instance may be shared across threads and called from many threads at
 * once.
 *
 * @apiNote A method added to this interface later is a default method, so existing
 *     implementations keep compiling.
 */
public interface JsonEncoder {

    /**
     * The default limit of nested levels, {@value #DEFAULT_MAX_DEPTH}, counted in levels of
     * {@link java.util.Map}, {@link java.util.List} and {@link Arrayable} values.
     *
     * <p>{@link #maxDepth()} returns this value unless an implementation overrides it, so read
     * the method, not the constant, for the limit in force. A deeper value ends in {@link
     * DiwanContractsJsonTooDeepException} with the code {@code JSON_TOO_DEEP}.
     *
     * <p>This is a compile-time constant copied into the class files of its callers, so
     * changing it is a BREAKING change.
     */
    int DEFAULT_MAX_DEPTH = 512;

    /**
     * Writes a value as compact JSON text, with no insignificant white space.
     *
     * <p>The result is one complete JSON value. It is never {@code null}.
     *
     * @param value the value to write, in the value model of this interface; may be null
     * @return the value as compact JSON text; never null
     * @throws DiwanContractsJsonEncodingException if the value cannot be written as JSON, as one
     *     of its case classes
     */
    String encode(Object value);

    /**
     * Writes a value as JSON text with white space for reading.
     *
     * <p>The result parses to a value equal to the one {@link #encode(Object)} gives for the same
     * value; only the white space differs, and its exact layout is not fixed. It is never {@code
     * null}.
     *
     * @param value the value to write, in the value model of this interface; may be null
     * @return the value as indented JSON text; never null
     * @throws DiwanContractsJsonEncodingException if the value cannot be written as JSON, as one
     *     of its case classes
     */
    String encodePretty(Object value);

    /**
     * Returns the nesting limit this encoder really uses.
     *
     * <p>The default returns {@link #DEFAULT_MAX_DEPTH}. This method never throws.
     *
     * @implSpec An implementation may return another value from its own configuration key,
     *     read through {@link org.aristonis.diwan.contracts.config.ConfigSource}. The
     *     implementing package documents the key, never this contract, and reads it at
     *     construction. The value is at least 1; a bad value fails construction with kind
     *     {@code CONFIG}, with no fallback. {@code JSON_TOO_DEEP} and every document report this
     *     value, not the constant.
     * @return the nesting limit in levels, at least 1
     */
    default int maxDepth() {
        return DEFAULT_MAX_DEPTH;
    }
}

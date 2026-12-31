// --- about start ---
// desc: Contract for an object that writes itself as one JSON text.
// outline: toJson
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Objects;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonInvalidTextException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonKeyNotStringException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;

/**
 * Marks an object that can write itself as one JSON text.
 *
 * <p>Diwan libraries use it to turn any object into JSON without knowing its class. The contract
 * has one abstract method, {@link #toJson()}, with no parameter and no options, and one default
 * method, {@link #toJson(JsonEncoder)}, that lets an encoder reach every nested level.
 *
 * <p>Rules every implementation follows:
 *
 * <ul>
 *   <li>The text is exactly one complete JSON value as defined by RFC 8259, in compact form: no
 *       text before or after it, no line end, and no insignificant white space.
 *   <li>The result is never {@code null} and never partial text. When the data cannot be
 *       written, the method throws a {@link DiwanContractsJsonEncodingException} and returns
 *       nothing.
 *   <li>Repeated calls on an unchanged source that can be read again give texts that parse to
 *       equal values. An implementation whose source can be read only once says so in its own
 *       Javadoc.
 * </ul>
 *
 * <p>Rules for callers and implementers:
 *
 * <ul>
 *   <li>The text is not HTML-safe. A consumer that places it in an HTML page escapes it first.
 *   <li>The text of a {@code Jsonable} is trusted code output: an encoder places it as it is and
 *       never validates it. An implementer escapes every string or uses a JSON writer, and never
 *       glues raw user text into the result.
 *   <li>Stopping a cycle through nested {@code toJson()} calls is the implementer's job. The
 *       contract adds no cycle guard.
 *   <li>A type that is both {@code Jsonable} and {@link Arrayable} is written from
 *       {@link #toJson()}, not from {@link Arrayable#toMap()}.
 *   <li>Pretty output is not part of the contract. A class that offers it names its own method,
 *       {@code toPrettyJson()}.
 * </ul>
 *
 * <p>Thread safety: the contract sets no rule of its own; an implementation states whether
 * {@link #toJson()} may be called from several threads at once.
 *
 * @apiNote A method added to this interface later is a default method, so existing
 *     implementations keep compiling.
 */
public interface Jsonable {

    /**
     * Returns the object as one compact JSON text.
     *
     * <p>The text is a single complete RFC 8259 value with no leading or trailing text and no
     * line end. It is never {@code null}.
     *
     * @implSpec An implementation returns one complete compact JSON value, and throws {@link
     *     DiwanContractsJsonEncodingException} instead of returning {@code null} or partial text.
     * @return the object as one compact JSON value; never null
     * @throws DiwanContractsJsonEncodingException if the data cannot be written as JSON; the
     *     case classes are {@link DiwanContractsJsonUnsupportedTypeException}, {@link
     *     DiwanContractsJsonNotFiniteException}, {@link DiwanContractsJsonKeyNotStringException},
     *     {@link DiwanContractsJsonTooDeepException} and {@link
     *     DiwanContractsJsonInvalidTextException}
     */
    String toJson();

    /**
     * Returns the object as one compact JSON text, written for the given encoder.
     *
     * <p>An encoder calls {@code value.toJson(this)} for a nested value, so its own rules reach
     * every level. The default returns {@link #toJson()}. An implementation that writes nested
     * values itself passes the encoder on, calling {@code toJson(encoder)} on each nested
     * {@code Jsonable} instead of {@link #toJson()}. All the rules of {@link #toJson()} hold.
     *
     * @param encoder the encoder that is writing this object; never null
     * @return the object as one compact JSON value; never null
     * @throws NullPointerException if {@code encoder} is {@code null}
     * @throws DiwanContractsJsonEncodingException if the data cannot be written as JSON; the
     *     case classes are {@link DiwanContractsJsonUnsupportedTypeException}, {@link
     *     DiwanContractsJsonNotFiniteException}, {@link DiwanContractsJsonKeyNotStringException},
     *     {@link DiwanContractsJsonTooDeepException} and {@link
     *     DiwanContractsJsonInvalidTextException}
     */
    default String toJson(JsonEncoder encoder) {
        Objects.requireNonNull(encoder, "encoder");
        return toJson();
    }
}

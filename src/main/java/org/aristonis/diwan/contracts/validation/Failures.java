// --- about start ---
// desc: Sink a validation rule reports its failure messages to.
// outline: fail
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;

/**
 * Receives the failure messages a validation rule reports during one rule call, such as
 * {@link ValidationRule#validate} or {@link ValidationRule#validateMissing}.
 *
 * <p>A rule that finds its value invalid calls {@code fail}; a rule that never calls it has passed
 * the value. The validator supplies the instance and collects what it records.
 *
 * <p>This interface has two abstract methods, so it is deliberately not a lambda target.
 *
 * <p>Thread safety: an instance is not thread-safe and is valid only during the rule call it was
 * passed to.
 *
 * @implSpec
 *     <ol>
 *       <li>An implementation records each failure at once, in call order. The sink of a
 *           {@link TypeRule#cast} call is the exception: its failures may be recorded when the
 *           cast returns, still in call order. For a cast made on demand through
 *           {@link FieldValues} they are held and recorded under the type rule at the field's own
 *           turn, or discarded when that turn never comes. A null or an empty message still
 *           throws at the call.
 *       <li>{@link #fail(String)} records the message under the attribute the rule was called for;
 *           {@link #fail(String, String)} records it under the given path.
 *       <li>The text is used exactly as given: the validator replaces nothing in it.
 *       <li>A null argument throws {@link NullPointerException}. An empty message throws a
 *           {@code DiwanContractsMessageEmptyException} with code {@code MESSAGE_EMPTY}, the same
 *           rule as {@code MessageBag.add}, so the validator can mirror the errors in its message
 *           bag.
 *       <li>The instance is valid only during the rule call it was passed to and is not
 *           thread-safe; a rule must not keep it.
 *     </ol>
 */
public interface Failures {

    /**
     * Records a failure under the attribute the rule was called for.
     *
     * <p>The message is a finished sentence that may name the field and never contains the
     * validated value or any part of it.
     *
     * @param message the failure text, used as given; never null and never empty
     * @throws NullPointerException if {@code message} is null
     * @throws DiwanContractsMessageEmptyException if
     *     {@code message} is empty, with code {@code MESSAGE_EMPTY}
     */
    void fail(String message);

    /**
     * Records a failure under an explicit attribute path.
     *
     * <p>A rule uses this to report against a field other than its own, for example the
     * confirmation field of a password.
     *
     * @param attribute the field path the failure belongs to, with dots for nesting; never null
     * @param message the failure text, used as given; never null and never empty
     * @throws NullPointerException if {@code attribute} or {@code message} is null
     * @throws DiwanContractsMessageEmptyException if
     *     {@code message} is empty, with code {@code MESSAGE_EMPTY}
     */
    void fail(String attribute, String message);
}

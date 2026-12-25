// --- about start ---
// desc: Sink a validation rule reports its failure messages to.
// outline: fail, fail with a message key and parameters
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Map;
import java.util.Objects;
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
 *     <p>A failure may also carry a message key and parameters. The validator copies the
 *     parameters map at the {@code fail} call: it reads the map once and runs the null checks on
 *     its copy. It keeps the order and gives the copy read-only through
 *     {@link ValidationError#parameters()}. A failure reported by {@link #fail(String)} or
 *     {@link #fail(String, String)} has no key and no parameters.
 *     {@link ValidationError#ruleKey()} is the rule key as the developer wrote it, such as
 *     {@code tags.*}, when the failure is recorded under exactly the path the rule was called for.
 *     Otherwise it is the reported field, also for a child of that path, and for an {@code after}
 *     rule it is always the reported field.
 *     <p>A wrapper that hands a rule its own {@code Failures} with only the two abstract methods
 *     drops the key and the parameters.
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

    /**
     * Records a failure with a message key and parameters under the attribute the rule was called
     * for.
     *
     * <p>The application owns the text its user reads: it maps the key and the parameters to it.
     *
     * @implSpec The default implementation checks every argument, then calls
     *     {@link #fail(String)}, which drops the key and the parameters. An empty message is left
     *     to that method.
     * @param message the failure text, used as given; never null and never empty
     * @param messageKey the key of the message; never null and never empty
     * @param parameters the rule's own settings, such as a limit, never the validated value or any
     *     part of it; a rule built from input, for example inside a rule that picks rules, carries
     *     that input. Never null, with no null name or value; its order is kept
     * @throws NullPointerException if an argument, or a name or value in {@code parameters}, is
     *     null
     * @throws IllegalArgumentException if {@code messageKey} is empty
     * @throws DiwanContractsMessageEmptyException if
     *     {@code message} is empty, with code {@code MESSAGE_EMPTY}
     */
    default void fail(String message, String messageKey, Map<String, String> parameters) {
        Objects.requireNonNull(message, "message");
        requireKeyed(messageKey, parameters);
        fail(message);
    }

    /**
     * Records a failure with a message key and parameters under an explicit attribute path.
     *
     * @implSpec The default implementation checks every argument, then calls
     *     {@link #fail(String, String)}, which drops the key and the parameters. An empty message
     *     is left to that method.
     * @param attribute the field path the failure belongs to, with dots for nesting; never null
     * @param message the failure text, used as given; never null and never empty
     * @param messageKey the key of the message; never null and never empty
     * @param parameters the rule's own settings, such as a limit, never the validated value or any
     *     part of it; a rule built from input, for example inside a rule that picks rules, carries
     *     that input. Never null, with no null name or value; its order is kept
     * @throws NullPointerException if an argument, or a name or value in {@code parameters}, is
     *     null
     * @throws IllegalArgumentException if {@code messageKey} is empty
     * @throws DiwanContractsMessageEmptyException if
     *     {@code message} is empty, with code {@code MESSAGE_EMPTY}
     */
    default void fail(
            String attribute,
            String message,
            String messageKey,
            Map<String, String> parameters) {
        Objects.requireNonNull(attribute, "attribute");
        Objects.requireNonNull(message, "message");
        requireKeyed(messageKey, parameters);
        fail(attribute, message);
    }

    private static void requireKeyed(String messageKey, Map<String, String> parameters) {
        Objects.requireNonNull(messageKey, "messageKey");
        Objects.requireNonNull(parameters, "parameters");
        for (Map.Entry<String, String> parameter : parameters.entrySet()) {
            Objects.requireNonNull(parameter.getKey(), "parameter name");
            Objects.requireNonNull(parameter.getValue(), "parameter value");
        }
        if (messageKey.isEmpty()) {
            throw new IllegalArgumentException("messageKey must not be empty");
        }
    }
}

// --- about start ---
// desc: Contract for a validator that runs rules once, type rules first, and returns the result.
// outline: Validator, fails, validate, validated, failed, sometimes, after, errors
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.MessageProvider;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

/**
 * Runs a set of {@link ValidationRule} objects over input data and reports the outcome.
 *
 * <p>The validator is the same object before and after the run: rules and conditions are added
 * first, the first result call runs everything, and every later call reads the stored result.
 * Rule strings such as {@code required|max:255}, {@code extend} and replacers are not part of
 * this contract; the diwan-validation package owns them.
 *
 * <p>{@link #getMessageBag()} comes from {@link MessageProvider} and counts as a result call.
 *
 * <ol>
 *   <li>Run once. The first call of {@link #fails()}, {@link #errors()}, {@link #failed()},
 *       {@link #validated()}, {@link #validate()} or {@link #getMessageBag()} runs the rules.
 *       In each rule list its {@link TypeRule}, at most one, is called first at each path its
 *       key expands to, whatever its place in the list. A failed cast skips the other rules of
 *       that list at that path, and is recorded under the type rule's
 *       {@link ValidationRule#ruleName()}; the other rules of that list get the cast value.
 *       Apart from that every rule of a field runs, a plain rule's failure skips nothing, and a
 *       rule that stops early is a rule that wraps others. Later calls return the same result
 *       without running a rule or the {@code after} rule again.
 *   <li>{@code sometimes} and {@code after} called before the run are stored, in call order.
 *       Called once the run has started, during it, after it or after a run that ended in a
 *       throw, they throw {@link DiwanContractsValidationAlreadyRunException}, code
 *       {@code VALIDATION_ALREADY_RUN}, kind {@code USAGE}. The {@code sometimes} condition is
 *       called when {@code sometimes} is called, with an unmodifiable view of the data; when it
 *       returns true the rules for the attribute or attributes are added at the end of the run
 *       list. {@code sometimes} copies its {@code rules} list and its {@code attributes}
 *       collection at the call, so a later change by the caller never reaches the run. A
 *       {@code sometimes} condition that throws propagates from the {@code sometimes} call,
 *       nothing is stored and the validator stays usable.
 *   <li>After rules. An {@code after} rule runs once after all field rules, in registration
 *       order. It is called with attribute {@code ""} and the read-only input map as its value,
 *       and reports through {@link Failures#fail(String, String)} with the attribute it names;
 *       {@link Failures#fail(String)} records under {@code ""}. The errors it records carry its
 *       {@link ValidationRule#ruleName()}. It may also implement {@link DataAwareRule}.
 *   <li>A rule that throws. An exception or an {@link Error} thrown by a field rule or an
 *       {@code after} rule ends the run: the first result call throws that same object, and every
 *       later result call throws the same object without running anything. A
 *       {@link VirtualMachineError} ({@link StackOverflowError}, {@link OutOfMemoryError},
 *       {@link InternalError}) is the exception to this: it passes through the run unstored, and
 *       the validator must not be used after one. The
 *       validator never counts a throw as a pass; to handle a throw for one rule, wrap that rule
 *       in another rule that catches it and then reports a failure or tries again. To retry the
 *       whole run, build a new validator.
 *   <li>Run in progress. A result call made while the run is in progress, for example from
 *       inside a rule, throws {@link DiwanContractsValidationRunInProgressException}, code
 *       {@code VALIDATION_RUN_IN_PROGRESS}, kind {@code USAGE}.
 *   <li>{@link #validate()} and {@link #validated()} return the same data and fail the same way:
 *       when any rule failed they throw {@link DiwanContractsValidationFailedException}
 *       with code {@code VALIDATION_FAILED}. {@code validate()} reads as "check and get data",
 *       {@code validated()} as "I already know it passed". The returned map is an unmodifiable
 *       nested copy in rule order. It holds only the input keys that are present and have a rule
 *       of their own, plus the parent maps or lists needed to hold them. A parent key with a rule
 *       and no rule under it comes back with its whole value; when a parent and keys under it
 *       both have rules, only the ruled keys under it come back. A present key whose value is
 *       null is kept with the value null. A path whose rule list has a type rule holds the cast
 *       value (a null cast is kept), any other path its input value; when two rule lists with
 *       type rules reach the same path, the cast of the last list in run order is kept. A field
 *       missing from the input stays out of the result, even when an implicit type rule was
 *       called for it. The caller's input, the data-aware view and the data given to {@code
 *       after} rules stay the input values. It keeps the input shape: a map stays a map, and
 *       the items kept from a list stay a {@link List}, in input order and renumbered from 0, so a
 *       rule on {@code tags.1} alone gives {@code tags -> [item]}. A dotted rule key keeps its
 *       nesting, so {@code address.city} gives {@code address -> {city}}.
 *   <li>{@link #failed()} returns an unmodifiable map from attribute to an unmodifiable list of
 *       the rule objects that failed, with attributes in order of first failure. Each rule is the
 *       same object that was given, by identity; one instance used on two fields appears under
 *       both.
 *   <li>{@link #errors()} groups by field in order of first error. {@link #getMessageBag()}
 *       mirrors it with the same keys and the same order; identical texts under one field appear
 *       once.
 *   <li>Results never contain input values in text.
 * </ol>
 *
 * <p>Thread safety: not thread-safe; one thread at a time. The returned results are immutable and
 * may be shared across threads.
 */
public interface Validator extends MessageProvider {

    /**
     * Tells whether any rule failed, running the rules on the first result call.
     *
     * @return true if at least one rule reported a failure
     * @throws RuntimeException if a rule threw an exception during the run, the same object on
     *     every result call
     * @throws Error if a rule threw an error during the run, the same object on every result call;
     *     a {@link VirtualMachineError} passes through unstored, and the validator must not be used
     *     after one
     */
    boolean fails();

    /**
     * Checks the data and returns the validated part of it.
     *
     * <p>Reads as "check and get data". It returns the same map as {@link #validated()}.
     *
     * @return the validated data, with cast values for paths that have a type rule, as an
     *     unmodifiable nested copy in rule order, in the shape of the input; never null
     * @throws DiwanContractsValidationFailedException if any rule failed, with code
     *     {@code VALIDATION_FAILED}
     * @throws RuntimeException if a rule threw an exception during the run, the same object on
     *     every result call
     * @throws Error if a rule threw an error during the run, the same object on every result call;
     *     a {@link VirtualMachineError} passes through unstored, and the validator must not be used
     *     after one
     */
    Map<String, Object> validate();

    /**
     * Returns the validated part of the data, for a caller that already knows it passed.
     *
     * <p>Reads as "I already know it passed". It returns the same map as {@link #validate()}.
     *
     * @return the validated data, with cast values for paths that have a type rule, as an
     *     unmodifiable nested copy in rule order, in the shape of the input; never null
     * @throws DiwanContractsValidationFailedException if any rule failed, with code
     *     {@code VALIDATION_FAILED}
     * @throws RuntimeException if a rule threw an exception during the run, the same object on
     *     every result call
     * @throws Error if a rule threw an error during the run, the same object on every result call;
     *     a {@link VirtualMachineError} passes through unstored, and the validator must not be used
     *     after one
     */
    Map<String, Object> validated();

    /**
     * Returns the rules that failed, by attribute.
     *
     * @return an unmodifiable map from attribute, in order of first failure, to an unmodifiable
     *     list of the failed rule objects; never null
     * @throws RuntimeException if a rule threw an exception during the run, the same object on
     *     every result call
     * @throws Error if a rule threw an error during the run, the same object on every result call;
     *     a {@link VirtualMachineError} passes through unstored, and the validator must not be used
     *     after one
     */
    Map<String, List<ValidationRule>> failed();

    /**
     * Adds rules for one attribute when a condition on the data holds.
     *
     * <p>The condition is called now, not at the run. The list of rules is copied at the call.
     *
     * @param attribute the attribute the rules apply to; never null
     * @param rules the rules to add; never null
     * @param condition the test on an unmodifiable view of the data; never null
     * @return this validator, for chaining; never null
     * @throws DiwanContractsValidationAlreadyRunException if the validator has already run,
     *     with code {@code VALIDATION_ALREADY_RUN}
     * @throws DiwanContractsValidationTypeRuleDuplicateException if {@code rules} holds more than
     *     one {@link TypeRule}, with code {@code VALIDATION_TYPE_RULE_DUPLICATE}
     * @throws NullPointerException if an argument is null
     */
    Validator sometimes(
            String attribute, List<ValidationRule> rules, Predicate<Map<String, Object>> condition);

    /**
     * Adds rules for several attributes when a condition on the data holds.
     *
     * <p>The condition is called now, not at the run. The attribute collection and the list of
     * rules are copied at the call.
     *
     * @param attributes the attributes the rules apply to; never null
     * @param rules the rules to add; never null
     * @param condition the test on an unmodifiable view of the data; never null
     * @return this validator, for chaining; never null
     * @throws DiwanContractsValidationAlreadyRunException if the validator has already run,
     *     with code {@code VALIDATION_ALREADY_RUN}
     * @throws DiwanContractsValidationTypeRuleDuplicateException if {@code rules} holds more than
     *     one {@link TypeRule}, with code {@code VALIDATION_TYPE_RULE_DUPLICATE}
     * @throws NullPointerException if an argument is null
     */
    Validator sometimes(
            Collection<String> attributes,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition);

    /**
     * Registers a rule that runs once after all field rules.
     *
     * <p>The rule is called with attribute {@code ""} and the read-only input map as its value.
     * It reports with {@link Failures#fail(String, String)}; its errors carry its
     * {@link ValidationRule#ruleName()}.
     *
     * @param rule the rule to run after the field rules; never null
     * @return this validator, for chaining; never null
     * @throws DiwanContractsValidationAlreadyRunException if the validator has already run,
     *     with code {@code VALIDATION_ALREADY_RUN}
     * @throws NullPointerException if {@code rule} is null
     */
    Validator after(ValidationRule rule);

    /**
     * Returns the failures grouped by field, running the rules on the first result call.
     *
     * @return the errors in order of first error; never null
     * @throws RuntimeException if a rule threw an exception during the run, the same object on
     *     every result call
     * @throws Error if a rule threw an error during the run, the same object on every result call;
     *     a {@link VirtualMachineError} passes through unstored, and the validator must not be used
     *     after one
     */
    ValidationErrors errors();
}

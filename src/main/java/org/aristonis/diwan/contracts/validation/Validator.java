// --- about start ---
// desc: Contract for a validator that runs rules once, implicit rules first, and returns the
//   result.
// outline: Validator, fails, validate, validated, failed, sometimes, after, stopOnFirstFailure,
// errors
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.MessageProvider;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

/**
 * Runs a set of {@link ValidationRule} objects over input data and reports the outcome.
 *
 * <p>The validator is the same object before and after the run: rules, conditions and options
 * are added first, the first result call runs everything, and every later call reads the stored
 * result.
 * Rule strings such as {@code required|max:255}, {@code extend} and replacers are not part of
 * this contract; the diwan-validation package owns them.
 *
 * <p>{@link #getMessageBag()} comes from {@link MessageProvider} and counts as a result call.
 *
 * <ol>
 *   <li>Run once. The first call of {@link #fails()}, {@link #errors()}, {@link #failed()},
 *       {@link #validated()}, {@link #validate()} or {@link #getMessageBag()} runs the rules.
 *       Later calls return the same result without running a rule or an {@code after} rule
 *       again.
 *       <p>Order. The rule lists run in run order. A key stands for its concrete paths, and a
 *       list finishes one path, its cast and then its rules, before it starts the next one. The
 *       rules of a path are those of every rule list that reaches it, lists added by
 *       {@code sometimes} included.
 *       <p>Implicit rules first. When a path is first reached, the implicit rules that are not
 *       type rules, from every list that reaches it, are called in run order with the input
 *       value, or through {@link ValidationRule#validateMissing} when the field is missing. The
 *       first one that fails ends the path: the other rules there, implicit ones and
 *       type rules included, are skipped in every list.
 *       <p>Allowed null. When the input value is present and null and a rule of the path returns
 *       true from {@link ValidationRule#allowsNull()}, no further rule of the path is called
 *       except an implicit type rule.
 *       <p>Type rule. In each rule list its {@link TypeRule}, at most one, is then called first,
 *       whatever its place in the list, and the other rules of the list that are not implicit
 *       follow in list order with the cast value. A failed cast is recorded under the type
 *       rule's {@link ValidationRule#ruleName()} and skips the other rules of that list at that
 *       path. A failed implicit type rule is a failed implicit rule: it ends the path for every
 *       list.
 *       <p>Stopped path. When a rule of the path returns true from
 *       {@link ValidationRule#stopsOnFailure()}, the first failure there skips the remaining
 *       rules of the path in every list. A failure belongs to the path the failing rule runs
 *       at, whatever attribute it reports under. Without that declaration and apart from the
 *       cases above, a failure skips nothing.
 *       <p>Stopped run. After {@link #stopOnFirstFailure()}, once a rule list has finished a
 *       path and any failure is recorded in the run, on any attribute, no further path and no
 *       further list runs.
 *   <li>Field-aware rules. A {@link FieldAwareRule} that is not a type rule is called through
 *       its own {@code validate} and {@code validateMissing}, which take a
 *       {@link FieldValues} view of input and cast values, wherever this contract has one of the
 *       calls of {@link ValidationRule}. Under a wildcard key, a star in a path the rule asks for
 *       stands for the item of that call, by the rule key of the list that holds the rule; a rule
 *       that runs ahead of its list, as an implicit rule does, keeps the stars of its own list.
 *   <li>{@code sometimes}, {@code after} and {@code stopOnFirstFailure} called before the run are
 *       stored, the first two in call order. Called once the run has started, during it, after
 *       it or after a run that ended in a throw, they throw
 *       {@link DiwanContractsValidationAlreadyRunException}, code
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
 *       {@link ValidationRule#ruleName()}. It may also implement {@link FieldAwareRule}. Its
 *       view then has an empty {@link FieldValues#ruleKey()} and takes paths without a star; a
 *       star is a {@link DiwanContractsValidationRuleMisplacedException}. Its
 *       {@link ValidationRule#allowsNull()} and {@link ValidationRule#stopsOnFailure()} are not
 *       read. After {@link #stopOnFirstFailure()} no {@code after} rule runs once a failure is
 *       recorded, by a field rule or by an earlier {@code after} rule; without it every
 *       {@code after} rule runs.
 *   <li>A rule that throws. An exception or an {@link Error} thrown by a field rule or an
 *       {@code after} rule ends the run: the first result call throws that same object, and every
 *       later result call throws the same object without running anything. A
 *       {@link VirtualMachineError} ({@link StackOverflowError}, {@link OutOfMemoryError},
 *       {@link InternalError}) is the exception to this: it passes through the run unstored, and
 *       the validator must not be used after one. The run then never finishes: every later
 *       result call is refused as in the next point, so a broken run never reads as a pass. The
 *       validator never counts a throw as a pass; to handle a throw for one rule, wrap that rule
 *       in another rule that catches it and then reports a failure or tries again. To retry the
 *       whole run, build a new validator.
 *       <p>A type rule that throws while it is cast on demand through {@link FieldValues#getCast}
 *       or {@link FieldValues#hasCast} ends the run with that same object, even when the asking
 *       rule catches it, returns or throws something else. No further cast runs after it. A
 *       {@link VirtualMachineError} thrown afterwards still passes through.
 *   <li>Run in progress. A result call made while the run is in progress, for example from
 *       inside a rule, throws {@link DiwanContractsValidationRunInProgressException}, code
 *       {@code VALIDATION_RUN_IN_PROGRESS}, kind {@code USAGE}. So does every result call after a
 *       {@link VirtualMachineError} ended the run.
 *   <li>{@link #validate()} and {@link #validated()} return the same data and fail the same way:
 *       when any rule failed they throw {@link DiwanContractsValidationFailedException}
 *       with code {@code VALIDATION_FAILED}. {@code validate()} reads as "check and get data",
 *       {@code validated()} as "I already know it passed". The returned map is an unmodifiable
 *       nested copy in rule order. It holds only the input keys that are present and have a rule
 *       of their own, plus the parent maps or lists needed to hold them. A parent key with a rule
 *       and no rule under it comes back with its whole value; when a parent and keys under it
 *       both have rules, only the ruled keys under it come back. When the input value at
 *       such a parent is a map or a list, the cast of a type rule on the parent, a null cast too,
 *       is not in the result; a ruled key under it still holds its own cast. When the input
 *       value at the parent is neither a map nor a list, the input holds nothing under it: a
 *       rule on a literal key below it sees a missing field, a {@code *} matches nothing, and
 *       without a type rule on the parent the value comes back as it is; a rule of the parent
 *       refuses such a value where it is not wanted. A present key whose value is null is kept with the
 *       value null. A path whose rule list has a type rule holds the cast
 *       value (a null cast is kept), any other path its input value; when two rule lists with
 *       type rules reach the same path, the cast of the last list in run order is kept. A present
 *       null that a rule allows stays null unless an implicit type rule cast it. A field
 *       missing from the input stays out of the result, even when an implicit type rule was
 *       called for it. The caller's input, what {@link FieldValues#get} reads and the data
 *       given to {@code after} rules stay the input values. It keeps the input shape: a map stays
 *       a map, and the items kept from a list stay a {@link List}, in input order and renumbered
 *       from 0, so a rule on {@code tags.1} alone gives {@code tags -> [item]}. A dotted rule key
 *       keeps its nesting, so {@code address.city} gives {@code address -> {city}}.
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
     * @throws DiwanContractsValidationRuleMisplacedException if the implementation knows that a
     *     rule asks for a path with more stars than the rule key, with code
     *     {@code VALIDATION_RULE_MISPLACED}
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
     * @throws DiwanContractsValidationRuleMisplacedException if the implementation knows that a
     *     rule asks for a path with more stars than the rule key, with code
     *     {@code VALIDATION_RULE_MISPLACED}
     */
    Validator sometimes(
            Collection<String> attributes,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition);

    /**
     * Registers a rule that runs once after all field rules, unless the run has stopped on a
     * failure; see {@link #stopOnFirstFailure()}.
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
     * @throws DiwanContractsValidationRuleMisplacedException if the implementation knows that a
     *     rule that works on a field is given to {@code after}, with code
     *     {@code VALIDATION_RULE_MISPLACED}
     */
    Validator after(ValidationRule rule);

    /**
     * Makes the run stop at its first failure. The default is to run every rule list.
     *
     * <p>The rule list in progress finishes its current path first. After that no further path,
     * rule list or {@code after} rule runs, so their failures are not reported. A second call
     * changes nothing.
     *
     * @return this validator, for chaining; never null
     * @throws DiwanContractsValidationAlreadyRunException if the validator has already run,
     *     with code {@code VALIDATION_ALREADY_RUN}
     */
    Validator stopOnFirstFailure();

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

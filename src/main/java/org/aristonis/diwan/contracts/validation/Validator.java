// --- about start ---
// desc: Contract for a validator that runs its rules once and hands out the result.
// outline: Validator, fails, validate, validated, failed, sometimes, after, errors
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.MessageProvider;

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
 *       {@link #validated()}, {@link #validate()} or {@link #getMessageBag()} runs every rule;
 *       later calls return the same result without running a rule or the {@code after} rule
 *       again.
 *   <li>{@code sometimes} and {@code after} called before the run are stored, in call order.
 *       Called after the run they throw {@link ValidationException#alreadyRun()}, code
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
 *   <li>A rule that throws. An exception thrown by a field rule or an {@code after} rule ends the
 *       run: the first result call throws that exception, and every later result call throws the
 *       same exception without running anything. To retry, build a new validator.
 *   <li>Run in progress. A result call made while the run is in progress, for example from
 *       inside a rule, throws {@code ValidationException.runInProgress()}, code
 *       {@code VALIDATION_RUN_IN_PROGRESS}, kind {@code USAGE}.
 *   <li>{@link #validate()} and {@link #validated()} return the same data and fail the same way:
 *       when any rule failed they throw {@link ValidationException#failed(ValidationErrors)}
 *       with code {@code VALIDATION_FAILED}. {@code validate()} reads as "check and get data",
 *       {@code validated()} as "I already know it passed". The returned map is an unmodifiable
 *       nested copy in rule order. It holds only the input keys that are present and have a rule
 *       of their own, plus the parent maps needed to hold them; a rule on a parent key does not
 *       bring its unchecked children. A dotted rule key keeps its nesting, so
 *       {@code address.city} gives {@code address -> {city}}.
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
     * @throws RuntimeException if a rule threw during the run, the same exception on every result
     *     call
     */
    boolean fails();

    /**
     * Checks the data and returns the validated part of it.
     *
     * <p>Reads as "check and get data". It returns the same map as {@link #validated()}.
     *
     * @return the validated data as an unmodifiable nested copy in rule order; never null
     * @throws ValidationException if any rule failed, with code {@code VALIDATION_FAILED}
     * @throws RuntimeException if a rule threw during the run, the same exception on every result
     *     call
     */
    Map<String, Object> validate();

    /**
     * Returns the validated part of the data, for a caller that already knows it passed.
     *
     * <p>Reads as "I already know it passed". It returns the same map as {@link #validate()}.
     *
     * @return the validated data as an unmodifiable nested copy in rule order; never null
     * @throws ValidationException if any rule failed, with code {@code VALIDATION_FAILED}
     * @throws RuntimeException if a rule threw during the run, the same exception on every result
     *     call
     */
    Map<String, Object> validated();

    /**
     * Returns the rules that failed, by attribute.
     *
     * @return an unmodifiable map from attribute, in order of first failure, to an unmodifiable
     *     list of the failed rule objects; never null
     * @throws RuntimeException if a rule threw during the run, the same exception on every result
     *     call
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
     * @throws ValidationException if the validator has already run, with code
     *     {@code VALIDATION_ALREADY_RUN}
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
     * @throws ValidationException if the validator has already run, with code
     *     {@code VALIDATION_ALREADY_RUN}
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
     * @throws ValidationException if the validator has already run, with code
     *     {@code VALIDATION_ALREADY_RUN}
     * @throws NullPointerException if {@code rule} is null
     */
    Validator after(ValidationRule rule);

    /**
     * Returns the failures grouped by field, running the rules on the first result call.
     *
     * @return the errors in order of first error; never null
     * @throws RuntimeException if a rule threw during the run, the same exception on every result
     *     call
     */
    ValidationErrors errors();
}

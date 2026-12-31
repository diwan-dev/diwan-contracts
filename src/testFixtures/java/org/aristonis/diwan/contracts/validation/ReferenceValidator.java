// --- about start ---
// desc: Test-only Validator that runs its rules once, path by path, in overridable steps.
// outline: ReferenceValidator, emptiedParent, stopOnFirstFailure, run, distinctRules,
// runRuleList, runListAtPath,
// runImplicitFirst, declaringRules, orderAtPath, skipsNull, noteFailure, isStopped, stopsRun,
// castAtPath, callTypeRule, recordCast, runCastAtPath, valueForRule, validatedValue,
// checkOneTypeRule, requireOneTypeRule, runAtPath, callFieldRule, callMissingRule, callAfterRule,
// runAfterRules, keptMessageKey, keptParameters, ruleKeyOf, recordFailure, castHas, castGet,
// typeListFor, listsAt, isTypeRuleCalled, viewValue, rethrowCastFault
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationAlreadyRunException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRunInProgressException;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationTypeRuleDuplicateException;

/**
 * A reference {@link Validator} used only by tests: the first result call runs the rules once.
 *
 * <p>The class is not final so that a test can build a validator with one defect: each step of
 * a run is a protected method, and a subclass overrides the one it breaks. The default of
 * every step is the correct behaviour.
 *
 * <p>Thread safety: not thread safe; a test owns one instance.
 */
public class ReferenceValidator extends ReferenceRuleViews implements Validator {

    private final List<Map.Entry<String, List<ValidationRule>>> runList = new ArrayList<>();
    private final List<Map.Entry<String, List<ValidationRule>>> pending = new ArrayList<>();
    private final List<ValidationRule> afterRules = new ArrayList<>();
    private final List<ValidationError> recorded = new ArrayList<>();
    private final Map<String, List<ValidationRule>> failed = new LinkedHashMap<>();
    private final Map<String, Object> casts = new LinkedHashMap<>();
    private final InMemoryMessageBag bag = new InMemoryMessageBag();
    private final Set<String> implicitDonePaths = new HashSet<>();
    private final Set<String> stoppingPaths = new HashSet<>();
    private final Set<String> stoppedPaths = new HashSet<>();
    private final ReferenceCast castRun = new ReferenceCast();
    // The list whose turn is running: castAtPath has no list parameter.
    private List<ValidationRule> currentList;
    private Map<String, List<List<ValidationRule>>> listsByPath;
    // Set by a sink for the one recordFailure call it makes, so that an override of
    // recordFailure needs no more arguments. Null for a record made without a sink.
    private Report reporting;
    private boolean stopRequested;
    private boolean ran;
    private boolean running;
    private Throwable failure;

    /**
     * Creates a validator over a copy of the data.
     *
     * @param data the input data, copied and made read-only
     * @param rules the rules by rule key, in rule order
     */
    protected ReferenceValidator(Map<String, Object> data,
            Map<String, List<ValidationRule>> rules) {
        super(ReferencePaths.unmodifiableDeep(data), ReferencePaths.freeze(data));
        runList.addAll(rules.entrySet());
    }

    @Override
    public boolean fails() {
        run();
        return !recorded.isEmpty();
    }

    @Override
    public Map<String, Object> validate() {
        return validated();
    }

    @Override
    public Map<String, Object> validated() {
        run();
        if (!recorded.isEmpty()) {
            throw new DiwanContractsValidationFailedException(errors());
        }
        List<String> paths = presentRuledPaths();
        Map<String, Object> result = new LinkedHashMap<>();
        for (String path : paths) {
            if (!hasRuledDescendant(paths, path)) {
                Object value = emptiedParent(path)
                        .orElseGet(() -> ReferencePaths.deepCopy(validatedValue(path)));
                ReferencePaths.put(data, result, path, value);
            }
        }
        return ReferencePaths.unmodifiableDeep(ReferencePaths.settle(result));
    }

    /**
     * Picks what the result holds for a ruled parent of which no ruled child is present, so the
     * parent brings no unchecked child with it.
     *
     * @param path the concrete data path of a present value
     * @return a new empty map or list, as the input value is, when that value is a map or a list
     *     and a rule key lies under the path; empty when the whole value comes back
     */
    protected Optional<Object> emptiedParent(String path) {
        Object value = lookup(path);
        boolean isContainer = value instanceof Map<?, ?> || value instanceof List<?>;
        if (!isContainer || !hasRuleKeyUnder(path)) {
            return Optional.empty();
        }
        return Optional.of(value instanceof List<?> ? new ArrayList<>() : new LinkedHashMap<>());
    }

    // Read from the rule keys, not the present paths: a child that is missing still counts.
    private boolean hasRuleKeyUnder(String path) {
        String[] parent = path.split("\\.");
        return runList.stream()
                .anyMatch(entry -> liesUnder(entry.getKey().split("\\."), parent));
    }

    private static boolean liesUnder(String[] key, String[] parent) {
        if (key.length <= parent.length) {
            return false;
        }
        for (int i = 0; i < parent.length; i++) {
            if (!"*".equals(key[i]) && !key[i].equals(parent[i])) {
                return false;
            }
        }
        return true;
    }

    private List<String> presentRuledPaths() {
        List<String> paths = new ArrayList<>();
        for (Map.Entry<String, List<ValidationRule>> entry : runList) {
            for (String path : expand(entry.getKey())) {
                if (present(path) && !paths.contains(path)) {
                    paths.add(path);
                }
            }
        }
        return paths;
    }

    private static boolean hasRuledDescendant(List<String> paths, String path) {
        for (String other : paths) {
            if (other.startsWith(path + ".")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Map<String, List<ValidationRule>> failed() {
        run();
        Map<String, List<ValidationRule>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<ValidationRule>> entry : failed.entrySet()) {
            List<ValidationRule> rules = new ArrayList<>(entry.getValue());
            copy.put(entry.getKey(), Collections.unmodifiableList(rules));
        }
        return Collections.unmodifiableMap(copy);
    }

    @Override
    public Validator sometimes(
            String attribute,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition) {
        Objects.requireNonNull(attribute, "attribute");
        return sometimes(Collections.singletonList(attribute), rules, condition);
    }

    @Override
    public Validator sometimes(
            Collection<String> attributes,
            List<ValidationRule> rules,
            Predicate<Map<String, Object>> condition) {
        Objects.requireNonNull(attributes, "attributes");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(condition, "condition");
        if (ran) {
            throw new DiwanContractsValidationAlreadyRunException();
        }
        for (String attribute : attributes) {
            Objects.requireNonNull(attribute, "attribute");
        }
        for (ValidationRule rule : rules) {
            Objects.requireNonNull(rule, "rule");
        }
        checkOneTypeRule(rules);
        if (condition.test(data)) {
            for (String attribute : attributes) {
                pending.add(
                        new AbstractMap.SimpleImmutableEntry<>(
                                attribute, new ArrayList<>(rules)));
            }
        }
        return this;
    }

    @Override
    public Validator after(ValidationRule rule) {
        Objects.requireNonNull(rule, "rule");
        if (ran) {
            throw new DiwanContractsValidationAlreadyRunException();
        }
        afterRules.add(rule);
        return this;
    }

    @Override
    public Validator stopOnFirstFailure() {
        if (ran) {
            throw new DiwanContractsValidationAlreadyRunException();
        }
        stopRequested = true;
        return this;
    }

    @Override
    public ValidationErrors errors() {
        run();
        return ReferenceErrors.of(recorded);
    }

    @Override
    public MessageBag getMessageBag() {
        run();
        return bag;
    }

    /** Runs every rule once; later calls replay the stored result or failure. */
    protected void run() {
        if (running) {
            throw new DiwanContractsValidationRunInProgressException();
        }
        if (ran) {
            if (failure != null) {
                throw sneaky(failure);
            }
            return;
        }
        ran = true;
        running = true;
        try {
            addSometimesRules();
            dropRepeatedRules();
            for (Map.Entry<String, List<ValidationRule>> entry : runList) {
                runRuleList(entry.getKey(), entry.getValue());
            }
            runAfterRules();
            running = false;
        } catch (Throwable thrown) {
            // A cast fault replaces what a rule threw after catching it, but never hides a
            // VirtualMachineError thrown now.
            Throwable fault = castRun.fault();
            Throwable ending =
                    fault == null || thrown instanceof VirtualMachineError ? thrown : fault;
            if (!(ending instanceof VirtualMachineError)) {
                failure = ending;
                running = false;
            }
            // After a VirtualMachineError the run stays unfinished, so no later call reports it.
            throw sneaky(ending);
        }
    }

    /** Rethrows any Throwable without a throws clause, so a stored failure replays as it was. */
    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException sneaky(Throwable thrown) throws T {
        throw (T) thrown;
    }

    /** Moves the rules added by a condition into the run list. */
    protected void addSometimesRules() {
        runList.addAll(pending);
        pending.clear();
    }

    // A list without a repeat stays the same object, because casts are stored by list identity.
    private void dropRepeatedRules() {
        runList.replaceAll(entry -> {
            List<ValidationRule> distinct = distinctRules(entry.getValue());
            return distinct.size() == entry.getValue().size()
                    ? entry
                    : new AbstractMap.SimpleImmutableEntry<>(entry.getKey(), distinct);
        });
    }

    /**
     * Picks the rules of a list that are called: a rule object listed twice is called once.
     *
     * @param rules the rules of the list
     * @return the rules in list order, each object once; an equal but different object stays
     */
    protected List<ValidationRule> distinctRules(List<ValidationRule> rules) {
        List<ValidationRule> distinct = new ArrayList<>();
        for (ValidationRule rule : rules) {
            if (!containsSame(distinct, rule)) {
                distinct.add(rule);
            }
        }
        return distinct;
    }

    /** Runs the after rules against the whole data, until the run stops. */
    protected void runAfterRules() {
        for (ValidationRule rule : afterRules) {
            if (stopsRun()) {
                return;
            }
            // The place still holds the last list's key; an after rule has none.
            callAfterRule(rule, data, new Sink("", rule, ""));
        }
    }

    /**
     * Throws when the list holds two or more type rules.
     *
     * @param rules the rule list to check
     * @throws DiwanContractsValidationTypeRuleDuplicateException if the list holds two or more
     *     {@link TypeRule} objects
     */
    protected void checkOneTypeRule(List<ValidationRule> rules) {
        requireOneTypeRule(rules);
    }

    /**
     * Throws when the list holds two or more type rules; shared with {@link ReferenceFactory}.
     *
     * @param rules the rule list to check
     */
    static void requireOneTypeRule(List<ValidationRule> rules) {
        int count = 0;
        for (ValidationRule rule : rules) {
            if (rule instanceof TypeRule<?>) {
                count++;
            }
        }
        if (count > 1) {
            throw new DiwanContractsValidationTypeRuleDuplicateException();
        }
    }

    /**
     * Runs one rule list, one concrete path after the other, until the run stops.
     *
     * @param ruleKey the rule key the list belongs to
     * @param rules the rules of the list
     */
    protected void runRuleList(String ruleKey, List<ValidationRule> rules) {
        List<String> paths = expand(ruleKey);
        List<List<Segment>> items = starItems(ruleKey);
        for (int i = 0; i < paths.size(); i++) {
            if (stopsRun()) {
                return;
            }
            currentPlace = new RulePlace(ruleKey, itemsAt(items, i));
            runListAtPath(paths.get(i), rules);
        }
    }

    /**
     * Runs one rule list at one concrete path, preceded on the first visit by the implicit rules
     * of the path.
     *
     * @param path the concrete data path
     * @param rules the rules of the list
     */
    protected void runListAtPath(String path, List<ValidationRule> rules) {
        if (isStopped(path)) {
            return;
        }
        currentList = rules;
        // The declarations are read before any rule of the path can fail.
        if (declaringRules(path, rules).stream().anyMatch(ValidationRule::stopsOnFailure)) {
            stoppingPaths.add(path);
        }
        runImplicitFirst(path, rules);
        if (isStopped(path)) {
            return;
        }
        Map<String, Object> listCasts = new LinkedHashMap<>();
        Set<String> failedPaths = new LinkedHashSet<>();
        if (skipsNull(path, rules)) {
            for (ValidationRule rule : rules) {
                if (rule instanceof TypeRule<?> && rule.implicit()) {
                    castAtPath(path, (TypeRule<?>) rule, listCasts, failedPaths);
                }
            }
            return;
        }
        for (ValidationRule rule : orderAtPath(rules)) {
            if (rule instanceof TypeRule<?>) {
                castAtPath(path, (TypeRule<?>) rule, listCasts, failedPaths);
            } else if (listCasts.containsKey(path)) {
                runCastAtPath(path, rule, listCasts.get(path));
            } else {
                runAtPath(path, rule);
            }
            if (failedPaths.contains(path) || isStopped(path)) {
                return;
            }
        }
    }

    /**
     * Runs, on the first visit of a path only, the implicit rules that are not type rules, from
     * every list that reaches the path, until one of them stops it.
     *
     * @param path the concrete data path
     * @param rules the rules of the list that reached the path
     */
    protected void runImplicitFirst(String path, List<ValidationRule> rules) {
        if (!implicitDonePaths.add(path)) {
            return;
        }
        RulePlace ownPlace = currentPlace;
        List<ValidationRule> declared = declaringRules(path, rules);
        List<RulePlace> places = placesOf(path, declared, rules,
                listsByPath().getOrDefault(path, Collections.emptyList()));
        for (int i = 0; i < declared.size(); i++) {
            ValidationRule rule = declared.get(i);
            if (rule.implicit() && !(rule instanceof TypeRule<?>)) {
                // A rule of another list takes its rule key and stars from that list.
                currentPlace = places.get(i);
                runAtPath(path, rule);
                if (isStopped(path)) {
                    return;
                }
            }
        }
        currentPlace = ownPlace;
    }

    /**
     * Collects the rules of every list that reaches a path, in run order. A current list that the
     * run list did not hold when the paths were first indexed comes last.
     *
     * @param path the concrete data path
     * @param currentList the list being run
     * @return the rules, one entry for each place in a list
     */
    protected List<ValidationRule> declaringRules(String path, List<ValidationRule> currentList) {
        List<ValidationRule> rules = new ArrayList<>();
        boolean isIndexed = false;
        for (List<ValidationRule> list : listsByPath().getOrDefault(path,
                Collections.emptyList())) {
            isIndexed |= list == currentList;
            rules.addAll(list);
        }
        if (!isIndexed) {
            rules.addAll(currentList);
        }
        return rules;
    }

    // Built on first use, not at construction: the sometimes lists join the run list only when
    // the run starts, and a key is expanded against the data rather than matched as a pattern.
    private Map<String, List<List<ValidationRule>>> listsByPath() {
        if (listsByPath == null) {
            listsByPath = new HashMap<>();
            for (Map.Entry<String, List<ValidationRule>> entry : runList) {
                List<String> paths = expand(entry.getKey());
                List<List<Segment>> items = starItems(entry.getKey());
                for (int i = 0; i < paths.size(); i++) {
                    listsByPath.computeIfAbsent(paths.get(i), key -> new ArrayList<>())
                            .add(entry.getValue());
                    notePlace(paths.get(i),
                            new RulePlace(entry.getKey(), itemsAt(items, i)));
                }
            }
        }
        return listsByPath;
    }

    /**
     * Picks the rules of a list that run at a path after the implicit rules, in call order.
     *
     * @param rules the rules of the list
     * @return the type rule first, then the other rules that are not implicit in list order
     */
    protected List<ValidationRule> orderAtPath(List<ValidationRule> rules) {
        List<ValidationRule> ordered = new ArrayList<>();
        for (ValidationRule rule : rules) {
            if (rule instanceof TypeRule<?>) {
                ordered.add(0, rule);
            } else if (!rule.implicit()) {
                ordered.add(rule);
            }
        }
        return ordered;
    }

    /**
     * Tells whether only the implicit rules of a path run, because its value is an allowed null.
     *
     * @param path the concrete data path
     * @param rules the rules of the list being run
     * @return true if the value is present and null and a rule of the path allows null
     */
    protected boolean skipsNull(String path, List<ValidationRule> rules) {
        return present(path) && lookup(path) == null
                && declaringRules(path, rules).stream().anyMatch(ValidationRule::allowsNull);
    }

    /**
     * Stops the path when a failure there ends it: the failing rule is implicit, or a rule of
     * the path declares that it stops on failure.
     *
     * @param path the path the failing rule runs at
     * @param attribute the attribute the failure is reported under, which may differ from the path
     * @param rule the failing rule
     */
    protected void noteFailure(String path, String attribute, ValidationRule rule) {
        if (rule.implicit() || stoppingPaths.contains(path)) {
            stoppedPaths.add(path);
        }
    }

    /**
     * Tells whether the remaining rules of a path are skipped.
     *
     * @param path the concrete data path
     * @return true once a failure has stopped the path
     */
    protected boolean isStopped(String path) {
        return stoppedPaths.contains(path);
    }

    /**
     * Tells whether no further path, list or after rule runs.
     *
     * @return true once a failure is recorded and {@link #stopOnFirstFailure()} was called
     */
    protected boolean stopsRun() {
        return stopRequested && !recorded.isEmpty();
    }

    /**
     * Casts the value at one path, skipping an absent path unless the type rule is implicit.
     *
     * <p>A cast already made on demand is not repeated. Its held failures are recorded now. A
     * cast that did not fail goes into {@code listCasts} and is recorded for the result; a cast
     * during which {@code fail} was called goes into {@code failedPaths}.
     *
     * @param path the concrete data path
     * @param rule the type rule of the list
     * @param listCasts the cast values of this list by path, filled by this method
     * @param failedPaths the paths whose cast failed, filled by this method
     */
    protected void castAtPath(String path, TypeRule<?> rule, Map<String, Object> listCasts,
            Set<String> failedPaths) {
        boolean isPresent = present(path);
        if (!isPresent && !rule.implicit()) {
            return;
        }
        ReferenceCast.Outcome outcome = castOnce(currentList, path, rule,
                () -> present(path) ? lookup(path) : null);
        outcome.replay(new Sink(path, rule));
        if (outcome.failed()) {
            failedPaths.add(path);
            return;
        }
        listCasts.put(path, outcome.value());
        recordCast(path, outcome.value());
    }

    // The one place that casts, for a turn and on demand, so a list casts a path only once.
    private ReferenceCast.Outcome castOnce(List<ValidationRule> list, String path,
            TypeRule<?> rule, Supplier<Object> read) {
        ReferenceCast.Outcome outcome = castRun.stored(list, path);
        if (outcome == null) {
            Object value = read.get();
            outcome = new ReferenceCast.Outcome(path);
            outcome.value(callTypeRule(rule, path, value, outcome));
            castRun.store(list, path, outcome);
        }
        return outcome;
    }

    /**
     * Calls the cast of a type rule.
     *
     * @param rule the type rule
     * @param path the concrete data path
     * @param value the input value, null when the path is absent
     * @param failures the sink for the failures of this call
     * @return the cast value
     */
    protected Object callTypeRule(TypeRule<?> rule, String path, Object value,
            Failures failures) {
        return rule.cast(path, value, failures);
    }

    /**
     * Stores a successful cast for the result; a later cast at the same path replaces it.
     *
     * @param path the concrete data path
     * @param cast the cast value, which may be null
     */
    protected void recordCast(String path, Object cast) {
        casts.put(path, cast);
    }

    /**
     * Runs one other rule of a list with a type rule at one path, with the cast value.
     *
     * @param path the concrete data path
     * @param rule the rule to run
     * @param cast the cast value of the path
     */
    protected void runCastAtPath(String path, ValidationRule rule, Object cast) {
        if (!present(path) && !rule.implicit()) {
            return;
        }
        callFieldRule(rule, path, valueForRule(path, cast), new Sink(path, rule));
    }

    /**
     * Picks the value a rule next to a type rule receives.
     *
     * @param path the concrete data path
     * @param cast the cast value of the path
     * @return the cast value
     */
    protected Object valueForRule(String path, Object cast) {
        return cast;
    }

    /**
     * Picks the value the result holds at a path.
     *
     * @param path the concrete data path
     * @return the last cast value of the path, else the input value
     */
    protected Object validatedValue(String path) {
        return casts.containsKey(path) ? casts.get(path) : lookup(path);
    }

    /** Runs one rule at one path, skipping an absent path unless the rule is implicit. */
    protected void runAtPath(String path, ValidationRule rule) {
        if (present(path)) {
            callFieldRule(rule, path, lookup(path), new Sink(path, rule));
        } else if (rule.implicit()) {
            callMissingRule(rule, path, new Sink(path, rule));
        }
    }

    /** Expands a rule key into the concrete data paths. */
    protected List<String> expand(String ruleKey) {
        return ReferencePaths.expand(input, ruleKey);
    }

    /** Reports whether the data holds a value at the path. */
    protected boolean present(String path) {
        return ReferencePaths.present(data, path);
    }

    /** Reads the value at the path. */
    protected Object lookup(String path) {
        return ReferencePaths.lookup(data, path);
    }

    /** Calls a field rule, then ends the run if a cast it asked for threw. */
    protected void callFieldRule(ValidationRule rule, String path, Object value,
            Failures failures) {
        callWithValue(rule, path, value, failures);
        rethrowCastFault();
    }

    /** Calls a rule for an absent path, then ends the run if a cast it asked for threw. */
    protected void callMissingRule(ValidationRule rule, String path, Failures failures) {
        callWithoutValue(rule, path, failures);
        rethrowCastFault();
    }

    /** Calls an after rule, then ends the run if a cast it asked for threw. */
    protected void callAfterRule(ValidationRule rule, Object value, Failures failures) {
        // An after rule has no rule key, so no star stands for anything.
        currentPlace = new RulePlace("", Collections.emptyList());
        callWithValue(rule, "", value, failures);
        rethrowCastFault();
    }

    /**
     * Answers {@link FieldValues#hasCast}, casting the field if its type rule has not run.
     *
     * @param field the segments that name one field, the stars already filled
     * @return false if the field is missing or its cast failed; true otherwise
     */
    @Override
    protected boolean castHas(List<Segment> field) {
        rethrowCastFault();
        Object value = inputAt(field);
        if (value == MISSING) {
            return false;
        }
        String path = textOf(field);
        Optional<List<ValidationRule>> list = typeListFor(path);
        return !list.isPresent() || !castOnDemand(list.get(), path, value).failed();
    }

    /**
     * Answers {@link FieldValues#getCast}, casting the field if its type rule has not run.
     *
     * @param field the segments that name one field, the stars already filled
     * @return the cast value, or the input value when no type rule is called for the field; null
     *     when {@link #castHas} is false
     */
    @Override
    protected Object castGet(List<Segment> field) {
        rethrowCastFault();
        Object value = inputAt(field);
        if (value == MISSING) {
            return null;
        }
        String path = textOf(field);
        Optional<List<ValidationRule>> list = typeListFor(path);
        if (!list.isPresent()) {
            return viewValue(value);
        }
        ReferenceCast.Outcome outcome = castOnDemand(list.get(), path, value);
        return outcome.failed() ? null : viewValue(outcome.value());
    }

    // The rule lists of a path are indexed by its text.
    private static String textOf(List<Segment> field) {
        return field.stream()
                .map(segment -> String.valueOf(segment.key()))
                .collect(Collectors.joining("."));
    }

    private ReferenceCast.Outcome castOnDemand(List<ValidationRule> list, String path,
            Object value) {
        TypeRule<?> type = null;
        for (ValidationRule rule : list) {
            if (rule instanceof TypeRule<?>) {
                type = (TypeRule<?>) rule;
            }
        }
        try {
            return castOnce(list, path, type, () -> value);
        } catch (Throwable thrown) {
            // Kept because the asking rule may catch it, and the run must still end with it.
            castRun.noteFault(thrown);
            throw sneaky(thrown);
        }
    }

    /**
     * Picks the list whose cast the view gives at a path.
     *
     * @param path the concrete data path
     * @return the last list in run order with a type rule that is called for the value, empty
     *     when there is none
     */
    protected Optional<List<ValidationRule>> typeListFor(String path) {
        List<List<ValidationRule>> lists = listsAt(path);
        for (int i = lists.size() - 1; i >= 0; i--) {
            for (ValidationRule rule : lists.get(i)) {
                if (rule instanceof TypeRule<?> && isTypeRuleCalled(path, (TypeRule<?>) rule)) {
                    return Optional.of(lists.get(i));
                }
            }
        }
        return Optional.empty();
    }

    /** Returns the rule lists that reach a path, in run order. */
    protected List<List<ValidationRule>> listsAt(String path) {
        return Collections.unmodifiableList(
                listsByPath().getOrDefault(path, Collections.emptyList()));
    }

    /** Reports whether a type rule is called for the value at a path: an allowed null is not. */
    protected boolean isTypeRuleCalled(String path, TypeRule<?> rule) {
        return rule.implicit() || !skipsNull(path, Collections.emptyList());
    }

    /** Picks what the view returns for a value: a copy with unmodifiable maps and lists. */
    protected Object viewValue(Object value) {
        return ReferencePaths.freeze(value);
    }

    /** Throws again the first throw of a cast made on demand, if there is one. */
    protected void rethrowCastFault() {
        if (castRun.fault() != null) {
            throw sneaky(castRun.fault());
        }
    }

    /**
     * Picks the message key an error holds.
     *
     * @param messageKey the key the rule gave, null for a failure without one
     * @param path the path the failing rule runs at
     * @param attribute the attribute the failure is reported under
     * @param rule the failing rule
     * @return the given key, null for none
     */
    protected String keptMessageKey(String messageKey, String path, String attribute,
            ValidationRule rule) {
        return messageKey;
    }

    /**
     * Picks the parameters an error holds.
     *
     * @param parameters the map the rule gave, empty for a failure without a key
     * @param path the path the failing rule runs at
     * @param attribute the attribute the failure is reported under
     * @param rule the failing rule
     * @return a read-only copy that iterates in the order of the given map
     * @throws NullPointerException if a name or a value is null
     */
    protected Map<String, String> keptParameters(Map<String, String> parameters, String path,
            String attribute, ValidationRule rule) {
        // The copy is checked, not the source, which may answer differently on a second read.
        Map<String, String> copy = new LinkedHashMap<>(parameters);
        copy.forEach((name, value) -> {
            Objects.requireNonNull(name, "parameter name");
            Objects.requireNonNull(value, "parameter value");
        });
        return Collections.unmodifiableMap(copy);
    }

    /**
     * Picks the rule key of an error.
     *
     * @param writtenKey the rule key of the list that holds the rule, empty for an after rule
     * @param path the path the failing rule runs at
     * @param attribute the attribute the failure is reported under
     * @param rule the failing rule
     * @return the written key for a failure under exactly the own path, else the attribute
     */
    protected String ruleKeyOf(String writtenKey, String path, String attribute,
            ValidationRule rule) {
        return !writtenKey.isEmpty() && path.equals(attribute) ? writtenKey : attribute;
    }

    /** Records one failure for a field. */
    protected void recordFailure(String field, String text, ValidationRule rule) {
        Objects.requireNonNull(field, "attribute");
        Objects.requireNonNull(text, "message");
        if (text.isEmpty()) {
            throw new DiwanContractsMessageEmptyException(field);
        }
        recorded.add(reporting == null
                ? new ReferenceError(field, lookup(field), text, rule)
                : new ReferenceError(field, lookup(field), text, rule,
                        Optional.ofNullable(reporting.messageKey()), reporting.parameters(),
                        reporting.ruleKey()));
        bag.add(field, text);
        List<ValidationRule> rules = failed.computeIfAbsent(field, key -> new ArrayList<>());
        if (!containsSame(rules, rule)) {
            rules.add(rule);
        }
    }

    private static boolean containsSame(List<ValidationRule> rules, ValidationRule rule) {
        for (ValidationRule known : rules) {
            if (known == rule) {
                return true;
            }
        }
        return false;
    }

    /** What a sink adds to the record it asks for. */
    private record Report(String messageKey, Map<String, String> parameters, String ruleKey) {
    }

    /** The sink one rule call reports to; a failure without an attribute goes to its path. */
    private final class Sink implements Failures {

        private final String path;
        private final ValidationRule rule;
        private final String writtenKey;

        Sink(String path, ValidationRule rule) {
            this(path, rule, currentPlace.ruleKey());
        }

        Sink(String path, ValidationRule rule, String writtenKey) {
            this.path = path;
            this.rule = rule;
            this.writtenKey = writtenKey;
        }

        @Override
        public void fail(String message) {
            fail(path, message);
        }

        @Override
        public void fail(String attribute, String message) {
            report(attribute, message, null, Collections.emptyMap());
        }

        @Override
        public void fail(String message, String messageKey, Map<String, String> parameters) {
            fail(path, message, messageKey, parameters);
        }

        @Override
        public void fail(String attribute, String message, String messageKey,
                Map<String, String> parameters) {
            Objects.requireNonNull(attribute, "attribute");
            Objects.requireNonNull(message, "message");
            Objects.requireNonNull(messageKey, "messageKey");
            Objects.requireNonNull(parameters, "parameters");
            if (messageKey.isEmpty()) {
                throw new IllegalArgumentException("messageKey must not be empty");
            }
            report(attribute, message, messageKey, parameters);
        }

        private void report(String attribute, String message, String messageKey,
                Map<String, String> parameters) {
            reporting = new Report(
                    keptMessageKey(messageKey, path, attribute, rule),
                    keptParameters(parameters, path, attribute, rule),
                    ruleKeyOf(writtenKey, path, attribute, rule));
            try {
                recordFailure(attribute, message, rule);
            } finally {
                reporting = null;
            }
            noteFailure(path, attribute, rule);
        }
    }
}

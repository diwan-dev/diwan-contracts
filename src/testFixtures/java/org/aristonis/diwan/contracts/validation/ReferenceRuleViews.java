// --- about start ---
// desc: Test-only base of ReferenceValidator: what a rule is handed around its call, the view of
// the fields with its stars included.
// outline: ReferenceRuleViews, callWithValue, callWithoutValue, readsFields, fieldValues,
// fillStars, starItems, castHas, castGet, inputAt, RulePlace, Segment, View
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationRuleMisplacedException;

/**
 * The view that {@link ReferenceValidator} hands to a rule, and the calls that hand it over.
 *
 * <p>It is a class of its own only to keep the validator small: its protected steps are steps of
 * the validator, and a subclass of the validator overrides them in the same way.
 *
 * <p>Thread safety: not thread safe; it belongs to one validator.
 */
public abstract class ReferenceRuleViews {

    /** Stands for a field the input does not hold, which a present null is not. */
    static final Object MISSING = new Object();

    /** The read-only copy of the data, with text keys. */
    final Map<String, Object> data;

    /** The data with its map keys as given, which the copy in {@code data} turns into text. */
    final Map<String, Object> input;

    /** The place of the rule call being made. */
    RulePlace currentPlace = new RulePlace("", Collections.emptyList());

    // For each list that reaches a path, the place of its rules there.
    private final Map<String, List<RulePlace>> placesByPath = new HashMap<>();

    @SuppressWarnings("unchecked")
    ReferenceRuleViews(Map<String, Object> data, Object input) {
        this.data = data;
        this.input = (Map<String, Object>) input;
    }

    /**
     * Answers {@link FieldValues#hasCast}.
     *
     * @param field the segments that name one field, the stars already filled
     * @return true if the field has a cast value to read
     */
    protected abstract boolean castHas(List<Segment> field);

    /**
     * Answers {@link FieldValues#getCast}.
     *
     * @param field the segments that name one field, the stars already filled
     * @return the cast value of the field
     */
    protected abstract Object castGet(List<Segment> field);

    void callWithValue(ValidationRule rule, String path, Object value,
            Failures failures) {
        if (readsFields(rule)) {
            ((FieldAwareRule) rule)
                    .validate(path, value, fieldValues(rule, currentPlace), failures);
        } else {
            rule.validate(path, value, failures);
        }
    }

    void callWithoutValue(ValidationRule rule, String path, Failures failures) {
        if (readsFields(rule)) {
            ((FieldAwareRule) rule)
                    .validateMissing(path, fieldValues(rule, currentPlace), failures);
        } else {
            rule.validateMissing(path, failures);
        }
    }

    void notePlace(String path, RulePlace place) {
        placesByPath.computeIfAbsent(path, key -> new ArrayList<>()).add(place);
    }

    // Pairing by identity keeps a rule at the place of the list that holds it when a subclass
    // reorders, drops or adds rules; a rule held by two lists takes their places in run order.
    List<RulePlace> placesOf(String path, List<ValidationRule> declared,
            List<ValidationRule> current, List<List<ValidationRule>> lists) {
        Map<ValidationRule, Deque<RulePlace>> held = new IdentityHashMap<>();
        boolean isIndexed = false;
        for (int i = 0; i < lists.size(); i++) {
            isIndexed |= lists.get(i) == current;
            hold(held, lists.get(i), placesByPath.get(path).get(i));
        }
        if (!isIndexed) {
            hold(held, current, currentPlace);
        }
        List<RulePlace> places = new ArrayList<>();
        for (ValidationRule rule : declared) {
            Deque<RulePlace> own = held.get(rule);
            if (own == null) {
                places.add(currentPlace);
            } else {
                places.add(own.size() > 1 ? own.pollFirst() : own.peekFirst());
            }
        }
        return places;
    }

    private static void hold(Map<ValidationRule, Deque<RulePlace>> held,
            List<ValidationRule> list, RulePlace place) {
        for (ValidationRule rule : list) {
            held.computeIfAbsent(rule, key -> new ArrayDeque<>()).addLast(place);
        }
    }

    // A subclass may expand a key into other paths than starItems walks.
    static List<Segment> itemsAt(List<List<Segment>> items, int index) {
        return index < items.size() ? items.get(index) : Collections.emptyList();
    }

    /**
     * Tells whether a rule is called through its {@link FieldAwareRule} methods.
     *
     * @param rule the rule about to be called
     * @return true for a field-aware rule that is not a type rule
     */
    protected boolean readsFields(ValidationRule rule) {
        return rule instanceof FieldAwareRule && !(rule instanceof TypeRule<?>);
    }

    /**
     * Builds the view of the fields for one rule call.
     *
     * @param rule the rule about to be called
     * @param place the rule key of its list and what the stars stand for in this call
     * @return a view of the field values
     */
    protected FieldValues fieldValues(ValidationRule rule, RulePlace place) {
        return new View(rule, place);
    }

    /**
     * Splits an asked path and puts the items of the current call in place of its stars.
     *
     * @param rule the rule that asks, named by the error for a star too many
     * @param path the asked path
     * @param items what the stars of the rule key stand for, in order
     * @return the segments that name one field
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if {@code path} is empty or has an empty segment
     * @throws DiwanContractsValidationRuleMisplacedException if {@code path} has more stars than
     *     {@code items} has entries
     */
    protected List<Segment> fillStars(ValidationRule rule, String path, List<Segment> items) {
        Objects.requireNonNull(path, "path");
        List<Segment> filled = new ArrayList<>();
        int stars = 0;
        for (String part : path.split("\\.", -1)) {
            if (part.isEmpty()) {
                throw new IllegalArgumentException("A path and each of its segments is non-empty");
            }
            if (!"*".equals(part)) {
                filled.add(new Segment(part, false));
            } else if (stars < items.size()) {
                filled.add(items.get(stars++));
            } else {
                throw new DiwanContractsValidationRuleMisplacedException(rule.ruleName());
            }
        }
        return filled;
    }

    /**
     * Lists what the stars of a rule key stand for, one entry for each concrete path, in the
     * order of {@code expand}.
     *
     * @param ruleKey the rule key
     * @return the items of the stars by path; one empty entry for a key without a star
     */
    protected List<List<Segment>> starItems(String ruleKey) {
        List<String> parts = Arrays.asList(ruleKey.split("\\."));
        if (!parts.contains("*")) {
            return Collections.singletonList(Collections.emptyList());
        }
        List<List<Segment>> found = new ArrayList<>();
        walkStars(parts, input, new ArrayList<>(), found);
        return found;
    }

    private static void walkStars(List<String> parts, Object current, List<Segment> items,
            List<List<Segment>> found) {
        if (parts.isEmpty()) {
            found.add(new ArrayList<>(items));
            return;
        }
        List<String> rest = parts.subList(1, parts.size());
        if (!"*".equals(parts.get(0))) {
            walkStars(rest, child(current, new Segment(parts.get(0), false)), items, found);
        } else if (current instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) current).entrySet()) {
                walkItem(rest, entry.getValue(), new Segment(entry.getKey(), false), items,
                        found);
            }
        } else if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            for (int i = 0; i < list.size(); i++) {
                walkItem(rest, list.get(i), new Segment(i, true), items, found);
            }
        }
    }

    private static void walkItem(List<String> rest, Object value, Segment item,
            List<Segment> items, List<List<Segment>> found) {
        items.add(item);
        walkStars(rest, value, items, found);
        items.remove(items.size() - 1);
    }

    private static Object child(Object current, Segment segment) {
        Object key = segment.key();
        if (current instanceof Map<?, ?>) {
            // A list position names the map key that is its text.
            Object wanted = segment.isPosition() ? String.valueOf(key) : key;
            Map<?, ?> map = (Map<?, ?>) current;
            return map.containsKey(wanted) ? map.get(wanted) : MISSING;
        }
        if (current instanceof List<?>) {
            List<?> list = (List<?>) current;
            int position = -1;
            if (segment.isPosition()) {
                position = (Integer) key;
            } else if (key instanceof String) {
                position = ReferencePaths.indexOf((String) key);
            }
            return position >= 0 && position < list.size() ? list.get(position) : MISSING;
        }
        return MISSING;
    }

    Object inputAt(List<Segment> segments) {
        Object current = input;
        for (Segment segment : segments) {
            current = child(current, segment);
        }
        return current;
    }

    /**
     * The place a rule is called from.
     *
     * <p>Thread safety: immutable when the keys of the items are.
     *
     * @param ruleKey the rule key of the list that holds the rule; empty for an {@code after} rule
     * @param items what the stars of the rule key stand for in this call, in order
     */
    public record RulePlace(String ruleKey, List<Segment> items) {

        /** Copies the items, so a later change to the given list does not show. */
        public RulePlace {
            items = List.copyOf(items);
        }
    }

    /**
     * One step of a path: a map key, or the position of a list item.
     *
     * <p>Thread safety: immutable when the key is.
     *
     * @param key the map key, which may be null, or the position as an {@link Integer}
     * @param isPosition true when the key is a list position
     */
    public record Segment(Object key, boolean isPosition) {
    }

    /** The field values as one rule call sees them. */
    private final class View implements FieldValues {

        private final ValidationRule rule;
        private final RulePlace place;

        View(ValidationRule rule, RulePlace place) {
            this.rule = rule;
            this.place = place;
        }

        @Override
        public String ruleKey() {
            return place.ruleKey();
        }

        @Override
        public boolean has(String path) {
            return inputAt(field(path)) != MISSING;
        }

        @Override
        public Object get(String path) {
            Object value = inputAt(field(path));
            return value == MISSING ? null : value;
        }

        @Override
        public boolean hasCast(String path) {
            return castHas(field(path));
        }

        @Override
        public Object getCast(String path) {
            return castGet(field(path));
        }

        // Every method fills the stars first, so a mistake is refused before a read or a cast.
        private List<Segment> field(String path) {
            return fillStars(rule, path, place.items());
        }
    }
}

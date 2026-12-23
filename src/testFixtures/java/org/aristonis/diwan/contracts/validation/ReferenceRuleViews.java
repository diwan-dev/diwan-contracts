// --- about start ---
// desc: Test-only base of ReferenceValidator: what a rule is handed around its call, the input
// view with its stars and the cast view included.
// outline: ReferenceRuleViews, callWithValue, callWithoutValue, callAware, attachCasts,
// readsInput, inputValues, fillStars, starItems, Segment, View, Input
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The views that {@link ReferenceValidator} hands to a rule, and the calls that hand them over.
 *
 * <p>It is a class of its own only to keep the validator small: its protected steps are steps of
 * the validator, and a subclass of the validator overrides them in the same way.
 *
 * <p>Thread safety: not thread safe; it belongs to one validator.
 */
public abstract class ReferenceRuleViews {

    private static final Object MISSING = new Object();

    /** The read-only copy of the data, with text keys. */
    final Map<String, Object> data;

    /** The data with its map keys as given, which the copy in {@code data} turns into text. */
    final Map<String, Object> input;

    /** What the stars stand for in the rule call being made. */
    List<Segment> currentItems = Collections.emptyList();

    private final CastValues view = new View();
    // For each list that reaches a path, what the stars of its rule key stand for there.
    private final Map<String, List<List<Segment>>> itemsByPath = new HashMap<>();

    @SuppressWarnings("unchecked")
    ReferenceRuleViews(Map<String, Object> data, Object input) {
        this.data = data;
        this.input = (Map<String, Object>) input;
    }

    /**
     * Answers {@link CastValues#has}.
     *
     * @param path the concrete field path
     * @return true if the path has a value to read
     */
    protected abstract boolean castHas(String path);

    /**
     * Answers {@link CastValues#get}.
     *
     * @param path the concrete field path
     * @return the value at the path
     */
    protected abstract Object castGet(String path);

    void callWithValue(ValidationRule rule, String path, Object value,
            Failures failures) {
        if (readsInput(rule)) {
            ((FieldAwareRule) rule)
                    .validate(path, value, inputValues(currentItems), failures);
        } else {
            rule.validate(path, value, failures);
        }
    }

    void callWithoutValue(ValidationRule rule, String path, Failures failures) {
        if (readsInput(rule)) {
            ((FieldAwareRule) rule)
                    .validateMissing(path, inputValues(currentItems), failures);
        } else {
            rule.validateMissing(path, failures);
        }
    }

    void callAware(ValidationRule rule) {
        if (rule instanceof DataAwareRule) {
            ((DataAwareRule) rule).setData(data);
        }
        attachCasts(rule);
    }

    /** Gives a cast-aware rule the view of the cast values; a type rule never gets it. */
    protected void attachCasts(ValidationRule rule) {
        if (rule instanceof CastAwareRule && !(rule instanceof TypeRule<?>)) {
            ((CastAwareRule) rule).setCasts(view);
        }
    }

    void noteItems(String path, List<Segment> items) {
        itemsByPath.computeIfAbsent(path, key -> new ArrayList<>()).add(items);
    }

    // Lines up with the declaring rules of a path: one entry for each rule, in the same order.
    List<List<Segment>> declaringItems(String path, List<ValidationRule> current,
            List<List<ValidationRule>> lists) {
        List<List<Segment>> items = new ArrayList<>();
        boolean isIndexed = false;
        for (int i = 0; i < lists.size(); i++) {
            isIndexed |= lists.get(i) == current;
            items.addAll(Collections.nCopies(lists.get(i).size(), itemsByPath.get(path).get(i)));
        }
        if (!isIndexed) {
            items.addAll(Collections.nCopies(current.size(), currentItems));
        }
        return items;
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
    protected boolean readsInput(ValidationRule rule) {
        return rule instanceof FieldAwareRule && !(rule instanceof TypeRule<?>);
    }

    /**
     * Builds the view of the input for one rule call.
     *
     * @param items what the stars of the rule key stand for in this call, in order
     * @return a view of the input values
     */
    protected InputValues inputValues(List<Segment> items) {
        return new Input(items);
    }

    /**
     * Splits an asked path and puts the items of the current call in place of its stars.
     *
     * @param path the asked path
     * @param items what the stars of the rule key stand for, in order
     * @return the segments that name one field
     * @throws NullPointerException if {@code path} is null
     * @throws IllegalArgumentException if a segment is empty or the path has more stars than
     *     {@code items} has entries
     */
    protected List<Segment> fillStars(String path, List<Segment> items) {
        Objects.requireNonNull(path, "path");
        List<Segment> filled = new ArrayList<>();
        int stars = 0;
        for (String part : path.split("\\.", -1)) {
            if (part.isEmpty()) {
                throw new IllegalArgumentException("Empty segment in the path \"" + path + "\"");
            }
            if (!"*".equals(part)) {
                filled.add(new Segment(part, false));
            } else if (stars < items.size()) {
                filled.add(items.get(stars++));
            } else {
                throw new IllegalArgumentException(
                        "More stars than the rule key in the path \"" + path + "\"");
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

    private Object inputAt(List<Segment> segments) {
        Object current = input;
        for (Segment segment : segments) {
            current = child(current, segment);
        }
        return current;
    }

    /** The view given to a cast-aware rule; each call goes to an overridable step. */
    private final class View implements CastValues {

        @Override
        public boolean has(String path) {
            return castHas(path);
        }

        @Override
        public Object get(String path) {
            return castGet(path);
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

    /** The input values as one rule call sees them. */
    private final class Input implements InputValues {

        private final List<Segment> items;

        Input(List<Segment> items) {
            this.items = items;
        }

        @Override
        public boolean has(String path) {
            return inputAt(fillStars(path, items)) != MISSING;
        }

        @Override
        public Object get(String path) {
            Object value = inputAt(fillStars(path, items));
            return value == MISSING ? null : value;
        }
    }
}

// --- about start ---
// desc: Test-only hostile ValidationErrors that hands out live mutable lists on purpose.
// outline: LiveListErrors, live
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A deliberately broken ValidationErrors used only by tests: it returns live lists that a test
 * can change after construction, to prove that a consumer copies what it receives.
 *
 * <p>Thread safety: not thread safe; it is mutable on purpose.
 */
class LiveListErrors implements ValidationErrors {

    private final List<ValidationError> live;
    private final Map<String, List<ValidationError>> liveMap = new LinkedHashMap<>();

    /**
     * Creates the hostile result from the given errors.
     *
     * @param errors the errors in record order; copied into the live list
     */
    LiveListErrors(List<ValidationError> errors) {
        Objects.requireNonNull(errors, "errors");
        this.live = new ArrayList<>(errors);
        for (ValidationError error : errors) {
            liveMap.computeIfAbsent(error.field(), key -> new ArrayList<>()).add(error);
        }
    }

    /**
     * Returns the live list that {@link #all()} hands out.
     *
     * @return the mutable list of all errors; never null
     */
    List<ValidationError> live() {
        return live;
    }

    @Override
    public FieldErrors field(String name) {
        Objects.requireNonNull(name, "name");
        List<ValidationError> list = liveMap.computeIfAbsent(name, key -> new ArrayList<>());
        return new LiveField(list);
    }

    @Override
    public boolean has(String name) {
        return liveMap.containsKey(name);
    }

    @Override
    public Set<String> fields() {
        return liveMap.keySet();
    }

    @Override
    public List<ValidationError> all() {
        return live;
    }

    @Override
    public boolean isEmpty() {
        return live.isEmpty();
    }

    @Override
    public int count() {
        return live.size();
    }

    @Override
    public Map<String, List<ValidationError>> toMap() {
        return liveMap;
    }

    @Override
    public String toString() {
        return "LiveListErrors{fields=" + liveMap.size() + ", errors=" + live.size() + "}";
    }

    private static final class LiveField implements FieldErrors {

        private final List<ValidationError> list;

        LiveField(List<ValidationError> list) {
            this.list = list;
        }

        @Override
        public Optional<ValidationError> rule(String ruleName) {
            for (ValidationError error : list) {
                if (error.rule().ruleName().equals(ruleName)) {
                    return Optional.of(error);
                }
            }
            return Optional.empty();
        }

        @Override
        public List<String> rules() {
            List<String> names = new ArrayList<>();
            for (ValidationError error : list) {
                if (!names.contains(error.rule().ruleName())) {
                    names.add(error.rule().ruleName());
                }
            }
            return names;
        }

        @Override
        public Optional<ValidationError> first() {
            return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
        }

        @Override
        public List<ValidationError> all() {
            return list;
        }

        @Override
        public String toString() {
            return "LiveField{errors=" + list.size() + "}";
        }
    }
}

// --- about start ---
// desc: Test-only cast state of one ReferenceValidator run: each rule list's outcome by path,
//   and the first throw of a cast made on demand.
// outline: ReferenceCast, stored, store, fault, noteFault, Outcome, Held
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;

/**
 * Keeps what the casts of one run produced, so that a rule list casts a path at most once.
 *
 * <p>Thread safety: not thread safe; one validator owns one instance.
 */
final class ReferenceCast {

    // By identity: two keys may hold equal lists, and each list casts for itself.
    private final Map<List<ValidationRule>, Map<String, Outcome>> outcomes =
            new IdentityHashMap<>();
    private Throwable fault;

    /**
     * Reads the outcome of an earlier cast.
     *
     * @param list the rule list
     * @param path the concrete data path
     * @return the outcome, null when the list has not cast the path
     */
    Outcome stored(List<ValidationRule> list, String path) {
        Map<String, Outcome> byPath = outcomes.get(list);
        return byPath == null ? null : byPath.get(path);
    }

    /**
     * Keeps the outcome of a cast that returned.
     *
     * @param list the rule list
     * @param path the concrete data path
     * @param outcome the outcome of the cast
     */
    void store(List<ValidationRule> list, String path, Outcome outcome) {
        outcomes.computeIfAbsent(list, key -> new HashMap<>()).put(path, outcome);
    }

    /**
     * Returns the throw that has to end the run.
     *
     * @return the first throw of a cast made on demand, null when none threw
     */
    Throwable fault() {
        return fault;
    }

    /**
     * Keeps a throw of a cast made on demand, unless an earlier one is already kept.
     *
     * @param thrown the object the cast threw
     */
    void noteFault(Throwable thrown) {
        if (fault == null) {
            fault = thrown;
        }
    }

    /** One held failure; the key is null for a failure without one. */
    private record Held(String attribute, String message, String messageKey,
            Map<String, String> parameters) {
    }

    /**
     * One cast of one path, and the sink that holds its failures until the turn of the type rule.
     */
    static final class Outcome implements Failures {

        private final String path;
        private final List<Held> held = new ArrayList<>();
        private boolean failed;
        private Object value;

        Outcome(String path) {
            this.path = path;
        }

        @Override
        public void fail(String message) {
            fail(path, message);
        }

        @Override
        public void fail(String attribute, String message) {
            // Set before the checks: a rule that catches their throw has still called fail.
            failed = true;
            Objects.requireNonNull(attribute, "attribute");
            Objects.requireNonNull(message, "message");
            if (message.isEmpty()) {
                throw new DiwanContractsMessageEmptyException(attribute);
            }
            held.add(new Held(attribute, message, null, Collections.emptyMap()));
        }

        @Override
        public void fail(String message, String messageKey, Map<String, String> parameters) {
            fail(path, message, messageKey, parameters);
        }

        @Override
        public void fail(String attribute, String message, String messageKey,
                Map<String, String> parameters) {
            // Set before the checks, as in the two-argument method.
            failed = true;
            Objects.requireNonNull(attribute, "attribute");
            Objects.requireNonNull(message, "message");
            Objects.requireNonNull(messageKey, "messageKey");
            Objects.requireNonNull(parameters, "parameters");
            if (messageKey.isEmpty()) {
                throw new IllegalArgumentException("messageKey must not be empty");
            }
            if (message.isEmpty()) {
                throw new DiwanContractsMessageEmptyException(attribute);
            }
            // Copied at the call: the rule may change its map before the turn of the type rule.
            Map<String, String> copy = new LinkedHashMap<>(parameters);
            copy.forEach((name, parameter) -> {
                Objects.requireNonNull(name, "parameter name");
                Objects.requireNonNull(parameter, "parameter value");
            });
            held.add(new Held(attribute, message, messageKey, Collections.unmodifiableMap(copy)));
        }

        boolean failed() {
            return failed;
        }

        Object value() {
            return value;
        }

        void value(Object cast) {
            value = cast;
        }

        void replay(Failures sink) {
            for (Held failure : held) {
                if (failure.messageKey() == null) {
                    sink.fail(failure.attribute(), failure.message());
                } else {
                    sink.fail(failure.attribute(), failure.message(), failure.messageKey(),
                            failure.parameters());
                }
            }
        }
    }
}

// --- about start ---
// desc: Test-only Factory whose validator runs nothing and never reports a failure.
// outline: NoOpFactory, make, NoOpValidator, fails, validated, sometimes, after,
// stopOnFirstFailure
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.aristonis.diwan.contracts.support.InMemoryMessageBag;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceErrors;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * A test-only {@link Factory} that builds validators which never fail and hold no data.
 *
 * <p>Thread safety: stateless; safe to share between threads.
 */
final class NoOpFactory implements Factory {

    /**
     * Builds a validator that reports every input as valid.
     *
     * @param data the input, ignored
     * @param rules the rules, ignored
     * @return a validator with no errors, no failures and an empty message bag
     */
    @Override
    public Validator make(Map<String, Object> data, Map<String, List<ValidationRule>> rules) {
        return new NoOpValidator();
    }

    /**
     * A test-only {@link Validator} that runs no rule and reports every check as passed.
     *
     * <p>Thread safety: stateless apart from its own empty message bag; one thread at a time.
     */
    private static final class NoOpValidator implements Validator {

        private final InMemoryMessageBag bag = new InMemoryMessageBag();

        @Override
        public boolean fails() {
            return false;
        }

        @Override
        public Map<String, Object> validate() {
            return validated();
        }

        @Override
        public Map<String, Object> validated() {
            return Collections.emptyMap();
        }

        @Override
        public Map<String, List<ValidationRule>> failed() {
            return Collections.emptyMap();
        }

        @Override
        public Validator sometimes(
                String attribute,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            return this;
        }

        @Override
        public Validator sometimes(
                Collection<String> attributes,
                List<ValidationRule> rules,
                Predicate<Map<String, Object>> condition) {
            return this;
        }

        @Override
        public Validator after(ValidationRule rule) {
            return this;
        }

        @Override
        public Validator stopOnFirstFailure() {
            return this;
        }

        @Override
        public ValidationErrors errors() {
            return ReferenceErrors.empty();
        }

        @Override
        public MessageBag getMessageBag() {
            return bag;
        }
    }
}

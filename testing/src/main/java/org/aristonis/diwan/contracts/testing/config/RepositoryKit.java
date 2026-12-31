// --- about start ---
// desc: What the repository check families share: the write name group, the check and
// fresh-repository helpers, a map builder and a value of a type no repository accepts.
// outline: RepositoryKit, check, fresh, pairs, Custom
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The helpers that every repository check class shares, such as {@link RepositoryHasChecks},
 * {@link RepositorySetChecks}, {@link RepositoryViewChecks} and
 * {@link RepositoryConcurrencyChecks}.
 *
 * <p>The check names keep the group of their family and never change once shipped.
 */
final class RepositoryKit {

    /** The prefix of every check name of the write rules. */
    static final String GROUP = "repository.write.";

    /** The key under which the checks store a list. */
    static final String SERVERS = "servers";

    /** The text that a {@link Custom} value reports. */
    static final String INVALID_TEXT = "unsupported-element";

    private RepositoryKit() {}

    /** A value of a type the repository does not accept. */
    static final class Custom {
        @Override
        public String toString() {
            return INVALID_TEXT;
        }
    }

    /**
     * Names a check of the write rules.
     *
     * @param rule the rule name that follows the group prefix
     * @param body the check body
     * @return the check named {@code repository.write.<rule>}
     */
    static ContractCheck check(String rule, Runnable body) {
        return check(GROUP, rule, body);
    }

    /**
     * Names a check of any repository family.
     *
     * @param group the family prefix, ending in a dot, such as {@code repository.view.}
     * @param rule the rule name that follows the group prefix
     * @param body the check body
     * @return the check named {@code group + rule}
     */
    static ContractCheck check(String group, String rule, Runnable body) {
        return new ContractCheck(group + rule, body);
    }

    /**
     * Builds a fresh repository from the factory.
     *
     * @param factory the implementation's supplier of a fresh, empty repository
     * @return the new repository; never null
     */
    static ConfigRepository fresh(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = factory.get();
        if (repository == null) {
            Verify.fail("the factory returned null instead of a repository");
        }
        return repository;
    }

    /**
     * Builds an insertion-ordered map from alternating keys and values.
     *
     * @param keysAndValues alternating string keys and their values
     * @return the new map
     */
    static Map<String, Object> pairs(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index < keysAndValues.length; index += 2) {
            map.put((String) keysAndValues[index], keysAndValues[index + 1]);
        }
        return map;
    }
}

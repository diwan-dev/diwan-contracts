// --- about start ---
// desc: The config source with no names that the kit hands to a ConfigFile under test.
// outline: EmptyConfigEnv, get, keys, toString
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.config.ConfigKeys;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;

/**
 * A source that holds no name at all: the env a {@code ConfigFile} gets from the kit.
 *
 * <p>A correct {@code ConfigFile} builds its whole tree from defaults when the env is empty, so a
 * file that reads a name without a default shows itself here. The source still checks every key
 * and prefix the way the contract asks, so a malformed one fails with {@code
 * CONFIG_KEY_MALFORMED}.
 */
final class EmptyConfigEnv implements ConfigSource {

    /**
     * Returns nothing for a well-formed key.
     *
     * @param key the key to look up; not null
     * @return an empty optional, always
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code
     *     CONFIG_KEY_MALFORMED} if {@code key} is empty or has an empty segment
     */
    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(key, maxKeyDepth());
        return Optional.empty();
    }

    /**
     * Returns no child name for a well-formed prefix.
     *
     * @param prefix the prefix to list below; not null, and empty for the top level
     * @return an empty unmodifiable set, always
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code
     *     CONFIG_KEY_MALFORMED} if {@code prefix} is not empty and has an empty segment
     */
    @Override
    public Set<String> keys(String prefix) {
        ConfigKeys.requirePrefix(prefix, maxKeyDepth());
        return Collections.emptySet();
    }

    /**
     * Describes the source without any value.
     *
     * @return a fixed text
     */
    @Override
    public String toString() {
        return "EmptyConfigEnv";
    }
}

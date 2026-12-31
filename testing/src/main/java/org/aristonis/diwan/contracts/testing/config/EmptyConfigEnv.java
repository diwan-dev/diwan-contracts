// --- about start ---
// desc: The config source with no names that the kit hands to a ConfigFile under test, and the
// branches it narrows to with snapshot; each branch keeps its prefix and checks keys by contract.
// outline: EmptyConfigEnv, prefix, get, keys, snapshot, toString
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.Collections;
import java.util.Objects;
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
 * CONFIG_KEY_MALFORMED}. A snapshot of it keeps the full path of its branch, so an error names the
 * full key.
 */
final class EmptyConfigEnv implements ConfigSource {

    private final String prefix;

    EmptyConfigEnv() {
        this("");
    }

    private EmptyConfigEnv(String prefix) {
        this.prefix = prefix;
    }

    /**
     * Returns the full path of this branch, empty for the root.
     *
     * @return the dot-separated path of the branch; never {@code null}
     */
    @Override
    public String prefix() {
        return prefix;
    }

    /**
     * Returns nothing for a well-formed key.
     *
     * @param key the key to look up, relative to {@link #prefix()}; not null
     * @return an empty optional, always
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code
     *     CONFIG_KEY_MALFORMED} if the full key is empty or has an empty segment
     */
    @Override
    public Optional<String> get(String key) {
        ConfigKeys.requireKey(ConfigKeys.join(prefix, key), maxKeyDepth());
        return Optional.empty();
    }

    /**
     * Returns no child name for a well-formed prefix.
     *
     * @param prefix the prefix to list below, relative to {@link #prefix()}; not null, and empty
     *     for this level
     * @return an empty unmodifiable set, always
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code
     *     CONFIG_KEY_MALFORMED} if the full prefix is not empty and has an empty segment
     */
    @Override
    public Set<String> keys(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        ConfigKeys.requirePrefix(ConfigKeys.joinPrefix(this.prefix, prefix), maxKeyDepth());
        return Collections.emptySet();
    }

    /**
     * Returns an empty source over a branch of this one.
     *
     * @param prefix the branch to narrow to, relative to {@link #prefix()}; not null
     * @return an empty source whose {@link #prefix()} is the full path of the branch
     * @throws NullPointerException if {@code prefix} is {@code null}
     * @throws DiwanContractsConfigKeyMalformedException with code {@code
     *     CONFIG_KEY_MALFORMED} if the full prefix is not empty and has an empty segment
     */
    @Override
    public ConfigSource snapshot(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        String branch = ConfigKeys.joinPrefix(this.prefix, prefix);
        ConfigKeys.requirePrefix(branch, maxKeyDepth());
        return new EmptyConfigEnv(branch);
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

// --- about start ---
// desc: The config error CONFIG_KEYS_CLASH, built from its context values.
// outline: DiwanContractsConfigKeysClashException(String key, String otherKey)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for two keys of a bulk write that lie on one path.
 *
 * <p>It carries the code {@code CONFIG_KEYS_CLASH}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigKeysClashException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for two keys of a bulk write that lie on one path.
     *
     * @param key the first key
     * @param otherKey the key it clashes with
     * @throws NullPointerException if {@code key} or {@code otherKey} is {@code null}
     */
    public DiwanContractsConfigKeysClashException(String key, String otherKey) {
        super(
                DiwanContractsErrorCode.CONFIG_KEYS_CLASH,
                "Configuration keys clash: " + Objects.requireNonNull(key, "key")
                        + " and " + Objects.requireNonNull(otherKey, "otherKey"),
                context("key", key, "otherKey", otherKey));
    }
}

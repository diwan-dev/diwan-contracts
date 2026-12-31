// --- about start ---
// desc: The config error CONFIG_KEY_MISSING, built from its context values.
// outline: DiwanContractsConfigKeyMissingException(String key)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a required key that is missing or holds a stored null.
 *
 * <p>It carries the code {@code CONFIG_KEY_MISSING}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigKeyMissingException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a required key that is missing or holds a stored null.
     *
     * @param key the requested key
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public DiwanContractsConfigKeyMissingException(String key) {
        super(
                DiwanContractsErrorCode.CONFIG_KEY_MISSING,
                "Required configuration key is missing: " + Objects.requireNonNull(key, "key"),
                context("key", key));
    }
}

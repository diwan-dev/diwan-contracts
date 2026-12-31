// --- about start ---
// desc: The config error CONFIG_KEY_MALFORMED, built from its context values.
// outline: DiwanContractsConfigKeyMalformedException(String key)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a key that is empty or has an empty segment.
 *
 * <p>It carries the code {@code CONFIG_KEY_MALFORMED}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigKeyMalformedException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a key that is empty or has an empty segment.
     *
     * @param key the malformed key, or the prefix of a prefix read
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public DiwanContractsConfigKeyMalformedException(String key) {
        super(
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED,
                "Configuration key is malformed: " + Objects.requireNonNull(key, "key"),
                context("key", key));
    }
}

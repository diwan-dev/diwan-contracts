// --- about start ---
// desc: The config error CONFIG_VALUE_INVALID, built from its context values.
// outline: DiwanContractsConfigValueInvalidException(String key, Class<?> type)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a stored value that cannot be converted to the asked type.
 *
 * <p>It carries the code {@code CONFIG_VALUE_INVALID}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigValueInvalidException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a stored value that cannot be converted to the asked type.
     *
     * @param key the key that was read
     * @param type the asked type
     * @throws NullPointerException if {@code key} or {@code type} is {@code null}
     */
    public DiwanContractsConfigValueInvalidException(String key, Class<?> type) {
        super(
                DiwanContractsErrorCode.CONFIG_VALUE_INVALID,
                "Configuration value of key " + Objects.requireNonNull(key, "key")
                        + " cannot be converted to "
                        + Objects.requireNonNull(type, "type").getName(),
                context("key", key, "type", type.getName()));
    }
}

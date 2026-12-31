// --- about start ---
// desc: The config error CONFIG_SET_CONFLICT, built from its context values.
// outline: DiwanContractsConfigSetConflictException(String key)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a write that collides with the stored state.
 *
 * <p>It carries the code {@code CONFIG_SET_CONFLICT}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigSetConflictException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a write that collides with the stored state.
     *
     * @param key the key that was written
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public DiwanContractsConfigSetConflictException(String key) {
        super(
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                "Configuration write conflicts with the stored state at key: "
                        + Objects.requireNonNull(key, "key"),
                context("key", key));
    }
}

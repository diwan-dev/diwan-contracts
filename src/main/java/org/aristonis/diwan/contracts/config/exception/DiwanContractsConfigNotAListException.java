// --- about start ---
// desc: The config error CONFIG_NOT_A_LIST, built from its context values.
// outline: DiwanContractsConfigNotAListException(String key)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a key that does not hold a list where a list is needed.
 *
 * <p>It carries the code {@code CONFIG_NOT_A_LIST}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigNotAListException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a key that does not hold a list where a list is needed.
     *
     * @param key the key of the list
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public DiwanContractsConfigNotAListException(String key) {
        super(
                DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                "Configuration key does not hold a list: " + Objects.requireNonNull(key, "key"),
                context("key", key));
    }
}

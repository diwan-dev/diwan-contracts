// --- about start ---
// desc: The config error CONFIG_UNSUPPORTED_VALUE, built from its context values.
// outline: DiwanContractsConfigUnsupportedValueException(String key, String valueTypeName)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a write of a value outside the accepted set.
 *
 * <p>It carries the code {@code CONFIG_UNSUPPORTED_VALUE}. The message and the context name a key
 * or a class name and never a value.
 */
public final class DiwanContractsConfigUnsupportedValueException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a write of a value outside the accepted set.
     *
     * @param key the key that was written
     * @param valueTypeName the class name of the value, or the text {@code null} for a null list
     *     element
     * @throws NullPointerException if {@code key} or {@code valueTypeName} is {@code null}
     */
    public DiwanContractsConfigUnsupportedValueException(String key, String valueTypeName) {
        super(
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                "Configuration value of key " + Objects.requireNonNull(key, "key")
                        + " has an unsupported type: "
                        + Objects.requireNonNull(valueTypeName, "valueTypeName"),
                context("key", key, "type", valueTypeName));
    }
}

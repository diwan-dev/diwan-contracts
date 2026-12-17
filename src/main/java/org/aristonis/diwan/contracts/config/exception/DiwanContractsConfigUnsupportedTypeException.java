// --- about start ---
// desc: The config error CONFIG_UNSUPPORTED_TYPE, built from its context values.
// outline: DiwanContractsConfigUnsupportedTypeException(Class<?> type)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a typed read of a class outside the supported set.
 *
 * <p>It carries the code {@code CONFIG_UNSUPPORTED_TYPE}. The message and the context name a key
 * or a class name and never a value.
 */
public final class DiwanContractsConfigUnsupportedTypeException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for a typed read of a class outside the supported set.
     *
     * @param type the asked type
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public DiwanContractsConfigUnsupportedTypeException(Class<?> type) {
        super(
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE,
                "Configuration type is not supported: "
                        + Objects.requireNonNull(type, "type").getName(),
                context("type", type.getName()));
    }
}

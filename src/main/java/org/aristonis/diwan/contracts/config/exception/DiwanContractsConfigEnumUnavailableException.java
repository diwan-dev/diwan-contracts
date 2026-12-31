// --- about start ---
// desc: The config error CONFIG_ENUM_UNAVAILABLE, built from its context values.
// outline: DiwanContractsConfigEnumUnavailableException(Class<?> type)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for an enum type whose constants cannot be listed.
 *
 * <p>It carries the code {@code CONFIG_ENUM_UNAVAILABLE}. The message and the context name a key
 * or a class name and never a value.
 */
public final class DiwanContractsConfigEnumUnavailableException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for an enum type whose constants cannot be listed.
     *
     * @param type the enum type
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public DiwanContractsConfigEnumUnavailableException(Class<?> type) {
        super(
                DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE,
                "Configuration enum constants are not available: "
                        + Objects.requireNonNull(type, "type").getName(),
                context("type", type.getName()));
    }
}

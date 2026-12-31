// --- about start ---
// desc: The config error CONFIG_ENUM_AMBIGUOUS, built from its context values.
// outline: DiwanContractsConfigEnumAmbiguousException(Class<?> type)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for an enum type with two constants that differ only by letter case.
 *
 * <p>It carries the code {@code CONFIG_ENUM_AMBIGUOUS}. The message and the context name a key or
 * a class name and never a value.
 */
public final class DiwanContractsConfigEnumAmbiguousException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the error for an enum type with two constants that differ only by letter case.
     *
     * @param type the enum type
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public DiwanContractsConfigEnumAmbiguousException(Class<?> type) {
        super(
                DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS,
                "Configuration enum type is ambiguous by letter case: "
                        + Objects.requireNonNull(type, "type").getName(),
                context("type", type.getName()));
    }
}

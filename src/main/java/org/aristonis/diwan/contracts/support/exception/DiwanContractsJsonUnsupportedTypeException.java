// --- about start ---
// desc: The error for a value whose type the JSON encoder cannot write.
// outline: DiwanContractsJsonUnsupportedTypeException(Class)
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;

/**
 * The error for a value whose type the JSON encoder cannot write.
 *
 * <p>Its code is {@code JSON_UNSUPPORTED_TYPE}. The context holds the key {@code type}, the class
 * name of the value. The message names the class and never the value.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsJsonUnsupportedTypeException
        extends DiwanContractsJsonEncodingException {

    private static final long serialVersionUID = 1L;

    private static final String TYPE = "type";

    /**
     * Creates the error for a value whose type the encoder cannot write.
     *
     * @param type the class of the value
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public DiwanContractsJsonUnsupportedTypeException(Class<?> type) {
        this(Objects.requireNonNull(type, TYPE).getName());
    }

    private DiwanContractsJsonUnsupportedTypeException(String typeName) {
        super(
                DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE,
                "A value of this type cannot be written as JSON: " + typeName,
                context(TYPE, typeName));
    }
}

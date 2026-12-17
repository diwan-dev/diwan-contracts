// --- about start ---
// desc: The error for a map key that is not a string or is null.
// outline: DiwanContractsJsonKeyNotStringException
// --- about end ---
package org.aristonis.diwan.contracts.support.exception;

import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;

/**
 * The error for a map key that is not a string.
 *
 * <p>Its code is {@code JSON_KEY_NOT_STRING}. The context holds the key {@code type}, the class
 * name of the key, or the text {@code null} for a {@code null} key. The message names the class
 * and never the key.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsJsonKeyNotStringException
        extends DiwanContractsJsonEncodingException {

    private static final long serialVersionUID = 1L;

    private static final String TYPE = "type";
    private static final String NULL_TEXT = "null";

    /**
     * Creates the error for a map key that is not a string.
     *
     * @param type the class of the key
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public DiwanContractsJsonKeyNotStringException(Class<?> type) {
        this(Objects.requireNonNull(type, TYPE).getName());
    }

    /** Creates the error for a {@code null} map key; the context type is the text {@code null}. */
    public DiwanContractsJsonKeyNotStringException() {
        this(NULL_TEXT);
    }

    private DiwanContractsJsonKeyNotStringException(String typeName) {
        super(
                DiwanContractsErrorCode.JSON_KEY_NOT_STRING,
                "A map key is not a string: " + typeName,
                context(TYPE, typeName));
    }
}

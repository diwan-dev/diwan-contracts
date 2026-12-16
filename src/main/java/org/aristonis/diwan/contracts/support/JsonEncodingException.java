// --- about start ---
// desc: The coded error the JSON encoder raises, built only through one factory per failure.
// outline: unsupportedType, notFinite, keyNotString, tooDeep, invalidText
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The error a JSON encoder raises on purpose when a value cannot be written as JSON.
 *
 * <p>Each {@code JSON_} code of {@link DiwanContractsErrorCode} has a static factory, so the
 * context keys and the value-free messages cannot drift between encoders. The factories are public
 * because the encoders of other packages raise the same errors.
 *
 * <p>A message and a context hold a class name, a depth or a fixed phrase, and never a value. A
 * class name is the result of {@link Class#getName()}. No cause is ever attached. The wording of a
 * message is not part of the contract: classify an error by {@link #errorCode()}.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share and to throw across threads.
 */
public final class JsonEncodingException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    private static final String TYPE = "type";
    private static final String DEPTH = "depth";
    private static final String LIMIT = "limit";
    private static final String NULL_TEXT = "null";

    private JsonEncodingException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }

    /**
     * Creates the error for a value whose type the encoder cannot write.
     *
     * @param type the class of the value
     * @return the error with code {@code JSON_UNSUPPORTED_TYPE}
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static JsonEncodingException unsupportedType(Class<?> type) {
        Objects.requireNonNull(type, TYPE);
        String typeName = type.getName();
        return new JsonEncodingException(
                DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE,
                "A value of this type cannot be written as JSON: " + typeName,
                context(TYPE, typeName));
    }

    /**
     * Creates the error for a floating-point value that is NaN or infinite.
     *
     * @return the error with code {@code JSON_NOT_FINITE} and an empty context
     */
    public static JsonEncodingException notFinite() {
        return new JsonEncodingException(
                DiwanContractsErrorCode.JSON_NOT_FINITE,
                "A floating-point value is NaN or infinite",
                Collections.<String, Object>emptyMap());
    }

    /**
     * Creates the error for a map key that is not a string.
     *
     * @param type the class of the key
     * @return the error with code {@code JSON_KEY_NOT_STRING}
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static JsonEncodingException keyNotString(Class<?> type) {
        Objects.requireNonNull(type, TYPE);
        return keyNotStringNamed(type.getName());
    }

    /**
     * Creates the error for a map key that is {@code null}.
     *
     * @return the error with code {@code JSON_KEY_NOT_STRING} and the text {@code null} as the
     *     context type
     */
    public static JsonEncodingException keyNotString() {
        return keyNotStringNamed(NULL_TEXT);
    }

    /**
     * Creates the error for a value nested deeper than the limit of the encoder.
     *
     * @param limit the nesting limit the encoder uses, its {@code maxDepth()}
     * @param depth the nesting level of the first refused level, at least {@code limit + 1}
     * @return the error with code {@code JSON_TOO_DEEP}, naming the limit and the depth
     */
    public static JsonEncodingException tooDeep(int limit, int depth) {
        return new JsonEncodingException(
                DiwanContractsErrorCode.JSON_TOO_DEEP,
                "A value is nested deeper than the limit of " + limit + " levels",
                context(DEPTH, depth, LIMIT, limit));
    }

    /**
     * Creates the error for a string or map key that holds a lone or reversed UTF-16 surrogate.
     *
     * @return the error with code {@code JSON_INVALID_TEXT} and an empty context
     */
    public static JsonEncodingException invalidText() {
        return new JsonEncodingException(
                DiwanContractsErrorCode.JSON_INVALID_TEXT,
                "A string holds a lone or reversed UTF-16 surrogate",
                Collections.<String, Object>emptyMap());
    }

    private static JsonEncodingException keyNotStringNamed(String typeName) {
        return new JsonEncodingException(
                DiwanContractsErrorCode.JSON_KEY_NOT_STRING,
                "A map key is not a string: " + typeName,
                context(TYPE, typeName));
    }
}

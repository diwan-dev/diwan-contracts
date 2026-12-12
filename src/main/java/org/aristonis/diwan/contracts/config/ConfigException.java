// --- about start ---
// desc: The coded error of the config area, built only through one static factory per code.
// outline: keyMissing, valueInvalid, notAList, setConflict, unsupportedType, unsupportedValue,
// keyMalformed, keysClash, enumAmbiguous, enumUnavailable
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.DiwanContractsException;

/**
 * The error a configuration read or write raises on purpose.
 *
 * <p>Each {@link DiwanContractsErrorCode} of the {@code CONFIG_} family has one static factory, so
 * the context keys and the value-free messages cannot drift between implementations. The factories
 * are public because the implementations of the config contracts in other packages raise the same
 * errors.
 *
 * <p>The message and the context name a key or a class name and never a value. No cause is ever
 * attached, because the text of a parse failure quotes its input. The wording of a message is not
 * part of the contract: classify an error by {@link #errorCode()}. A class name in a context is the
 * result of {@link Class#getName()}.
 *
 * <p>Every factory rejects a {@code null} argument with a {@link NullPointerException}.
 */
public final class ConfigException extends DiwanContractsException {

    private static final long serialVersionUID = 1L;

    private static final String KEY = "key";
    private static final String TYPE = "type";
    private static final String OTHER_KEY = "otherKey";

    private ConfigException(
            DiwanContractsErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }

    /**
     * Creates the error for a required key that is missing or holds a stored null.
     *
     * @param key the requested key
     * @return the error with code {@code CONFIG_KEY_MISSING}
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public static ConfigException keyMissing(String key) {
        Objects.requireNonNull(key, KEY);
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_KEY_MISSING,
                "Required configuration key is missing: " + key,
                context(KEY, key));
    }

    /**
     * Creates the error for a stored value that cannot be converted to the asked type.
     *
     * @param key the key that was read
     * @param type the asked type
     * @return the error with code {@code CONFIG_VALUE_INVALID}
     * @throws NullPointerException if {@code key} or {@code type} is {@code null}
     */
    public static ConfigException valueInvalid(String key, Class<?> type) {
        Objects.requireNonNull(key, KEY);
        Objects.requireNonNull(type, TYPE);
        String typeName = type.getName();
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_VALUE_INVALID,
                "Configuration value of key " + key + " cannot be converted to " + typeName,
                context(KEY, key, TYPE, typeName));
    }

    /**
     * Creates the error for a key that does not hold a list where a list is needed.
     *
     * @param key the key of the list
     * @return the error with code {@code CONFIG_NOT_A_LIST}
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public static ConfigException notAList(String key) {
        Objects.requireNonNull(key, KEY);
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                "Configuration key does not hold a list: " + key,
                context(KEY, key));
    }

    /**
     * Creates the error for a write that collides with the stored state.
     *
     * @param key the key that was written
     * @return the error with code {@code CONFIG_SET_CONFLICT}
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public static ConfigException setConflict(String key) {
        Objects.requireNonNull(key, KEY);
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                "Configuration write conflicts with the stored state at key: " + key,
                context(KEY, key));
    }

    /**
     * Creates the error for a typed read of a class outside the supported set.
     *
     * @param type the asked type
     * @return the error with code {@code CONFIG_UNSUPPORTED_TYPE}
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static ConfigException unsupportedType(Class<?> type) {
        Objects.requireNonNull(type, TYPE);
        String typeName = type.getName();
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE,
                "Configuration type is not supported: " + typeName,
                context(TYPE, typeName));
    }

    /**
     * Creates the error for a write of a value outside the accepted set.
     *
     * @param key the key that was written
     * @param valueTypeName the class name of the value, or the text {@code null} for a null list
     *     element
     * @return the error with code {@code CONFIG_UNSUPPORTED_VALUE}
     * @throws NullPointerException if {@code key} or {@code valueTypeName} is {@code null}
     */
    public static ConfigException unsupportedValue(String key, String valueTypeName) {
        Objects.requireNonNull(key, KEY);
        Objects.requireNonNull(valueTypeName, "valueTypeName");
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                "Configuration value of key " + key + " has an unsupported type: " + valueTypeName,
                context(KEY, key, TYPE, valueTypeName));
    }

    /**
     * Creates the error for a key that is empty or has an empty segment.
     *
     * @param key the malformed key, or the prefix of a prefix read
     * @return the error with code {@code CONFIG_KEY_MALFORMED}
     * @throws NullPointerException if {@code key} is {@code null}
     */
    public static ConfigException keyMalformed(String key) {
        Objects.requireNonNull(key, KEY);
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED,
                "Configuration key is malformed: " + key,
                context(KEY, key));
    }

    /**
     * Creates the error for two keys of a bulk write that lie on one path.
     *
     * @param key the first key
     * @param otherKey the key it clashes with
     * @return the error with code {@code CONFIG_KEYS_CLASH}
     * @throws NullPointerException if {@code key} or {@code otherKey} is {@code null}
     */
    public static ConfigException keysClash(String key, String otherKey) {
        Objects.requireNonNull(key, KEY);
        Objects.requireNonNull(otherKey, OTHER_KEY);
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_KEYS_CLASH,
                "Configuration keys clash: " + key + " and " + otherKey,
                context(KEY, key, OTHER_KEY, otherKey));
    }

    /**
     * Creates the error for an enum type with two constants that differ only by letter case.
     *
     * @param type the enum type
     * @return the error with code {@code CONFIG_ENUM_AMBIGUOUS}
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static ConfigException enumAmbiguous(Class<?> type) {
        Objects.requireNonNull(type, TYPE);
        String typeName = type.getName();
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS,
                "Configuration enum type is ambiguous by letter case: " + typeName,
                context(TYPE, typeName));
    }

    /**
     * Creates the error for an enum type whose constants cannot be listed.
     *
     * @param type the enum type
     * @return the error with code {@code CONFIG_ENUM_UNAVAILABLE}
     * @throws NullPointerException if {@code type} is {@code null}
     */
    public static ConfigException enumUnavailable(Class<?> type) {
        Objects.requireNonNull(type, TYPE);
        String typeName = type.getName();
        return new ConfigException(
                DiwanContractsErrorCode.CONFIG_ENUM_UNAVAILABLE,
                "Configuration enum constants are not available: " + typeName,
                context(TYPE, typeName));
    }

    private static Map<String, Object> context(String key, Object value) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put(key, value);
        return context;
    }

    private static Map<String, Object> context(
            String firstKey, Object firstValue, String secondKey, Object secondValue) {
        Map<String, Object> context = context(firstKey, firstValue);
        context.put(secondKey, secondValue);
        return context;
    }
}

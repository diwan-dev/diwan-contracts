// --- about start ---
// desc: The diwan.contracts error codes for configuration and contract misuse.
// outline: CONFIG_KEY_MISSING, CONFIG_VALUE_INVALID, CONFIG_NOT_A_LIST, CONFIG_SET_CONFLICT,
// CONFIG_UNSUPPORTED_TYPE, CONFIG_UNSUPPORTED_VALUE, CONFIG_KEY_MALFORMED, CONFIG_KEYS_CLASH,
// CONFIG_ENUM_AMBIGUOUS, CONFIG_ENUM_UNAVAILABLE, VALIDATION_FAILED, VALIDATION_ALREADY_RUN,
// VALIDATION_VERIFIER_UNAVAILABLE, MESSAGE_EMPTY,
// VALIDATION_RUN_IN_PROGRESS, JSON_UNSUPPORTED_TYPE, JSON_NOT_FINITE, JSON_KEY_NOT_STRING,
// JSON_TOO_DEEP, JSON_INVALID_TEXT, CONFIG_KEY_TOO_DEEP, VALIDATION_TYPE_RULE_DUPLICATE,
// VALIDATION_RULE_MISPLACED
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The error codes of the contracts package, in the {@code diwan.contracts} namespace.
 *
 * <p>The area word is part of each constant name, here {@code CONFIG_}, {@code VALIDATION_},
 * {@code MESSAGE_} and {@code JSON_}, because later areas append their own codes to this enum.
 * A shipped code changes or is removed only on purpose, as a BREAKING change, and a removed code
 * is never reused; new constants go last. Context keys name what a context entry holds; they
 * never carry a value.
 */
public enum DiwanContractsErrorCode implements ErrorCode {

    /**
     * A value was required and the key is missing or holds a stored null.
     *
     * <p>The context key {@code key} holds the requested key.
     */
    CONFIG_KEY_MISSING(ErrorKind.CONFIG, "key"),

    /**
     * A stored text or native value cannot be converted to the asked type, for example because of
     * its grammar, its range, an unknown enum name, a negative or non-ISO duration, or a number that
     * does not fit the type.
     *
     * <p>The context key {@code key} holds the key that was read; {@code type} holds the class name
     * of the asked type.
     */
    CONFIG_VALUE_INVALID(ErrorKind.CONFIG, "key", "type"),

    /**
     * A list was read or extended where the key does not hold a list: a single value, a stored null
     * or a map key, or indexed children with a gap, a non-canonical index or a non-numeric sibling.
     *
     * <p>The context key {@code key} holds the key of the list.
     */
    CONFIG_NOT_A_LIST(ErrorKind.CONFIG, "key"),

    /**
     * A write collides with the stored state: the key lies below a single value or a stored null,
     * or it is a list index that is larger than the size of the stored list, negative, not an
     * index or in a bad form such as {@code 01}.
     *
     * <p>The context key {@code key} holds the key that was written.
     */
    CONFIG_SET_CONFLICT(ErrorKind.CONFIG, "key"),

    /**
     * A typed read asked for a class outside the supported set, such as a list class.
     *
     * <p>The context key {@code type} holds the class name of the asked type.
     */
    CONFIG_UNSUPPORTED_TYPE(ErrorKind.USAGE, "type"),

    /**
     * A write was given a value outside the accepted set, such as a map, a custom object, a nested
     * list, a null list element or a non-finite double, or a key that lies below a list index,
     * because a list never holds a map.
     *
     * <p>The context key {@code key} holds the key that was written; {@code type} holds the class
     * name of the value, or {@code Map} for a key below a list index.
     */
    CONFIG_UNSUPPORTED_VALUE(ErrorKind.USAGE, "key", "type"),

    /**
     * A key is empty or has an empty segment.
     *
     * <p>The context key {@code key} holds the malformed key; for a prefix read it holds the
     * prefix.
     */
    CONFIG_KEY_MALFORMED(ErrorKind.USAGE, "key"),

    /**
     * A bulk write holds two keys on one path, where one is a prefix of the other.
     *
     * <p>The context key {@code key} holds the first key; {@code otherKey} holds the key it clashes
     * with.
     */
    CONFIG_KEYS_CLASH(ErrorKind.USAGE, "key", "otherKey"),

    /**
     * An enum type has two constants that differ only by letter case, so a text cannot pick one.
     *
     * <p>The context key {@code type} holds the class name of the enum type.
     */
    CONFIG_ENUM_AMBIGUOUS(ErrorKind.USAGE, "type"),

    /**
     * The constants of an enum type cannot be listed, because a shrinker removed the values method;
     * the context key {@code type} holds the class name of the enum type.
     */
    CONFIG_ENUM_UNAVAILABLE(ErrorKind.CONFIG, "type"),

    /**
     * Validation ran and at least one rule failed.
     *
     * <p>The context key {@code fieldCount} holds the number of fields with an error and
     * {@code errorCount} the total number of errors; the errors themselves are read from
     * {@code DiwanContractsValidationFailedException.errors()} and never appear in a message or
     * a context.
     */
    VALIDATION_FAILED(ErrorKind.DATA, "fieldCount", "errorCount"),

    /**
     * {@code sometimes}, {@code after} or {@code stopOnFirstFailure} was called on a validator
     * that has already run.
     */
    VALIDATION_ALREADY_RUN(ErrorKind.USAGE),

    /**
     * A verifier could not reach its source of compromised values, so it could not answer.
     * The error carries no cause and no address.
     */
    VALIDATION_VERIFIER_UNAVAILABLE(ErrorKind.TRANSIENT),

    /**
     * An empty message was given to a message bag.
     *
     * <p>The context key {@code key} holds the key it was meant for.
     */
    MESSAGE_EMPTY(ErrorKind.USAGE, "key"),

    /**
     * A result call was made while the validation run is in progress, or after a
     * {@link VirtualMachineError} ended the run before it finished.
     */
    VALIDATION_RUN_IN_PROGRESS(ErrorKind.USAGE),

    /**
     * A value given to the JSON encoder has a type it cannot write.
     *
     * <p>The context key {@code type} holds the class name of that value.
     */
    JSON_UNSUPPORTED_TYPE(ErrorKind.USAGE, "type"),

    /**
     * A floating-point value given to the JSON encoder is NaN or infinite, which JSON cannot hold.
     */
    JSON_NOT_FINITE(ErrorKind.USAGE),

    /**
     * A map given to the JSON encoder has a key that is not a string.
     *
     * <p>The context key {@code type} holds the class name of that key.
     */
    JSON_KEY_NOT_STRING(ErrorKind.USAGE, "type"),

    /**
     * A value given to the JSON encoder nests deeper than the limit of the encoder, its {@code
     * maxDepth()}, which is {@code DEFAULT_MAX_DEPTH} unless the encoder sets another.
     *
     * <p>The context key {@code depth} holds the nesting level of the first refused level, so at
     * least {@code limit + 1}. The context key {@code limit} holds the effective limit.
     */
    JSON_TOO_DEEP(ErrorKind.USAGE, "depth", "limit"),

    /**
     * A string or map key given to the JSON encoder holds a lone or reversed UTF-16 surrogate,
     * which JSON text cannot carry; nothing is substituted.
     */
    JSON_INVALID_TEXT(ErrorKind.USAGE),

    /**
     * A config key or prefix has more dot segments than the limit of the source or repository,
     * its {@code maxKeyDepth()}, which is {@code DEFAULT_MAX_KEY_DEPTH} (32) unless the
     * implementation sets another. {@code ConfigValues.copyTree} raises it too for a tree nested
     * deeper than its limit, where a list counts as one level.
     *
     * <p>The context key {@code depth} holds the segment count of the refused key, or for
     * {@code copyTree} the level of the first refused level. The context key {@code limit}
     * holds the limit in force. The key itself is not in the context, because a refused key can
     * be very long.
     */
    CONFIG_KEY_TOO_DEEP(ErrorKind.USAGE, "depth", "limit"),

    /**
     * A rule list given to {@code make} or {@code sometimes} holds two or more type rules, where
     * one at most is allowed.
     *
     * <p>The context is empty: like every validation error, it names no field.
     */
    VALIDATION_TYPE_RULE_DUPLICATE(ErrorKind.USAGE),

    /**
     * A rule cannot work where it was placed: it asks for a path with more stars than its rule
     * key, or it works on a field and was given to {@code after}.
     *
     * <p>The context key {@code rule} holds the rule name.
     */
    VALIDATION_RULE_MISPLACED(ErrorKind.USAGE, "rule");

    private static final String NAMESPACE = "diwan.contracts";

    private final ErrorKind kind;
    private final Set<String> contextKeys;

    DiwanContractsErrorCode(ErrorKind kind, String... contextKeys) {
        this.kind = kind;
        this.contextKeys = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(contextKeys)));
    }

    @Override
    public String namespace() {
        return NAMESPACE;
    }

    /**
     * Returns the constant name of this code.
     *
     * @return the constant name; never null
     */
    @Override
    public String caseName() {
        return name();
    }

    @Override
    public ErrorKind kind() {
        return kind;
    }

    @Override
    public Set<String> contextKeys() {
        return contextKeys;
    }
}

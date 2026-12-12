// --- about start ---
// desc: The diwan.contracts error codes for configuration and contract misuse.
// outline: CONFIG_KEY_MISSING, CONFIG_VALUE_INVALID, CONFIG_NOT_A_LIST, CONFIG_SET_CONFLICT,
// CONFIG_UNSUPPORTED_TYPE, CONFIG_UNSUPPORTED_VALUE, CONFIG_KEY_MALFORMED, CONFIG_KEYS_CLASH,
// CONFIG_ENUM_AMBIGUOUS, CONFIG_ENUM_UNAVAILABLE
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The error codes of the contracts package, in the {@code diwan.contracts} namespace.
 *
 * <p>The area word is part of each constant name, here {@code CONFIG_}, because later areas append
 * their own codes to this enum. A shipped code changes or is removed only on purpose, as a
 * BREAKING change, and a removed code is never reused; new constants go last. Context keys name
 * what a context entry holds; they never carry a value.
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
     * A write collides with the stored state: the key lies below a single value, or the key itself
     * has children.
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
     * list, a null list element or a non-finite double.
     *
     * <p>The context key {@code key} holds the key that was written; {@code type} holds the class
     * name of the value.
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
    CONFIG_ENUM_UNAVAILABLE(ErrorKind.CONFIG, "type");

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

// --- about start ---
// desc: Turns a stored text into the typed value a config read asks for, with value-free errors.
// outline: Target, targetOf, convert, equalsAsciiIgnoreCase, toInt, toLong, toDouble, toDuration
// --- about end ---
package org.aristonis.diwan.contracts.config;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumAmbiguousException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumUnavailableException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedTypeException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;

/**
 * Converts the stored text of a config key into the typed value of one supported class.
 *
 * <p>This helper does not depend on {@code ConfigSource}, so the interface can call it without a
 * dependency cycle. Every failure is raised as one of the {@link DiwanContractsConfigException}
 * cases, which names the key and the wanted type and never the text, and no cause is attached
 * because the text of a parse failure quotes its input.
 *
 * <p>Boolean and enum names are matched with one private case fold that treats only the ASCII
 * letters {@code A-Z} and {@code a-z}. It never reads the JVM default locale, and a letter such as
 * the dotless i or the Kelvin sign is never folded to an ASCII letter.
 */
final class ConfigConversions {

    private static final String TRUE_TEXT = "true";
    private static final String FALSE_TEXT = "false";
    private static final int ASCII_CASE_OFFSET = 'a' - 'A';

    // ASCII digits only: Integer.parseInt and Double.parseDouble also take other scripts, a plus
    // sign, spaces, hex floats and type suffixes, so the text must match a grammar first.
    private static final Pattern INTEGER = Pattern.compile("-?[0-9]+");
    private static final Pattern DECIMAL =
            Pattern.compile("-?[0-9]+(\\.[0-9]+)?([eE][-+]?[0-9]+)?");

    // Only the capital-letter, unsigned, ASCII form of an ISO-8601 duration reaches Duration.parse,
    // which would also take lower case, a sign, a comma mark and other scripts' digits.
    private static final Pattern ISO_DURATION =
            Pattern.compile("P([0-9]+D)?(T([0-9]+H)?([0-9]+M)?([0-9]+(\\.[0-9]+)?S)?)?");

    // Whether an enum class has constants whose names differ only by ASCII case, computed once per
    // class. One entry per enum class that is read, so the map stays bounded; only the flag is
    // kept, so each refusal builds a fresh exception.
    private static final ConcurrentHashMap<Class<?>, Boolean> HAS_NAME_CLASH =
            new ConcurrentHashMap<>();

    /** The conversion a supported class selects. */
    enum Target {
        /** The text unchanged. */
        TEXT,
        /** A 32-bit integer. */
        INT,
        /** A 64-bit integer. */
        LONG,
        /** A double-precision number. */
        DOUBLE,
        /** The text {@code true} or {@code false}. */
        BOOLEAN,
        /** An ISO-8601 duration. */
        DURATION,
        /** A constant of an enum type. */
        ENUM
    }

    private ConfigConversions() {}

    /**
     * Selects the conversion for a class and refuses a class outside the supported set.
     *
     * <p>A primitive class and its boxed class select the same conversion. An enum type, also the
     * class of a constant that has its own body, selects {@link Target#ENUM}.
     *
     * @param type the asked class
     * @return the conversion for {@code type}
     * @throws NullPointerException if {@code type} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_UNSUPPORTED_TYPE} if {@code
     *     type} is outside the supported set, or with code {@code CONFIG_ENUM_AMBIGUOUS} if an
     *     enum type has two constants whose names differ only by ASCII letter case, or with code
     *     {@code CONFIG_ENUM_UNAVAILABLE} if an enum type's constants cannot be listed
     */
    static Target targetOf(Class<?> type) {
        return select(type, Class::getEnumConstants, true);
    }

    /**
     * Selects the conversion like {@link #targetOf(Class)}, listing enum constants through a
     * function so a test can stand in for a shrunk enum. The name-clash cache is neither read nor
     * filled, so a stand-in never changes the answer of {@link #targetOf(Class)}.
     *
     * @param type the asked class
     * @param constantsOf lists the constants of an enum class, or returns {@code null} if it cannot
     * @return the conversion for {@code type}
     * @throws NullPointerException if {@code type} or {@code constantsOf} is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_UNSUPPORTED_TYPE} if {@code
     *     type} is outside the supported set, with code {@code CONFIG_ENUM_UNAVAILABLE} if an enum
     *     type's constants are {@code null}, or with code {@code CONFIG_ENUM_AMBIGUOUS} if two
     *     constants have names that differ only by ASCII letter case
     */
    static Target targetOf(Class<?> type, Function<Class<?>, Object[]> constantsOf) {
        return select(type, constantsOf, false);
    }

    private static Target select(
            Class<?> type, Function<Class<?>, Object[]> constantsOf, boolean isCached) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(constantsOf, "constantsOf");
        if (type == String.class) {
            return Target.TEXT;
        }
        if (type == int.class || type == Integer.class) {
            return Target.INT;
        }
        if (type == long.class || type == Long.class) {
            return Target.LONG;
        }
        if (type == double.class || type == Double.class) {
            return Target.DOUBLE;
        }
        if (type == boolean.class || type == Boolean.class) {
            return Target.BOOLEAN;
        }
        if (type == Duration.class) {
            return Target.DURATION;
        }
        Class<?> declaring = declaringEnumOf(type);
        if (declaring == null) {
            throw new DiwanContractsConfigUnsupportedTypeException(type);
        }
        Object[] constants = constantsOf.apply(declaring);
        if (constants == null) {
            throw new DiwanContractsConfigEnumUnavailableException(declaring);
        }
        boolean hasClash =
                isCached
                        ? HAS_NAME_CLASH.computeIfAbsent(declaring, c -> hasNameClash(constants))
                        : hasNameClash(constants);
        if (hasClash) {
            throw new DiwanContractsConfigEnumAmbiguousException(declaring);
        }
        return Target.ENUM;
    }

    /**
     * Converts a stored text to the value of the class that {@code target} was derived from.
     *
     * @param <T> the asked type
     * @param key the key that was read, named in an error
     * @param type the asked class, named in an error
     * @param target the conversion {@link #targetOf(Class)} returned for {@code type}
     * @param text the stored text
     * @return the converted value, never {@code null}
     * @throws NullPointerException if {@code key}, {@code type}, {@code target} or {@code text} is
     *     {@code null}
     * @throws DiwanContractsConfigValueInvalidException with code {@code CONFIG_VALUE_INVALID} if
     *     {@code text} cannot be converted
     */
    static <T> T convert(String key, Class<T> type, Target target, String text) {
        return convert(key, type, target, text, Class::getEnumConstants);
    }

    /**
     * Converts a stored text like {@link #convert(String, Class, Target, String)}, listing enum
     * constants through a function so a test can stand in for a shrunk enum.
     *
     * @param <T> the asked type
     * @param key the key that was read, named in an error
     * @param type the asked class, named in an error
     * @param target the conversion {@link #targetOf(Class)} returned for {@code type}
     * @param text the stored text
     * @param constantsOf lists the constants of an enum class, or returns {@code null} if it cannot
     * @return the converted value, never {@code null}
     * @throws NullPointerException if an argument is {@code null}
     * @throws DiwanContractsConfigException with code {@code CONFIG_VALUE_INVALID} if {@code text}
     *     cannot be converted, or with code {@code CONFIG_ENUM_UNAVAILABLE} if the enum constants
     *     are {@code null}
     */
    static <T> T convert(
            String key,
            Class<T> type,
            Target target,
            String text,
            Function<Class<?>, Object[]> constantsOf) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(constantsOf, "constantsOf");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(text, "text");
        Object value =
                switch (target) {
                    case TEXT -> text;
                    case BOOLEAN -> toBoolean(key, type, text);
                    case ENUM -> toEnum(key, type, text, constantsOf);
                    case INT -> toInt(key, type, text);
                    case LONG -> toLong(key, type, text);
                    case DOUBLE -> toDouble(key, type, text);
                    case DURATION -> toDuration(key, type, text);
                };
        // type.cast is not used: int.class.cast(Integer) throws, and target came from this type.
        @SuppressWarnings("unchecked")
        T typed = (T) value;
        return typed;
    }

    private static Integer toInt(String key, Class<?> type, String text) {
        if (!INTEGER.matcher(text).matches()) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException outOfRange) {
            // No cause is kept: the message of a parse failure quotes the text.
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
    }

    private static Long toLong(String key, Class<?> type, String text) {
        if (!INTEGER.matcher(text).matches()) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException outOfRange) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
    }

    private static Double toDouble(String key, Class<?> type, String text) {
        if (!DECIMAL.matcher(text).matches()) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        double value;
        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException unparsable) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        // An overflow gives infinity, and a nonzero mantissa that rounds to zero lost its value.
        if (Double.isInfinite(value) || (value == 0.0 && hasNonZeroMantissa(text))) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        return value;
    }

    private static boolean hasNonZeroMantissa(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 'e' || c == 'E') {
                return false;
            }
            if (c >= '1' && c <= '9') {
                return true;
            }
        }
        return false;
    }

    private static Duration toDuration(String key, Class<?> type, String text) {
        if (!ISO_DURATION.matcher(text).matches()) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
        try {
            return Duration.parse(text);
        } catch (DateTimeParseException unparsable) {
            // Also an empty form such as P or PT, or a number too large for a duration.
            throw new DiwanContractsConfigValueInvalidException(key, type);
        } catch (ArithmeticException tooLarge) {
            throw new DiwanContractsConfigValueInvalidException(key, type);
        }
    }

    private static Boolean toBoolean(String key, Class<?> type, String text) {
        if (equalsAsciiIgnoreCase(TRUE_TEXT, text)) {
            return Boolean.TRUE;
        }
        if (equalsAsciiIgnoreCase(FALSE_TEXT, text)) {
            return Boolean.FALSE;
        }
        throw new DiwanContractsConfigValueInvalidException(key, type);
    }

    private static Object toEnum(
            String key, Class<?> type, String text, Function<Class<?>, Object[]> constantsOf) {
        Class<?> declaring = declaringEnumOf(type);
        Object[] constants = declaring == null ? new Object[0] : constantsOf.apply(declaring);
        if (constants == null) {
            throw new DiwanContractsConfigEnumUnavailableException(declaring);
        }
        for (Object constant : constants) {
            if (equalsAsciiIgnoreCase(((Enum<?>) constant).name(), text)) {
                return constant;
            }
        }
        throw new DiwanContractsConfigValueInvalidException(key, type);
    }

    /** Returns the enum class itself, also for the class of a constant with a body, else null. */
    private static Class<?> declaringEnumOf(Class<?> type) {
        if (!Enum.class.isAssignableFrom(type)) {
            return null;
        }
        if (type.isEnum()) {
            return type;
        }
        Class<?> parent = type.getSuperclass();
        return parent != null && parent.isEnum() ? parent : null;
    }

    private static boolean hasNameClash(Object[] constants) {
        for (int i = 0; i < constants.length; i++) {
            String first = ((Enum<?>) constants[i]).name();
            for (int j = i + 1; j < constants.length; j++) {
                if (equalsAsciiIgnoreCase(first, ((Enum<?>) constants[j]).name())) {
                    return true;
                }
            }
        }
        return false;
    }

    // The JDK case-insensitive String compare also folds the dotless i, the long s and the
    // Kelvin sign to ASCII, so it is not used.
    private static boolean equalsAsciiIgnoreCase(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        for (int i = 0; i < a.length(); i++) {
            if (foldAscii(a.charAt(i)) != foldAscii(b.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static char foldAscii(char c) {
        return c >= 'A' && c <= 'Z' ? (char) (c + ASCII_CASE_OFFSET) : c;
    }
}

// --- about start ---
// desc: The stable typed-read checks of the source contract: numbers, booleans, enums, durations;
// the Turkish-locale check runs through KitLocale.
// outline: SourceTypedChecks, of, read, accepts, rejects, Speed, Clash, Level, Kilo, Body
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigEnumAmbiguousException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedTypeException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the typed reads of a source: the number grammar, booleans, enum matching and
 * durations.
 *
 * <p>Check names have the shape {@code source.typed.<rule>} and never change once shipped. Every
 * check reads through the final object the factory builds, so an implementation that overrides a
 * default typed read must keep the same strict rules. A converted result is compared with a value
 * of the same type, never an {@code Integer} with a {@code Long} or a {@code String}.
 *
 * <p>This group holds the rejections that no later grammar could accept. The rejections a later
 * release may plausibly accept, such as a sign, padding or another spelling, sit in
 * {@code SourceGrammarChecks}, which reuses the read helpers of this class.
 *
 * <p>One check, {@code source.typed.enumTurkishLocale}, changes the default locale of the whole
 * process to Turkish through {@code KitLocale}, which restores it in a {@code finally} block. It
 * is the only check that does so, and no check that runs threads shares it, but a client must
 * still not run it in parallel with tests that depend on the default locale.
 */
final class SourceTypedChecks {

    private static final String PREFIX = "source.typed.";
    private static final String KEY = "app.value";
    private static final String SECRET = "s3cr3t-token-91";
    private static final DiwanContractsErrorCode INVALID =
            DiwanContractsErrorCode.CONFIG_VALUE_INVALID;

    /**
     * Texts that no later grammar could accept, whatever it adds: garbage, non-ASCII digits, a lone
     * space or a space inside a sign. The first group is shared by the int and long reads.
     */
    private static final String[] BAD_INTEGERS = {
        "", " ", "- 1", "-", "--1", "NaN", "Infinity", "\u0663", "\u0661\u0662", "1\u0663", "abc",
        "30\n"
    };

    private static final String[] BAD_DOUBLES = {
        "", " ", "NaN", "Infinity", "-Infinity", "1e999", "-1e999", "1e-999", "e5", "1e", "\u0663",
        "\u0663.5", "1.5\u0663", "1e\u0663"
    };

    private static final String[] BAD_BOOLEANS = {"", "tru", "fal\u017Fe"};

    private static final String[] BAD_DURATIONS = {
        "", "P", "PT", "PT\u0663S", "30\n", "PT5S\n", "P1DT", "PT0.1234567891S",
        "PT99999999999999999999S", "P999999999999999999D"
    };

    /** An enum with two constants, for matching and for a value that names no constant. */
    enum Speed {
        FAST,
        SLOW
    }

    /** An enum whose two constants differ only by letter case, so a text cannot pick one. */
    enum Clash {
        A,
        a
    }

    /** An enum whose only constant has a capital letter I, for the locale rules. */
    enum Level {
        INFO
    }

    /** An enum whose constant has a capital K, for the Kelvin sign (U+212A) that folds to k. */
    enum Kilo {
        KB
    }

    /** An enum with a constant that has its own body, so the constant has a class of its own. */
    enum Body {
        PLAIN,
        SPECIAL {
            @Override
            String label() {
                return "special";
            }
        };

        String label() {
            return "plain";
        }
    }

    private SourceTypedChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        add(checks, "intGrammar", () -> intGrammar(factory));
        add(checks, "longGrammar", () -> longGrammar(factory));
        add(checks, "doubleGrammar", () -> doubleGrammar(factory));
        add(checks, "storedDecimalText", () -> storedDecimalText(factory));
        add(checks, "booleanAsciiFold", () -> booleanAsciiFold(factory));
        add(checks, "enumMatch", () -> enumMatch(factory));
        add(checks, "enumTurkishLocale", () -> enumTurkishLocale(factory));
        add(checks, "enumCaseOnlyClash", () -> enumCaseOnlyClash(factory));
        add(checks, "enumConstantBody", () -> enumConstantBody(factory));
        add(checks, "durationIso", () -> durationIso(factory));
        add(checks, "unsupportedType", () -> unsupportedType(factory));
        add(checks, "invalidIsValueFree", () -> invalidIsValueFree(factory));
        add(checks, "missingIsEmpty", () -> missingIsEmpty(factory));
        add(checks, "storedNullIsEmpty", () -> storedNullIsEmpty(factory));
        add(checks, "namedReadsMatchGeneric", () -> namedReadsMatchGeneric(factory));
        return Collections.unmodifiableList(checks);
    }

    private static void add(List<ContractCheck> checks, String rule, Runnable body) {
        checks.add(new ContractCheck(PREFIX + rule, body));
    }

    private static void intGrammar(Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, int.class, new Object[][] {
            {"42", 42}, {"-7", -7}, {"0", 0}, {"-0", 0}, {"007", 7},
            {"2147483647", Integer.MAX_VALUE}, {"-2147483648", Integer.MIN_VALUE}});
        rejects(factory, int.class, BAD_INTEGERS);
        rejects(factory, int.class,
                "2147483648", "-2147483649", "3000000000", "99999999999999999999");
    }

    private static void longGrammar(Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, long.class, new Object[][] {
            {"42", 42L}, {"-7", -7L}, {"007", 7L}, {"3000000000", 3000000000L},
            {"9223372036854775807", Long.MAX_VALUE}, {"-9223372036854775808", Long.MIN_VALUE}});
        rejects(factory, long.class, BAD_INTEGERS);
        rejects(factory, long.class, "9223372036854775808", "-9223372036854775809");
    }

    private static void doubleGrammar(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, double.class, new Object[][] {
            {"2.5", 2.5}, {"-0.5", -0.5}, {"3", 3.0}, {"007", 7.0}, {"0.0", 0.0}, {"0e5", 0.0},
            {"1e3", 1000.0}, {"1E3", 1000.0}, {"1e+2", 100.0}, {"1.5e-3", 0.0015}});
        rejects(factory, double.class, BAD_DOUBLES);
    }

    private static void storedDecimalText(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        // The accept half only: the same texts are refused as integers by the grammar group.
        accepts(factory, double.class, new Object[][] {
            {Double.toString(3.0), 3.0}, {Double.toString(1.0E10), 1.0E10},
            {Double.toString(1.0E-5), 1.0E-5}, {Double.toString(-0.0), -0.0},
            {Double.toString(Double.MAX_VALUE), Double.MAX_VALUE},
            {Double.toString(Double.MIN_VALUE), Double.MIN_VALUE},
            {Double.toString(0.1), 0.1}});
    }

    private static void booleanAsciiFold(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, boolean.class, new Object[][] {
            {"true", true}, {"TRUE", true}, {"tRuE", true},
            {"false", false}, {"False", false}, {"FALSE", false}});
        rejects(factory, boolean.class, BAD_BOOLEANS);
    }

    private static void enumMatch(Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, Speed.class, new Object[][] {
            {"FAST", Speed.FAST}, {"fast", Speed.FAST}, {"Fast", Speed.FAST},
            {"faSt", Speed.FAST}, {"slow", Speed.SLOW}, {"SLOW", Speed.SLOW}});
        rejects(factory, Speed.class,
                "", "turbo", " fast", "fast ", "fas", "fastt", "fa\u017Ft", "\u017Flow");
        accepts(factory, Level.class, new Object[][] {
            {"INFO", Level.INFO}, {"info", Level.INFO}, {"Info", Level.INFO}});
        rejects(factory, Level.class,
                "\u0131nfo", "\u0130NFO", "\u0131NFO", "\u0130nfo");
        accepts(factory, Kilo.class, new Object[][] {
            {"KB", Kilo.KB}, {"kb", Kilo.KB}, {"Kb", Kilo.KB}});
        rejects(factory, Kilo.class, "\u212AB", "\u212Ab");
        Optional<Speed> named = ConfigVerify.source(factory, Verify.entries(KEY, "Fast"))
                .getEnum(KEY, Speed.class);
        Verify.isTrue(named.isPresent(), "getEnum gave empty for a present name");
        Verify.same(Speed.FAST, named.get(), "getEnum of Fast");
    }

    private static void enumTurkishLocale(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        KitLocale.with(Locale.forLanguageTag("tr-TR"), () -> {
            accepts(factory, Level.class, new Object[][] {
                {"INFO", Level.INFO}, {"info", Level.INFO}, {"Info", Level.INFO}});
            rejects(factory, Level.class, "\u0131nfo", "\u0130NFO", "\u0130nfo");
            accepts(factory, Kilo.class, new Object[][] {{"KB", Kilo.KB}, {"kb", Kilo.KB}});
            rejects(factory, Kilo.class, "\u212AB", "\u212Ab");
            accepts(factory, Speed.class, new Object[][] {{"FAST", Speed.FAST}});
            accepts(factory, boolean.class, new Object[][] {{"TRUE", true}, {"False", false}});
            rejects(factory, boolean.class, "fal\u017Fe");
        });
    }

    private static void enumCaseOnlyClash(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries(KEY, "a"));
        DiwanContractsConfigEnumAmbiguousException error = ConfigVerify.expectConfig(
                DiwanContractsConfigEnumAmbiguousException.class,
                DiwanContractsErrorCode.CONFIG_ENUM_AMBIGUOUS,
                () -> source.get(KEY, Clash.class));
        Verify.same(Clash.class.getName(), error.context().get("type"), "ambiguous enum type");
    }

    private static void enumConstantBody(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Class<?> bodyClass = Body.SPECIAL.getClass();
        Verify.isTrue(bodyClass != Body.class, "the constant with a body has its own class");
        accepts(factory, Body.class, new Object[][] {
            {"special", Body.SPECIAL}, {"SPECIAL", Body.SPECIAL}, {"plain", Body.PLAIN}});
        accepts(factory, bodyClass, new Object[][] {{"Special", Body.SPECIAL}});
        rejects(factory, Body.class, "other");
    }

    private static void durationIso(Function<Map<String, String>, ? extends ConfigSource> factory) {
        accepts(factory, Duration.class, new Object[][] {
            {"PT30S", Duration.ofSeconds(30)}, {"P1D", Duration.ofDays(1)},
            {"PT1H30M", Duration.ofMinutes(90)}, {"PT0.5S", Duration.ofMillis(500)}});
        rejects(factory, Duration.class, BAD_DURATIONS);
    }

    private static void unsupportedType(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Class<?>[] types = {List.class, Period.class, Object.class, float.class, Short.class};
        for (Class<?> type : types) {
            // The class is refused before the key is looked at, so a missing key does not hide it.
            List<Map<String, String>> stores = Arrays.asList(Verify.entries(), Verify.entries(KEY, "x"));
            for (Map<String, String> entries : stores) {
                ConfigSource source = ConfigVerify.source(factory, entries);
                DiwanContractsConfigUnsupportedTypeException error = ConfigVerify.expectConfig(
                        DiwanContractsConfigUnsupportedTypeException.class,
                        DiwanContractsErrorCode.CONFIG_UNSUPPORTED_TYPE,
                        () -> source.get(KEY, type));
                Verify.same(type.getName(), error.context().get("type"), "unsupported type name");
            }
        }
    }

    private static void invalidIsValueFree(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Class<?>[] types = {int.class, long.class, double.class, boolean.class, Duration.class,
            Speed.class};
        for (Class<?> type : types) {
            ConfigSource source = ConfigVerify.source(factory, Verify.entries(KEY, SECRET));
            DiwanContractsConfigValueInvalidException error = ConfigVerify.expectConfig(
                    DiwanContractsConfigValueInvalidException.class,
                    INVALID, () -> read(source, type));
            ConfigVerify.neverContains(error, SECRET);
            Verify.isTrue(error.getMessage() != null && error.getMessage().contains(KEY)
                    && error.getMessage().contains(type.getName()),
                    "the message names the key and the type " + type.getName());
            Verify.same(KEY, error.context().get("key"), "context key");
            Verify.same(type.getName(), error.context().get("type"), "context type");
            Verify.isTrue(error.getCause() == null, "a conversion error keeps no cause");
        }
    }

    private static void missingIsEmpty(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries("other.key", "1"));
        Class<?>[] types = {String.class, int.class, long.class, double.class, boolean.class,
            Duration.class, Speed.class, Body.class, Integer.class, Boolean.class};
        for (Class<?> type : types) {
            Verify.isTrue(!read(source, type).isPresent(),
                    "a missing key read as " + type.getName() + " is empty");
            Verify.isTrue(!source.get(KEY, type).isPresent(),
                    "a missing key read generically as " + type.getName() + " is empty");
        }
    }

    private static void storedNullIsEmpty(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries(KEY, null));
        Class<?>[] types = {String.class, int.class, long.class, double.class, boolean.class,
            Duration.class, Speed.class, Body.class, Integer.class, Boolean.class};
        for (Class<?> type : types) {
            Verify.isTrue(!read(source, type).isPresent(),
                    "a stored null read as " + type.getName() + " is empty");
            Verify.isTrue(!source.get(KEY, type).isPresent(),
                    "a stored null read generically as " + type.getName() + " is empty");
        }
        Verify.isTrue(!source.getEnum(KEY, Speed.class).isPresent(),
                "a stored null read with getEnum is empty");
        Verify.isTrue(source.getStringList(KEY).isEmpty(),
                "a stored null read as a string list is empty");
    }

    private static void namedReadsMatchGeneric(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Object[][] rows = {
            {String.class, "text", "text"}, {int.class, "42", 42}, {Integer.class, "42", 42},
            {long.class, "9000000000", 9000000000L}, {Long.class, "9000000000", 9000000000L},
            {double.class, "2.5", 2.5}, {Double.class, "2.5", 2.5},
            {boolean.class, "true", true}, {Boolean.class, "true", true},
            {Duration.class, "PT5S", Duration.ofSeconds(5)}, {Speed.class, "fast", Speed.FAST}};
        for (Object[] row : rows) {
            Class<?> type = (Class<?>) row[0];
            ConfigSource source = ConfigVerify.source(factory, Verify.entries(KEY, (String) row[1]));
            Optional<?> named = read(source, type);
            Optional<?> generic = source.get(KEY, type);
            Verify.isTrue(named.isPresent() && generic.isPresent(),
                    "a present value read as " + type.getName() + " is not empty");
            Verify.same(row[2], named.get(), "named read of " + type.getName());
            Verify.same(row[2], generic.get(), "generic read of " + type.getName());
        }
    }

    // Goes through the named read when there is one, so an override of that read is exercised.
    static Optional<?> read(ConfigSource source, Class<?> type) {
        if (type == String.class) {
            return source.getString(KEY);
        }
        if (type == int.class) {
            return source.getInt(KEY);
        }
        if (type == long.class) {
            return source.getLong(KEY);
        }
        if (type == double.class) {
            return source.getDouble(KEY);
        }
        if (type == boolean.class) {
            return source.getBoolean(KEY);
        }
        if (type == Duration.class) {
            return source.getDuration(KEY);
        }
        return source.get(KEY, type);
    }

    static void accepts(
            Function<Map<String, String>, ? extends ConfigSource> factory,
            Class<?> type,
            Object[][] table) {
        for (Object[] row : table) {
            String text = (String) row[0];
            Optional<?> result = read(ConfigVerify.source(factory, Verify.entries(KEY, text)), type);
            String what = type.getName() + " read of \"" + text + "\"";
            Verify.isTrue(result.isPresent(), what + " gave empty");
            Verify.same(row[1], result.get(), what);
        }
    }

    static void rejects(
            Function<Map<String, String>, ? extends ConfigSource> factory,
            Class<?> type,
            String... texts) {
        for (String text : texts) {
            ConfigSource source = ConfigVerify.source(factory, Verify.entries(KEY, text));
            try {
                ConfigVerify.expectConfig(
                        DiwanContractsConfigValueInvalidException.class,
                        INVALID, () -> read(source, type));
            } catch (AssertionError failure) {
                throw new AssertionError(
                        type.getName() + " read of \"" + text + "\": " + failure.getMessage(),
                        failure);
            }
        }
    }
}

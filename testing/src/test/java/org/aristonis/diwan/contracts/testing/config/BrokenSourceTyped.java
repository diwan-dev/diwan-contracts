// --- about start ---
// desc: Test-only broken config sources that break the typed-read and grammar rules, built from a
// hook that replaces one typed read, with the check each must fail.
// outline: BrokenSourceTyped, cases, mutant, enumUpperCasedByLocale, INVALID_VALUE_QUOTED, Hook,
// Mutant
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken config sources whose defect is in a typed read or in the grammar of a typed value:
 * accepted duration, int, boolean and long forms, double and duration edge texts, enum matching
 * by locale or case, stored null reads, an invalid-value error that quotes the value, an
 * unsupported type answered with empty, and a missing int that throws.
 *
 * <p>All rows use one nested {@code Mutant}, a source whose typed read is decided by a
 * {@code Hook}. The holder has twenty rows built on that one class; the
 * runner pins the count. The rows span the checks named {@code source.typed.}
 * and {@code source.grammar.}, so their scope is {@code source.}.
 *
 * <p>Thread safety: stateless; a {@code Mutant} is not thread safe, like its parent.
 */
final class BrokenSourceTyped {

    /** Prefix of the check names of the typed and grammar rules. */
    static final String SCOPE = "source.";

    /** Hook that makes an invalid int fail with a message that quotes the value. */
    static final Hook INVALID_VALUE_QUOTED = (key, type, text) -> {
        if (type == int.class && text != null && !text.matches("-?[0-9]+")) {
            throw new IllegalArgumentException("bad value " + text);
        }
        return null;
    };

    private BrokenSourceTyped() {}

    /** Decides one typed read; returns null to leave the read to the correct default. */
    interface Hook {
        /**
         * Decides one typed read.
         *
         * @param key the key being read
         * @param type the requested type
         * @param text the stored text, or null when the key is missing
         * @return the answer, or null to leave the read to the correct default
         */
        Optional<?> apply(String key, Class<?> type, String text);
    }

    /** A source that replaces the generic typed read for the reads its hook chooses. */
    static final class Mutant extends InMemoryConfigSource {
        private final Hook hook;

        Mutant(Map<String, String> entries, Hook hook) {
            super(entries);
            this.hook = hook;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<T> get(String key, Class<T> type) {
            Optional<?> decided = hook.apply(key, type, get(key).orElse(null));
            return decided != null ? (Optional<T>) decided : super.get(key, type);
        }
    }

    /**
     * Builds the cases of this holder.
     *
     * @return a new list of cases in table order
     */
    static List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases = new ArrayList<>();
        cases.add(row("durationUnitSuffix", "source.grammar.durationForms",
                (key, type, text) ->
                            type == Duration.class && "5s".equals(text)
                                    ? Optional.of(Duration.ofSeconds(5)) : null));
        cases.add(row("intPlusSign", "source.grammar.intForms",
                (key, type, text) ->
                            type == int.class && text != null && text.matches("\\+[0-9]+")
                                    ? Optional.of(Integer.parseInt(text)) : null));
        cases.add(row("intTrimmed",
                new String[] {"source.grammar.intForms", "source.typed.intGrammar"},
                (key, type, text) ->
                            type == int.class && text != null && text.trim().matches("-?[0-9]+")
                                    ? Optional.of(Integer.parseInt(text.trim())) : null));
        cases.add(row("doubleNaN", "source.typed.doubleGrammar",
                (key, type, text) ->
                            type == double.class && "NaN".equals(text)
                                    ? Optional.of(Double.NaN) : null));
        cases.add(row("booleanYes", "source.grammar.booleanForms",
                (key, type, text) ->
                            type == boolean.class && "yes".equals(text)
                                    ? Optional.of(Boolean.TRUE) : null));
        cases.add(row("storedDecimalExponent",
                new String[] {"source.typed.storedDecimalText", "source.typed.doubleGrammar"},
                (key, type, text) -> {
                        if (type == double.class && text != null && text.indexOf('E') >= 0) {
                            throw new DiwanContractsConfigValueInvalidException(key, type);
                        }
                        return null;
                    }));
        cases.add(row("durationOverflowThrows", "source.typed.durationIso",
                (key, type, text) -> {
                        if (type == Duration.class && "PT99999999999999999999S".equals(text)) {
                            throw new ArithmeticException("long overflow");
                        }
                        return null;
                    }));
        cases.add(row("durationOverflowClamped", "source.typed.durationIso",
                (key, type, text) ->
                            type == Duration.class && "P999999999999999999D".equals(text)
                                    ? Optional.of(Duration.ofSeconds(Long.MAX_VALUE)) : null));
        cases.add(row("enumUpperCasedByLocale",
                new String[] {
                    "source.typed.enumTurkishLocale",
                    "source.typed.enumMatch",
                    "source.typed.enumCaseOnlyClash"},
                (key, type, text) ->
                            type.isEnum() && text != null ? enumByName(type, text, false) : null));
        cases.add(row("enumFoldedCase",
                new String[] {
                    "source.typed.enumMatch",
                    "source.typed.enumTurkishLocale",
                    "source.typed.enumCaseOnlyClash"},
                (key, type, text) ->
                            type.isEnum() && text != null ? enumByName(type, text, true) : null));
        cases.add(row("enumKelvinFolded",
                new String[] {"source.typed.enumMatch", "source.typed.enumTurkishLocale"},
                (key, type, text) ->
                            type.isEnum() && text != null && text.indexOf('\u212A') >= 0
                                    ? enumByName(type, text, true) : null));
        cases.add(row("enumKelvinUpperCased",
                new String[] {"source.typed.enumTurkishLocale", "source.typed.enumMatch"},
                (key, type, text) ->
                            type.isEnum() && text != null && text.indexOf('\u212A') >= 0
                                    ? enumByName(type, text, true) : null));
        cases.add(row("booleanDotlessFold",
                new String[] {"source.typed.booleanAsciiFold", "source.typed.enumTurkishLocale"},
                (key, type, text) ->
                            type == boolean.class && "fal\u017Fe".equals(text)
                                    ? Optional.of(Boolean.FALSE) : null));
        cases.add(row("storedNullDurationThrows",
                new String[] {
                    "source.typed.storedNullIsEmpty",
                    "source.typed.missingIsEmpty",
                    "source.safety.neverNull"},
                (key, type, text) -> {
                        if (text == null && type == Duration.class) {
                            throw new DiwanContractsConfigKeyMissingException(key);
                        }
                        return null;
                    }));
        cases.add(row("storedNullBooleanFalse",
                new String[] {"source.typed.storedNullIsEmpty", "source.typed.missingIsEmpty"},
                (key, type, text) ->
                            text == null && type == boolean.class
                                    ? Optional.of(Boolean.FALSE) : null));
        cases.add(row("longTrailingNewline", "source.typed.longGrammar",
                (key, type, text) ->
                            type == long.class && "30\n".equals(text)
                                    ? Optional.of(30L) : null));
        cases.add(row("durationCommaFraction", "source.grammar.durationForms",
                (key, type, text) ->
                            type == Duration.class && "PT1,5S".equals(text)
                                    ? Optional.of(Duration.ofMillis(1500)) : null));
        cases.add(row("invalidValueQuoted",
                new String[] {
                    "source.typed.invalidIsValueFree",
                    "source.typed.intGrammar",
                    "source.grammar.intForms",
                    "source.grammar.storedDecimalIsNotInteger"},
                INVALID_VALUE_QUOTED));
        cases.add(row("unsupportedTypeEmpty", "source.typed.unsupportedType",
                (key, type, text) ->
                            text == null && type == List.class ? Optional.empty() : null));
        cases.add(row("missingIntThrows",
                new String[] {
                    "source.typed.missingIsEmpty",
                    "source.typed.storedNullIsEmpty",
                    "source.safety.neverNull",
                    "source.snapshot.readsEqualParent"},
                (key, type, text) -> {
                        if (text == null && type == int.class) {
                            throw new DiwanContractsConfigKeyMissingException(key);
                        }
                        return null;
                    }));
        return cases;
    }

    /**
     * Builds a factory of sources that decide their typed reads with a hook.
     *
     * @param hook the hook that decides each typed read
     * @return a factory of {@code Mutant} sources
     */
    static Function<Map<String, String>, ConfigSource> mutant(Hook hook) {
        return entries -> new Mutant(entries, hook);
    }

    /**
     * Builds a factory of sources that match an enum by its upper-cased text under the default
     * locale.
     *
     * @return a factory of {@code Mutant} sources
     */
    static Function<Map<String, String>, ConfigSource> enumUpperCasedByLocale() {
        return mutant((key, type, text) ->
                type.isEnum() && text != null ? enumByName(type, text, false) : null);
    }

    private static BrokenCase<Function<Map<String, String>, ConfigSource>> row(
            String name, String check, Hook hook) {
        return row(name, new String[] {check}, hook);
    }

    private static BrokenCase<Function<Map<String, String>, ConfigSource>> row(
            String name, String[] checks, Hook hook) {
        return new BrokenCase<>(name, SCOPE, mutant(hook), checks);
    }

    private static Optional<?> enumByName(Class<?> type, String text, boolean isFolded) {
        for (Object constant : type.getEnumConstants()) {
            String name = ((Enum<?>) constant).name();
            if (isFolded ? name.equalsIgnoreCase(text) : name.equals(text.toUpperCase())) {
                return Optional.of(constant);
            }
        }
        throw new DiwanContractsConfigValueInvalidException("app.value", type);
    }
}

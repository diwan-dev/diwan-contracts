// --- about start ---
// desc: Test-only broken sources that accept a text the typed reads must refuse, with the checks
// each one must fail.
// outline: BrokenSourceGrammar, cases, Hook, Mutant, mutant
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
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory source whose typed read accepts one text the grammar refuses:
 * an integer with a plus sign, an integer in another script's digits, a duration {@code P1DT} with
 * no time part, and a duration with ten fraction digits.
 *
 * <p>The holder lists 4 rows, all built on the nested class {@code Mutant} and its interface
 * {@code Hook}; the runner pins that count. Every row is judged against all checks of the source
 * kit (scope {@code source.}), because the stable defects fail a check of the typed group and the
 * versioned one fails a check of the grammar group.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenSourceGrammar {

    private static final String SCOPE = "source.";
    private static final String INT_FORMS = "source.grammar.intForms";
    private static final String INT_GRAMMAR = "source.typed.intGrammar";
    private static final String DURATION_ISO = "source.typed.durationIso";

    private BrokenSourceGrammar() {}

    /** Decides one typed read; returns null to leave the read to the correct default. */
    private interface Hook {
        Optional<?> apply(String key, Class<?> type, String text);
    }

    /** A source that replaces the generic typed read for the reads its hook chooses. */
    private static final class Mutant extends InMemoryConfigSource {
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

    private static Function<Map<String, String>, ConfigSource> mutant(Hook hook) {
        return entries -> new Mutant(entries, hook);
    }

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases =
                new ArrayList<>();
        cases.add(new BrokenCase<>("AcceptsPlusSign", SCOPE,
                mutant((key, type, text) ->
                        type == int.class && text != null && text.matches("\\+[0-9]+")
                                ? Optional.of(Integer.parseInt(text.substring(1))) : null),
                INT_FORMS));
        cases.add(new BrokenCase<>("AcceptsOtherScriptDigits", SCOPE,
                mutant((key, type, text) ->
                        type == int.class && "٣".equals(text) ? Optional.of(3) : null),
                INT_GRAMMAR));
        cases.add(new BrokenCase<>("AcceptsP1DT", SCOPE,
                mutant((key, type, text) ->
                        type == Duration.class && "P1DT".equals(text)
                                ? Optional.of(Duration.ofDays(1)) : null),
                DURATION_ISO));
        cases.add(new BrokenCase<>("AcceptsTenDigitFraction", SCOPE,
                mutant((key, type, text) ->
                        type == Duration.class && "PT0.1234567891S".equals(text)
                                ? Optional.of(Duration.ofNanos(123456789L)) : null),
                DURATION_ISO));
        return cases;
    }
}

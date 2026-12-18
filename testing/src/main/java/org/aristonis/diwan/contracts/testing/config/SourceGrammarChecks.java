// --- about start ---
// desc: The versioned grammar checks of the source contract: spellings a later release may accept.
// outline: SourceGrammarChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The checks of the typed-read rejections that a later release may plausibly accept: a sign,
 * padding, a hexadecimal or suffixed number, a word for a boolean, a looser duration spelling.
 *
 * <p>Check names have the shape {@code source.grammar.<rule>}. Unlike the stable group, a release
 * that widens the grammar changes these checks and names the change in its release notes, so an
 * implementation pins the kit version it was tested with. The accepted spellings and the
 * rejections that no grammar could accept stay in {@code SourceTypedChecks}.
 */
final class SourceGrammarChecks {

    private static final String PREFIX = "source.grammar.";

    private static final String[] INTEGER_FORMS = {
        " 1", "1 ", "+1", "1.0", "1e3", "1E3", "0x10", "30d", "1L", "1_000"
    };

    private static final String[] DOUBLE_FORMS = {
        " 1", "1 ", "+1", "0x1p3", "0x10", "1d", "1f", "1.", ".5", "1,5", "30d"
    };

    private static final String[] BOOLEAN_FORMS = {
        " true", "true ", "yes", "no", "on", "off", "1", "0", "t", "f"
    };

    private static final String[] DURATION_FORMS = {
        "5s", "30", "pt5s", "PT5s", "-PT5S", "+PT5S", "PT-5S", " PT5S", "PT5S ", "5 seconds",
        "PT1,5S"
    };

    private SourceGrammarChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        add(checks, "intForms",
                () -> SourceTypedChecks.rejects(factory, int.class, INTEGER_FORMS));
        add(checks, "longForms",
                () -> SourceTypedChecks.rejects(factory, long.class, INTEGER_FORMS));
        add(checks, "doubleForms",
                () -> SourceTypedChecks.rejects(factory, double.class, DOUBLE_FORMS));
        add(checks, "booleanForms",
                () -> SourceTypedChecks.rejects(factory, boolean.class, BOOLEAN_FORMS));
        add(checks, "durationForms",
                () -> SourceTypedChecks.rejects(factory, Duration.class, DURATION_FORMS));
        add(checks, "storedDecimalIsNotInteger", () -> storedDecimalIsNotInteger(factory));
        return Collections.unmodifiableList(checks);
    }

    private static void add(List<ContractCheck> checks, String rule, Runnable body) {
        checks.add(new ContractCheck(PREFIX + rule, body));
    }

    private static void storedDecimalIsNotInteger(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        // The text a double prints as is a decimal, so it is not an integer text.
        String asDouble = Double.toString(3.0);
        String bigAsDouble = Double.toString(1.0E10);
        SourceTypedChecks.rejects(factory, int.class, asDouble, bigAsDouble);
        SourceTypedChecks.rejects(factory, long.class, asDouble, bigAsDouble);
    }
}

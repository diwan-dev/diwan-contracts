// --- about start ---
// desc: The check that a JSON encoder writes numbers and escapes the same under any locale.
// outline: of, numbersAndEscapesIgnoreLocale
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;

/**
 * The check of the locale an encoder runs under: numbers and escapes read back with the same value
 * whatever the default locale is.
 *
 * <p>The check runs the number rows, a control character and a line separator under three default
 * locales: one that formats digits as Arabic-Indic digits, one that formats them as Thai digits and
 * the Turkish locale with its dotted and dotless letters. The Turkish row is a guard only: the
 * written text holds no lowercase letter i today, so it cannot fail until a text with one is
 * added. The Arabic and Thai digit rows are the real checks. An encoder that formats a number or a
 * hexadecimal escape with the default locale writes other digits and fails the check. The check
 * reads the written text back with the strict kit reader and compares the parsed value, never the
 * text.
 *
 * <p>This check changes the default locale of the whole JVM, through {@code KitLocale}, and
 * restores every default afterwards. Run this check alone, never in parallel with tests that depend
 * on the default locale.
 *
 * <p>Thread safety: this class holds no mutable state, but the check it lists changes the default
 * locale of the whole process, so run it from one thread at a time.
 */
final class EncoderLocaleChecks {

    private static final Locale ARABIC_DIGITS = Locale.forLanguageTag("ar-SA-u-nu-arab");
    private static final Locale THAI_DIGITS = Locale.forLanguageTag("th-TH-u-nu-thai");
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final List<Locale> LOCALES =
            Collections.unmodifiableList(Arrays.asList(ARABIC_DIGITS, THAI_DIGITS, TURKISH));

    private static final int SAMPLE_INT = 1_234_567;
    private static final long SAMPLE_LONG = 12_345_678_901L;
    private static final double HALF = 1.5;
    private static final double QUARTER = 0.25;
    private static final String HALF_TEXT = "1.5";
    private static final String QUARTER_TEXT = "0.25";
    private static final String SAMPLE_DECIMAL = "1234.5678";
    private static final char CONTROL_CHAR = (char) 0x0001;
    private static final char LINE_SEPARATOR_CHAR = (char) 0x2028;
    private static final String CONTROL_TEXT = "a" + CONTROL_CHAR + "b";
    private static final String SEPARATOR_TEXT = "a" + LINE_SEPARATOR_CHAR + "b";

    private EncoderLocaleChecks() {}

    /**
     * Lists the locale check of the encoder contract.
     *
     * @param factory the implementation's factory of an encoder
     * @return an unmodifiable list of the one locale check; never null
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(EncoderKit.LOCALE_CHECK,
                () -> numbersAndEscapesIgnoreLocale(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void numbersAndEscapesIgnoreLocale(Supplier<? extends JsonEncoder> factory) {
        for (Locale locale : LOCALES) {
            KitLocale.with(locale, () -> rows(factory, EncoderKit.LOCALE_CHECK + " "
                    + locale.toLanguageTag()));
        }
    }

    private static void rows(Supplier<? extends JsonEncoder> factory, String name) {
        EncoderKit.sameEverywhere(factory, name + " int", Integer.valueOf(SAMPLE_INT),
                Integer.valueOf(SAMPLE_INT));
        EncoderKit.sameEverywhere(factory, name + " long", Long.valueOf(SAMPLE_LONG),
                Long.valueOf(SAMPLE_LONG));
        EncoderKit.sameEverywhere(factory, name + " 1.5", Double.valueOf(HALF),
                new BigDecimal(HALF_TEXT));
        EncoderKit.sameEverywhere(factory, name + " 0.25", Double.valueOf(QUARTER),
                new BigDecimal(QUARTER_TEXT));
        EncoderKit.sameEverywhere(factory, name + " decimal", new BigDecimal(SAMPLE_DECIMAL),
                new BigDecimal(SAMPLE_DECIMAL));
        EncoderKit.sameEverywhere(factory, name + " control", CONTROL_TEXT, CONTROL_TEXT);
        EncoderKit.sameEverywhere(factory, name + " line separator", SEPARATOR_TEXT,
                SEPARATOR_TEXT);
    }
}

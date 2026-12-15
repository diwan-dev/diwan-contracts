// --- about start ---
// desc: Tests the encoder locale check: the reference encoder passes it, an encoder that formats
// numbers with the default locale fails it, verifyAll skips it and the default locale is restored.
// outline: EncoderLocaleKitTest, LocaleRecorder, DefaultLocaleNumbers
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.JsonEncoderContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

/**
 * Tests the locale check of the encoder kit. The check changes the default locale of the whole
 * JVM, so the class holds the locale resource lock.
 */
@ResourceLock(Resources.LOCALE)
class EncoderLocaleKitTest {

    private static final String LOCALE_CHECK = "encoder.locale.numbersAndEscapesIgnoreLocale";
    private static final Locale SENTINEL = Locale.forLanguageTag("de-CH");
    private static final int MAX_FRACTION_DIGITS = 20;

    /** Writes numbers with the default locale, the mistake the locale check exists to catch. */
    private static final class DefaultLocaleNumbers extends ReferenceJsonEncoder {
        @Override
        protected void writeNumber(StringBuilder out, Number number) {
            NumberFormat format = NumberFormat.getInstance();
            format.setGroupingUsed(false);
            format.setMaximumFractionDigits(MAX_FRACTION_DIGITS);
            out.append(format.format(number));
        }
    }

    /** Records the default locale each time the kit asks for an encoder. */
    private static final class LocaleRecorder implements Supplier<ReferenceJsonEncoder> {
        private final Set<Locale> seen = new HashSet<>();

        @Override
        public ReferenceJsonEncoder get() {
            seen.add(Locale.getDefault());
            return new ReferenceJsonEncoder();
        }
    }

    private static ContractCheck localeCheck(Supplier<? extends JsonEncoder> factory) {
        for (ContractCheck check : new JsonEncoderContract(factory).checks()) {
            if (check.name().equals(LOCALE_CHECK)) {
                return check;
            }
        }
        throw new AssertionError("the kit lists no check named " + LOCALE_CHECK);
    }

    @Test
    void referenceEncoderPassesTheLocaleCheck() {
        // Arrange
        ContractCheck check = localeCheck(ReferenceJsonEncoder::new);

        // Act and Assert
        check.run();
    }

    @Test
    void encoderThatFormatsNumbersWithTheDefaultLocaleFailsTheLocaleCheck() {
        // Arrange
        ContractCheck check = localeCheck(DefaultLocaleNumbers::new);

        // Act and Assert
        assertThrows(AssertionError.class, check::run);
    }

    @Test
    void localeCheckRunsUnderTheArabicDigitThaiDigitAndTurkishLocales() {
        // Arrange
        LocaleRecorder recorder = new LocaleRecorder();
        ContractCheck check = localeCheck(recorder);
        Set<Locale> expected = new HashSet<>(Arrays.asList(
                Locale.forLanguageTag("ar-SA-u-nu-arab"),
                Locale.forLanguageTag("th-TH-u-nu-thai"),
                Locale.forLanguageTag("tr-TR")));

        // Act
        check.run();

        // Assert
        assertEquals(expected, recorder.seen);
    }

    @Test
    void localeCheckRestoresTheDefaultLocale() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            Locale savedFormat = Locale.getDefault(Locale.Category.FORMAT);
            Locale savedDisplay = Locale.getDefault(Locale.Category.DISPLAY);
            ContractCheck check = localeCheck(ReferenceJsonEncoder::new);

            // Act
            check.run();

            // Assert
            assertEquals(SENTINEL, Locale.getDefault());
            assertEquals(savedFormat, Locale.getDefault(Locale.Category.FORMAT));
            assertEquals(savedDisplay, Locale.getDefault(Locale.Category.DISPLAY));
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void localeCheckRestoresTheDefaultLocaleWhenItFails() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            ContractCheck check = localeCheck(DefaultLocaleNumbers::new);

            // Act
            assertThrows(AssertionError.class, check::run);

            // Assert
            assertEquals(SENTINEL, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void verifyAllSkipsTheLocaleCheck() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            LocaleRecorder recorder = new LocaleRecorder();

            // Act
            new JsonEncoderContract(recorder).verifyAll();

            // Assert
            assertEquals(Collections.singleton(SENTINEL), recorder.seen);
            assertEquals(SENTINEL, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void checksStillListsTheLocaleCheck() {
        // Arrange
        List<ContractCheck> checks = new JsonEncoderContract(ReferenceJsonEncoder::new).checks();

        // Act
        boolean isListed = checks.stream().anyMatch(check -> check.name().equals(LOCALE_CHECK));

        // Assert
        assertTrue(isListed);
    }
}

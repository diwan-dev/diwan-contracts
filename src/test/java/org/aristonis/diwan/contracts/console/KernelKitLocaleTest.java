// --- about start ---
// desc: Tests the Turkish-locale check of the kernel kit: the reference kernel passes it, a
// kernel that folds case with the default locale or ignores case fails it, and the default
// locale is restored afterwards.
// outline: KernelKitLocaleTest, FoldsWithDefaultLocale, IgnoresCase
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;
import java.util.function.Function;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.KernelContract;
import org.aristonis.diwan.contracts.testing.KernelFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
class KernelKitLocaleTest {

    private static final String LOCALE_CHECK = "kernel.locale.turkishLookup";
    private static final Locale SENTINEL = Locale.forLanguageTag("de-CH");

    /** Compares the names after folding both with the default locale. */
    private static final class FoldsWithDefaultLocale extends ReferenceKernel {

        FoldsWithDefaultLocale(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            return registered.toLowerCase().equals(asked.toLowerCase());
        }
    }

    /** Compares the names ignoring case. */
    private static final class IgnoresCase extends ReferenceKernel {

        IgnoresCase(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected boolean nameMatches(String registered, String asked) {
            return registered.equalsIgnoreCase(asked);
        }
    }

    private static ContractCheck localeCheck(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        for (ContractCheck check : new KernelContract(factory).checks()) {
            if (check.name().equals(LOCALE_CHECK)) {
                return check;
            }
        }
        return null;
    }

    @Test
    void referenceKernelPassesTheTurkishLookupCheckRunAlone() {
        // Arrange
        ContractCheck check = localeCheck(fixture -> new ReferenceKernel(fixture));
        assertNotNull(check);

        // Act and Assert
        assertDoesNotThrow(check::run);
    }

    @Test
    void kernelThatFoldsCaseWithTheDefaultLocaleFailsTheCheck() {
        // Arrange
        ContractCheck check = localeCheck(fixture -> new FoldsWithDefaultLocale(fixture));
        assertNotNull(check);

        // Act and Assert
        assertThrows(AssertionError.class, check::run);
    }

    @Test
    void kernelThatIgnoresCaseFailsTheCheck() {
        // Arrange
        ContractCheck check = localeCheck(fixture -> new IgnoresCase(fixture));
        assertNotNull(check);

        // Act and Assert
        assertThrows(AssertionError.class, check::run);
    }

    @Test
    void defaultLocaleIsRestoredWhetherTheCheckPassesOrFails() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(SENTINEL);
            ContractCheck passing = localeCheck(fixture -> new ReferenceKernel(fixture));
            ContractCheck failing = localeCheck(fixture -> new IgnoresCase(fixture));
            assertNotNull(passing);
            assertNotNull(failing);

            // Act
            passing.run();
            assertEquals(SENTINEL, Locale.getDefault());
            assertThrows(AssertionError.class, failing::run);

            // Assert
            assertEquals(SENTINEL, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
        }
    }
}

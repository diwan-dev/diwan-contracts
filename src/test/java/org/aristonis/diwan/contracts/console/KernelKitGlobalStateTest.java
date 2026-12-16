// --- about start ---
// desc: Tests the global-state check of the kernel kit: the reference kernel passes it, a
// kernel that changes the default locale, the default time zone, a system property or
// System.out inside a unit fails exactly that check, and every changed global is restored.
// outline: KernelKitGlobalStateTest, ChangesLocale, ChangesTimeZone, ChangesProperty,
// ReplacesOut
// --- about end ---
package org.aristonis.diwan.contracts.console;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Collections;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.KitCheckNames;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.KernelContract;
import org.aristonis.diwan.contracts.testing.KernelFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.LOCALE)
@ResourceLock(Resources.TIME_ZONE)
@ResourceLock(Resources.SYSTEM_PROPERTIES)
@ResourceLock(Resources.SYSTEM_OUT)
@ResourceLock(Resources.SYSTEM_ERR)
class KernelKitGlobalStateTest {

    private static final String GLOBAL_CHECK = "kernel.global.unitChangesNoGlobalState";
    private static final String PROBE_PROPERTY = "diwan.kit.globalProbe";
    private static final Locale FIRST_LOCALE = Locale.forLanguageTag("de-CH");
    private static final Locale SECOND_LOCALE = Locale.forLanguageTag("fr-CH");
    private static final String FIRST_ZONE = "Asia/Tokyo";
    private static final String SECOND_ZONE = "America/Lima";

    /** Sets another default locale at the start of every unit. */
    private static final class ChangesLocale extends ReferenceKernel {

        ChangesLocale(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            Locale.setDefault(Locale.getDefault().equals(FIRST_LOCALE) ? SECOND_LOCALE
                    : FIRST_LOCALE);
        }
    }

    /** Sets another default time zone at the start of every unit. */
    private static final class ChangesTimeZone extends ReferenceKernel {

        ChangesTimeZone(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            String current = TimeZone.getDefault().getID();
            TimeZone.setDefault(TimeZone.getTimeZone(
                    current.equals(FIRST_ZONE) ? SECOND_ZONE : FIRST_ZONE));
        }
    }

    /** Sets a system property to a new value at the start of every unit. */
    private static final class ChangesProperty extends ReferenceKernel {

        private int counter;

        ChangesProperty(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            counter++;
            System.setProperty(PROBE_PROPERTY, Integer.toString(counter));
        }
    }

    /** Replaces System.out with a new stream at the start of every unit. */
    private static final class ReplacesOut extends ReferenceKernel {

        ReplacesOut(KernelFixture fixture) {
            super(fixture);
        }

        @Override
        protected void onUnitStart() {
            System.setOut(new PrintStream(new ByteArrayOutputStream()));
        }
    }

    private static ContractCheck globalCheck(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        for (ContractCheck check : new KernelContract(factory).checks()) {
            if (check.name().equals(GLOBAL_CHECK)) {
                return check;
            }
        }
        return null;
    }

    private static void expectFailsOnlyTheGlobalCheck(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ContractCheck check = globalCheck(factory);
        assertNotNull(check);
        assertEquals(Collections.singleton(GLOBAL_CHECK),
                KitCheckNames.failedNames(Collections.singletonList(check)));
    }

    @Test
    void referenceKernelPassesTheGlobalStateCheck() {
        // Arrange
        ContractCheck check = globalCheck(fixture -> new ReferenceKernel(fixture));
        assertNotNull(check);

        // Act and Assert
        assertDoesNotThrow(check::run);
    }

    @Test
    void kernelThatChangesTheDefaultLocaleFailsTheGlobalStateCheck() {
        // Arrange
        Locale saved = Locale.getDefault();
        try {
            // Act and Assert
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesLocale(fixture));
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    void kernelThatChangesTheDefaultTimeZoneFailsTheGlobalStateCheck() {
        // Arrange
        TimeZone saved = TimeZone.getDefault();
        try {
            // Act and Assert
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesTimeZone(fixture));
        } finally {
            TimeZone.setDefault(saved);
        }
    }

    @Test
    void kernelThatChangesASystemPropertyFailsTheGlobalStateCheck() {
        // Arrange
        String saved = System.getProperty(PROBE_PROPERTY);
        try {
            // Act and Assert
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesProperty(fixture));
        } finally {
            restoreProperty(saved);
        }
    }

    @Test
    void kernelThatReplacesSystemOutFailsTheGlobalStateCheck() {
        // Arrange
        PrintStream saved = System.out;
        try {
            // Act and Assert
            expectFailsOnlyTheGlobalCheck(fixture -> new ReplacesOut(fixture));
        } finally {
            System.setOut(saved);
        }
    }

    @Test
    void everyChangedGlobalIsRestoredAfterTheBrokenKernelsRan() {
        // Arrange
        Locale savedLocale = Locale.getDefault();
        TimeZone savedZone = TimeZone.getDefault();
        String savedProperty = System.getProperty(PROBE_PROPERTY);
        PrintStream savedOut = System.out;
        try {
            // Act
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesLocale(fixture));
            Locale.setDefault(savedLocale);
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesTimeZone(fixture));
            TimeZone.setDefault(savedZone);
            expectFailsOnlyTheGlobalCheck(fixture -> new ChangesProperty(fixture));
            restoreProperty(savedProperty);
            expectFailsOnlyTheGlobalCheck(fixture -> new ReplacesOut(fixture));
            System.setOut(savedOut);

            // Assert
            assertEquals(savedLocale, Locale.getDefault());
            assertEquals(savedZone, TimeZone.getDefault());
            assertSame(savedOut, System.out);
            assertEquals(savedProperty, System.getProperty(PROBE_PROPERTY));
        } finally {
            Locale.setDefault(savedLocale);
            TimeZone.setDefault(savedZone);
            restoreProperty(savedProperty);
            System.setOut(savedOut);
        }
    }

    @Test
    void referenceKernelLeavesEveryGlobalAsItFoundIt() {
        // Arrange
        Locale savedLocale = Locale.getDefault();
        TimeZone savedZone = TimeZone.getDefault();
        PrintStream savedOut = System.out;
        PrintStream savedErr = System.err;
        String savedProperty = System.getProperty(PROBE_PROPERTY);
        ContractCheck check = globalCheck(fixture -> new ReferenceKernel(fixture));
        assertNotNull(check);

        // Act
        check.run();

        // Assert
        assertEquals(savedLocale, Locale.getDefault());
        assertEquals(savedZone, TimeZone.getDefault());
        assertSame(savedOut, System.out);
        assertSame(savedErr, System.err);
        assertEquals(savedProperty, System.getProperty(PROBE_PROPERTY));
    }

    private static void restoreProperty(String saved) {
        if (saved == null) {
            System.clearProperty(PROBE_PROPERTY);
        } else {
            System.setProperty(PROBE_PROPERTY, saved);
        }
    }
}

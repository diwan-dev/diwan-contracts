// --- about start ---
// desc: Tests that the kernel kit checks are independent: any order gives the same failures for
// the reference kernel and every broken row, each check builds its own kernel, a second run
// gives the same result, and verifyAll leaves the default locale, time zone and system
// properties as it found them and never runs under another locale.
// outline: KernelKitOrderTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ResourceLock(Resources.LOCALE)
@ResourceLock(Resources.TIME_ZONE)
@ResourceLock(Resources.SYSTEM_PROPERTIES)
@ResourceLock(Resources.SYSTEM_OUT)
@ResourceLock(Resources.SYSTEM_ERR)
class KernelKitOrderTest {

    private static final long SHUFFLE_SEED = 20_261_216L;
    private static final String LOCALE_CHECK = "kernel.locale.turkishLookup";
    private static final Locale SENTINEL = Locale.forLanguageTag("de-CH");

    private static Function<KernelFixture, ConsoleKernel> reference() {
        return fixture -> new ReferenceKernel(fixture, ConsoleKernel.DEFAULT_MAX_CALL_DEPTH);
    }

    // Thread rows are left out: several wait out a probe or lock timeout by design, and the
    // broken-kernel table test already runs every row once.
    private static Stream<Arguments> brokenRows() {
        List<BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>>> rows = new ArrayList<>();
        rows.addAll(BrokenKernelLookup.allCases());
        rows.addAll(BrokenKernelValues.allCases());
        List<Arguments> arguments = new ArrayList<>();
        for (BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row : rows) {
            arguments.add(Arguments.of(row.name(), row));
        }
        return arguments.stream();
    }

    private static List<ContractCheck> shuffled(List<ContractCheck> checks) {
        List<ContractCheck> copy = new ArrayList<>(checks);
        Collections.shuffle(copy, new Random(SHUFFLE_SEED));
        return copy;
    }

    private static Map<String, String> propertySnapshot() {
        Map<String, String> snapshot = new HashMap<>();
        for (String name : System.getProperties().stringPropertyNames()) {
            snapshot.put(name, System.getProperty(name));
        }
        return snapshot;
    }

    @Test
    void shuffledOrderIsNotTheNaturalOrder() {
        // Arrange
        List<ContractCheck> natural = new KernelContract(reference()).checks();

        // Act
        List<ContractCheck> mixed = shuffled(natural);

        // Assert
        assertEquals(natural.size(), mixed.size());
        assertNotEquals(natural, mixed);
    }

    @Test
    void referenceKernelPassesEveryCheckInShuffledOrder() {
        // Arrange
        List<ContractCheck> mixed = shuffled(new KernelContract(reference()).checks());

        // Act
        Set<String> failed = KitCheckNames.failedNames(mixed);

        // Assert
        assertTrue(failed.isEmpty(), failed.toString());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenRows")
    void brokenKernelFailsTheSameChecksInShuffledOrder(String name, BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        // Arrange
        List<ContractCheck> natural = new KernelContract(row.factory()).checks();
        List<ContractCheck> mixed = shuffled(new KernelContract(row.factory()).checks());

        // Act
        Set<String> naturalFailed = KitCheckNames.failedNames(natural);
        Set<String> mixedFailed = KitCheckNames.failedNames(mixed);

        // Assert
        assertFalse(naturalFailed.isEmpty(), name);
        assertEquals(naturalFailed, mixedFailed, name);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenRows")
    void brokenKernelGivesTheSameFailuresOnASecondRun(String name, BrokenCase<Function<KernelFixture, ? extends ConsoleKernel>> row) {
        // Arrange
        List<ContractCheck> checks = new KernelContract(row.factory()).checks();

        // Act
        Set<String> first = KitCheckNames.failedNames(checks);
        Set<String> second = KitCheckNames.failedNames(checks);

        // Assert
        assertEquals(first, second, name);
    }

    @Test
    void referenceKernelGivesTheSameResultOnASecondRun() {
        // Arrange
        List<ContractCheck> checks = new KernelContract(reference()).checks();

        // Act
        Set<String> first = KitCheckNames.failedNames(checks);
        Set<String> second = KitCheckNames.failedNames(checks);

        // Assert
        assertTrue(first.isEmpty(), first.toString());
        assertEquals(first, second);
    }

    @Test
    void everyCheckRunBuildsAtLeastOneKernelAndEveryKernelIsDistinct() {
        // Arrange
        AtomicInteger calls = new AtomicInteger();
        Set<ConsoleKernel> built = Collections.newSetFromMap(new IdentityHashMap<>());
        KernelContract kit = new KernelContract(fixture -> {
            calls.incrementAndGet();
            ConsoleKernel kernel = new ReferenceKernel(fixture,
                    ConsoleKernel.DEFAULT_MAX_CALL_DEPTH);
            built.add(kernel);
            return kernel;
        });
        List<ContractCheck> mixed = shuffled(kit.checks());

        // Act
        List<Integer> callsPerCheck = new ArrayList<>();
        for (ContractCheck check : mixed) {
            int before = calls.get();
            check.run();
            callsPerCheck.add(calls.get() - before);
        }

        // Assert
        for (int index = 0; index < mixed.size(); index++) {
            assertTrue(callsPerCheck.get(index) >= 1, mixed.get(index).name());
        }
        assertEquals(calls.get(), built.size(), "a factory call returned a shared kernel");
    }

    @Test
    void verifyAllNeverRunsAnotherLocaleAndSkipsTheTurkishLookupCheck() {
        // Arrange
        Locale saved = Locale.getDefault();
        Locale savedDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale savedFormat = Locale.getDefault(Locale.Category.FORMAT);
        List<Locale> seen = new ArrayList<>();
        KernelContract kit = new KernelContract(fixture -> {
            seen.add(Locale.getDefault());
            return new ReferenceKernel(fixture, ConsoleKernel.DEFAULT_MAX_CALL_DEPTH);
        });
        List<String> names = new ArrayList<>();
        for (ContractCheck check : kit.checks()) {
            names.add(check.name());
        }
        try {
            Locale.setDefault(SENTINEL);

            // Act
            kit.verifyAll();

            // Assert
            assertTrue(names.contains(LOCALE_CHECK));
            // A check may build several kernels; the tr-TR check would show up as a factory
            // call that saw another default locale, which the loop below catches.
            assertTrue(seen.size() >= names.size() - 1);
            for (Locale locale : seen) {
                assertEquals(SENTINEL, locale);
            }
            assertEquals(SENTINEL, Locale.getDefault());
        } finally {
            Locale.setDefault(saved);
            Locale.setDefault(Locale.Category.DISPLAY, savedDisplay);
            Locale.setDefault(Locale.Category.FORMAT, savedFormat);
        }
    }

    @Test
    void verifyAllLeavesLocaleTimeZoneAndSystemPropertiesAsItFoundThem() {
        // Arrange
        KernelContract kit = new KernelContract(reference());
        Locale locale = Locale.getDefault();
        TimeZone zone = TimeZone.getDefault();
        Map<String, String> properties = propertySnapshot();

        // Act
        kit.verifyAll();

        // Assert
        assertEquals(locale, Locale.getDefault());
        assertEquals(zone, TimeZone.getDefault());
        assertEquals(properties, propertySnapshot());
    }
}

// --- about start ---
// desc: The check that a console kernel unit changes no JVM-global state: the default locale,
// the default time zone, the system properties, System.out and System.err read before and after
// a successful unit, a failed unit and an unknown command are the same.
// outline: KernelGlobalChecks, of, unitChangesNoGlobalState, expectSuccess, expectFailure,
// expectUnknown, Globals, read, expectSame, categoryLocales, snapshotProperties
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The check that a unit of a console kernel leaves the global state of the JVM as it found it.
 *
 * <p>The check name is {@code kernel.global.unitChangesNoGlobalState} and never changes once
 * shipped. Before and after a successful unit, a failed unit and an unknown command, through
 * {@code call} and through {@code handle}, the check reads the default locale of every
 * category, the default time zone, the system properties, {@code System.out} and
 * {@code System.err}. The locale and the two streams must be the same objects, and the time
 * zone and the property snapshot must be equal. The check only reads these values and never sets
 * one of them, but a parallel check that sets one of them makes it fail, so the global and locale
 * checks must run on their own, never in parallel with another check.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and the check keeps its data in
 * local variables. A test that runs another thread changing the same global state at the same
 * time can fail the check.
 */
final class KernelGlobalChecks {

    private static final String OUTPUT_LINE = "the global body ran";
    private static final String FAILURE_TEXT = "the global body failed";
    private static final int BODY_STATUS = 2;
    private KernelGlobalChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; the check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.global.unitChangesNoGlobalState",
                () -> unitChangesNoGlobalState(factory)));
        return checks;
    }

    private static void unitChangesNoGlobalState(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String good = KernelNames.exactName();
        String bad = KernelNames.aliasName();
        KernelScene scene = new KernelScene()
                .command(good, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .command(bad, KernelCommands.throwing(new KernelFaults.PlainFault(FAILURE_TEXT)))
                .defaultTo(good);
        ConsoleKernel kernel = scene.start(factory);
        kernel.bootstrap();
        expectSuccess(kernel, good);
        expectFailure(kernel, bad);
        expectUnknown(kernel);
    }

    /** A successful unit through handle and through call; the exact result comes first. */
    private static void expectSuccess(ConsoleKernel kernel, String name) {
        Globals before = Globals.read();
        KernelExpect.Run called = KernelExpect.call(
                kernel, KernelNames.fresh(name), Collections.<String>emptyList());
        KernelExpect.exactLine(called.text(), OUTPUT_LINE);
        Verify.isTrue(called.status() == BODY_STATUS, "call did not return the body status");
        before.expectSame(Globals.read(), "a successful call");
        KernelExpect.Run handled = KernelExpect.handle(
                kernel, KernelExpect.tokens(KernelNames.fresh(name)));
        KernelExpect.exactLine(handled.text(), OUTPUT_LINE);
        Verify.isTrue(handled.status() == BODY_STATUS, "handle did not return the body status");
        before.expectSame(Globals.read(), "a successful handle");
    }

    /** A failed unit: handle reports it, call may let the failure through. */
    private static void expectFailure(ConsoleKernel kernel, String name) {
        Globals before = Globals.read();
        KernelExpect.Run handled = KernelExpect.handle(
                kernel, KernelExpect.tokens(KernelNames.fresh(name)));
        Verify.isTrue(handled.status() == KernelExpect.FAILURE_STATUS,
                "handle did not return status 1 for a failed unit");
        before.expectSame(Globals.read(), "a failed handle");
        try {
            KernelExpect.call(kernel, KernelNames.fresh(name), Collections.<String>emptyList());
        } catch (RuntimeException expectedFailure) {
            // The failed unit may surface through call; only the global state is checked here.
            before.expectSame(Globals.read(), "a failed call");
            return;
        }
        before.expectSame(Globals.read(), "a failed call");
    }

    /** An unknown command through handle and through call. */
    private static void expectUnknown(ConsoleKernel kernel) {
        Globals before = Globals.read();
        String missing = KernelNames.missingName();
        KernelExpect.Run handled = KernelExpect.handle(kernel, KernelExpect.tokens(missing));
        Verify.isTrue(handled.status() == KernelExpect.FAILURE_STATUS,
                "handle did not return status 1 for an unknown name");
        before.expectSame(Globals.read(), "an unknown handle");
        KernelExpect.expectUsage(() -> kernel.call(
                KernelNames.fresh(missing), Collections.<String>emptyList(),
                new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter())));
        before.expectSame(Globals.read(), "an unknown call");
    }

    /** What one read of the global state saw; compared with a later read. */
    private static final class Globals {

        private final List<Locale> locales;
        private final TimeZone zone;
        private final Map<String, Object> properties;
        private final PrintStream out;
        private final PrintStream err;

        private Globals(List<Locale> locales, TimeZone zone, Map<String, Object> properties,
                PrintStream out, PrintStream err) {
            this.locales = locales;
            this.zone = zone;
            this.properties = properties;
            this.out = out;
            this.err = err;
        }

        /** Reads the zone first, because the first read of it may add a system property. */
        static Globals read() {
            TimeZone zone = TimeZone.getDefault();
            return new Globals(categoryLocales(), zone, snapshotProperties(), System.out,
                    System.err);
        }

        void expectSame(Globals after, String unit) {
            for (int index = 0; index < locales.size(); index++) {
                Verify.isTrue(locales.get(index) == after.locales.get(index),
                        unit + " changed a default locale");
            }
            Verify.isTrue(zone.equals(after.zone), unit + " changed the default time zone");
            Verify.isTrue(properties.equals(after.properties),
                    unit + " changed a system property");
            Verify.isTrue(out == after.out, unit + " replaced System.out");
            Verify.isTrue(err == after.err, unit + " replaced System.err");
        }
    }

    private static List<Locale> categoryLocales() {
        List<Locale> locales = new ArrayList<>();
        locales.add(Locale.getDefault());
        for (Locale.Category category : Locale.Category.values()) {
            locales.add(Locale.getDefault(category));
        }
        return locales;
    }

    private static Map<String, Object> snapshotProperties() {
        Properties properties = System.getProperties();
        Map<String, Object> copy = new TreeMap<>();
        synchronized (properties) {
            for (Map.Entry<Object, Object> entry : properties.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return copy;
    }
}

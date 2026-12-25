// --- about start ---
// desc: The one console kernel check that changes the JVM default locale: under Turkish a
// command is still found only by its exact name, and the listed names keep their compareTo
// order.
// outline: KernelLocaleChecks, of, turkishLookup, expectRan, expectUnknown
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitLocale;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The locale check of the console kernel kit: a kernel that folds the case of a name with the
 * default locale finds a command by a dotted or dotless i form under Turkish, and fails it.
 *
 * <p>The check name is {@code kernel.locale.turkishLookup} and never changes once shipped. The
 * check runs its body inside {@code KitLocale}, the only place that changes the default locale,
 * which restores it in a {@code finally} block. It is not part of {@code verifyAll}, so a client
 * runs it alone and never in parallel with a test that depends on the default locale.
 *
 * <p>Thread safety: not thread-safe; the class holds no state, and the check it lists changes the
 * default locale of the whole JVM while it runs.
 */
final class KernelLocaleChecks {

    /** The name of the one check of this group. */
    static final String TURKISH_LOOKUP = "kernel.locale.turkishLookup";

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final String OUTPUT_LINE = "the locale body ran";
    private static final int BODY_STATUS = 4;
    private KernelLocaleChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; the check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(TURKISH_LOOKUP,
                () -> KitLocale.with(TURKISH, () -> turkishLookup(factory))));
        return checks;
    }

    private static void turkishLookup(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String exact = KernelNames.exactName();
        KernelScene scene = new KernelScene().defaultTo(exact);
        scene.command(exact, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS));
        for (String name : KernelNames.namesGroup()) {
            scene.command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS));
        }
        ConsoleKernel kernel = scene.start(factory);
        expectRan(KernelExpect.call(
                kernel, KernelNames.fresh(exact), Collections.<String>emptyList()));
        for (String asked : KernelNames.caseAndFoldAsks()) {
            expectUnknown(kernel, asked);
        }
        List<String> expected = new ArrayList<>(KernelNames.namesGroup());
        expected.add(exact);
        Collections.sort(expected);
        Verify.isTrue(expected.equals(KernelExpect.commandNames(kernel)),
                "commandNames lost its String.compareTo order under the Turkish locale");
    }

    private static void expectRan(KernelExpect.Run ran) {
        KernelExpect.exactLine(ran.text(), OUTPUT_LINE);
        Verify.isTrue(ran.status() == BODY_STATUS,
                "call did not run the exact name under the Turkish locale");
    }

    private static void expectUnknown(ConsoleKernel kernel, String asked) {
        KernelExpect.expectUsage(
                () -> kernel.call(
                        KernelNames.fresh(asked), Collections.<String>emptyList(),
                        new PrintWriter(new StringWriter()),
                        new PrintWriter(new StringWriter())));
        List<String> tokens = new ArrayList<>();
        tokens.add(KernelNames.fresh(asked));
        KernelExpect.Run ran = KernelExpect.handle(kernel, tokens);
        Verify.isTrue(ran.status() == KernelExpect.FAILURE_STATUS
                        && !ran.text().contains(OUTPUT_LINE),
                "handle ran a command for a name that only differs by case under Turkish");
    }
}

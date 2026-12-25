// --- about start ---
// desc: The checks of how a console kernel finds a command by name: a name built at run time
// runs by exactly that name, through call and through handle, an alias runs the body of its
// name, and a prefix, another case, a padded name or a pattern-looking name is unknown.
// outline: KernelLookupChecks, of, exactNameRuns, aliasRunsSameBody, prefixIsUnknown,
// caseAndFoldIsUnknown, paddedNameIsUnknown, patternNameIsUnknown, expectUnknown, expectRan
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the lookup of a command by name: a kit command registered under a name built at
 * run time runs by exactly that name, and an alias runs the same body as the name it stands for.
 *
 * <p>Check names have the shape {@code kernel.lookup.<rule>} and never change once shipped.
 * Every check builds its own scene and its own kernel from the factory, so no check depends on
 * another. A check that asks with an equal copy of a name builds the copy with
 * {@link KernelNames#fresh}, so a kernel that compares names by identity fails it.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelLookupChecks {

    private static final String OUTPUT_LINE = "the lookup body ran";
    private static final int BODY_STATUS = 3;
    private KernelLookupChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.lookup.exactNameRuns",
                () -> exactNameRuns(factory)));
        checks.add(new ContractCheck("kernel.lookup.aliasRunsSameBody",
                () -> aliasRunsSameBody(factory)));
        checks.add(new ContractCheck("kernel.lookup.prefixIsUnknown",
                () -> prefixIsUnknown(factory)));
        checks.add(new ContractCheck("kernel.lookup.caseAndFoldIsUnknown",
                () -> caseAndFoldIsUnknown(factory)));
        checks.add(new ContractCheck("kernel.lookup.paddedNameIsUnknown",
                () -> paddedNameIsUnknown(factory)));
        checks.add(new ContractCheck("kernel.lookup.patternNameIsUnknown",
                () -> patternNameIsUnknown(factory)));
        return checks;
    }

    private static void exactNameRuns(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        expectRan(
                KernelExpect.call(
                        kernel, KernelNames.fresh(name), Collections.<String>emptyList()),
                "call did not run the command registered under an equal name");
        expectRan(KernelExpect.handle(kernel, KernelExpect.tokens(KernelNames.fresh(name))),
                "handle did not run the command registered under an equal first token");
    }

    private static void aliasRunsSameBody(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        String name = KernelNames.exactName();
        String alias = KernelNames.aliasName();
        KernelScene scene = new KernelScene()
                .command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS))
                .alias(alias, name)
                .defaultTo(name);
        ConsoleKernel kernel = scene.start(factory);
        expectRan(
                KernelExpect.call(
                        kernel, KernelNames.fresh(alias), Collections.<String>emptyList()),
                "call did not run the body of the name behind an equal alias");
        expectRan(KernelExpect.handle(kernel, KernelExpect.tokens(KernelNames.fresh(alias))),
                "handle did not run the body of the name behind an equal alias token");
    }

    private static void prefixIsUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        expectUnknown(factory, names(KernelNames.exactName()), KernelNames.prefixAsks());
    }

    private static void caseAndFoldIsUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        expectUnknown(factory, names(KernelNames.exactName()), KernelNames.caseAndFoldAsks());
    }

    private static void paddedNameIsUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        expectUnknown(factory, names(KernelNames.exactName()), KernelNames.paddedAsks());
    }

    private static void patternNameIsUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory) {
        expectUnknown(factory, KernelNames.patternRegistered(), KernelNames.patternAsks());
    }

    /**
     * Registers the names, proves the first one runs exactly, then asks for every unknown name
     * through call and through handle.
     */
    private static void expectUnknown(
            Function<KernelFixture, ? extends ConsoleKernel> factory,
            List<String> registered,
            List<String> asks) {
        KernelScene scene = new KernelScene();
        for (String name : registered) {
            scene.command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS));
        }
        scene.defaultTo(registered.get(0));
        ConsoleKernel kernel = scene.start(factory);
        expectRan(
                KernelExpect.call(
                        kernel, registered.get(0), Collections.<String>emptyList()),
                "call did not run the registered name before the unknown names were asked");
        for (String asked : asks) {
            KernelExpect.expectUsage(
                    () -> kernel.call(
                            KernelNames.fresh(asked), Collections.<String>emptyList(),
                            new PrintWriter(new StringWriter()),
                            new PrintWriter(new StringWriter())));
            KernelExpect.Run ran = KernelExpect.handle(
                    kernel, KernelExpect.tokens(KernelNames.fresh(asked)));
            KernelExpect.expectOneFailureLine(ran, "for an unknown name");
            Verify.isTrue(!ran.text().contains(OUTPUT_LINE),
                    "handle ran a command body for an unknown name");
        }
    }

    private static List<String> names(String first) {
        List<String> names = new ArrayList<>();
        names.add(first);
        return names;
    }

    /** The exact line and status of the body must come back, whatever name reached it. */
    private static void expectRan(KernelExpect.Run ran, String message) {
        KernelExpect.exactLine(ran.text(), OUTPUT_LINE);
        Verify.isTrue(ran.status() == BODY_STATUS, message);
    }
}

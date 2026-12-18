// --- about start ---
// desc: The checks of the command names a console kernel lists: the list holds exactly the
// registered command names and aliases once each, it is in String.compareTo order, so upper
// case comes before lower case and kit.10 before kit.2, it is read-only, and each call returns
// a new snapshot that no change to an earlier list reaches.
// outline: KernelNameChecks, of, exactSet, compareToOrder, readOnly, snapshot, expectSorted,
// scene, expectedNames, indexCount
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import org.aristonis.diwan.contracts.console.ConsoleKernel;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of {@link ConsoleKernel#commandNames()}: the names of the commands and aliases come
 * back exactly, once each, in the order of {@link String#compareTo(String)}.
 *
 * <p>Check names have the shape {@code kernel.names.<rule>} and never change once shipped. Every
 * check builds its own scene with the four names of {@link KernelNames#namesGroup()}, registered
 * in an order that is neither the compareTo order nor a case-insensitive order, plus one alias,
 * and its own kernel from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class KernelNameChecks {

    private static final String OUTPUT_LINE = "the names body ran";
    private static final int BODY_STATUS = 2;

    private KernelNameChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the factory of the implementation under test; each check builds its own
     *     kernel from it, and this method never calls it
     * @return the checks of this group in a new list a caller may extend; never null
     */
    static List<ContractCheck> of(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("kernel.names.exactSet", () -> exactSet(factory)));
        checks.add(new ContractCheck("kernel.names.compareToOrder",
                () -> compareToOrder(factory)));
        checks.add(new ContractCheck("kernel.names.readOnly", () -> readOnly(factory)));
        checks.add(new ContractCheck("kernel.names.snapshot", () -> snapshot(factory)));
        return checks;
    }

    private static void exactSet(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = scene().start(factory);
        List<String> expected = expectedNames();
        List<String> names = KernelExpect.commandNames(kernel);
        Verify.isTrue(names.size() == expected.size(),
                "commandNames did not hold exactly the command names and the alias");
        for (String name : expected) {
            Verify.isTrue(indexCount(names, name) == 1,
                    "commandNames did not hold each registered name exactly once");
        }
    }

    private static void compareToOrder(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = scene().start(factory);
        expectSorted(KernelExpect.commandNames(kernel));
    }

    private static void readOnly(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = scene().start(factory);
        List<String> names = KernelExpect.commandNames(kernel);
        expectSorted(names);
        ReadOnlyProbe.assertReadOnly(names, "commandNames");
    }

    private static void snapshot(Function<KernelFixture, ? extends ConsoleKernel> factory) {
        ConsoleKernel kernel = scene().start(factory);
        List<String> first = KernelExpect.commandNames(kernel);
        expectSorted(first);
        List<String> second = KernelExpect.commandNames(kernel);
        expectSorted(second);
        Verify.isTrue(first != second, "commandNames returned the same list on two calls");
        try {
            first.set(0, KernelNames.fresh(first.get(0)) + KernelNames.fresh("x"));
        } catch (RuntimeException refused) {
            // A read-only list refuses the change; the read-only check covers that rule.
        }
        List<String> third = KernelExpect.commandNames(kernel);
        expectSorted(third);
        Verify.isTrue(third != first && third != second,
                "commandNames returned an earlier list again on a later call");
        expectSorted(second);
    }

    /** The list must equal the registered names sorted by String.compareTo, exactly. */
    private static void expectSorted(List<String> names) {
        List<String> expected = expectedNames();
        Collections.sort(expected);
        Verify.isTrue(expected.equals(names),
                "commandNames was not in String.compareTo order with the exact names");
    }

    /** Registers the four names in their insertion order and the alias behind the first one. */
    private static KernelScene scene() {
        List<String> group = KernelNames.namesGroup();
        KernelScene scene = new KernelScene();
        for (String name : group) {
            scene.command(name, KernelCommands.writeLine(OUTPUT_LINE, BODY_STATUS));
        }
        return scene.alias(KernelNames.aliasName(), group.get(0)).defaultTo(group.get(0));
    }

    /** The registered command names and the alias in registration order, as a new list. */
    private static List<String> expectedNames() {
        List<String> expected = new ArrayList<>(KernelNames.namesGroup());
        expected.add(KernelNames.aliasName());
        return expected;
    }

    private static int indexCount(List<String> names, String wanted) {
        int count = 0;
        for (String name : names) {
            if (wanted.equals(name)) {
                count++;
            }
        }
        return count;
    }
}

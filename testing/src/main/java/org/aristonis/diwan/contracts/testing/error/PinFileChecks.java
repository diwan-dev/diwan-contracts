// --- about start ---
// desc: The file-side checks of the error-code pin: present, not empty, well formed, no repeats.
// outline: PinFileChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the pin file itself: it exists, is not empty, is well formed and has no repeats.
 *
 * <p>Each check reads the pin on its own, so the kit holds no parsed state and running a check
 * twice reads the file twice. Every text that reaches a failure message goes through {@link
 * PinLine#shown(String)}. A check that finds several problems reports them all in one failure.
 *
 * <p>Check names have the shape {@code pin.file.<rule>} and never change once shipped. The
 * duplicate check also reports two enum constants that return the same code.
 */
final class PinFileChecks {

    private static final String GROUP = "pin.file.";

    private PinFileChecks() {}

    /**
     * Builds the checks of this group, in their shipped order.
     *
     * @param spec the input of the kit; not null
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(PinSpec spec) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(GROUP + "present", () -> present(spec)));
        checks.add(new ContractCheck(GROUP + "notEmpty", () -> notEmpty(spec)));
        checks.add(new ContractCheck(GROUP + "wellFormed", () -> wellFormed(spec)));
        checks.add(new ContractCheck(GROUP + "noDuplicateCodes", () -> noDuplicateCodes(spec)));
        return Collections.unmodifiableList(checks);
    }

    private static void present(PinSpec spec) {
        PinFile.read(spec).failIfUnavailable();
    }

    private static void notEmpty(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Verify.isTrue(!lines.isEmpty(), "the pin file holds no pin line");
    }

    private static void wellFormed(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        int extraColumns = spec.columns().size();
        List<String> problems = new ArrayList<>();
        for (PinLine line : lines) {
            String reason = line.problem(extraColumns);
            if (reason != null) {
                problems.add("line " + line.number() + ": " + PinLine.shown(reason));
            }
        }
        Verify.noProblems(problems);
    }

    private static void noDuplicateCodes(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Map<String, Integer> firstLineOf = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (PinLine line : lines) {
            String code = line.tokens().get(0);
            Integer first = firstLineOf.get(code);
            if (first == null) {
                firstLineOf.put(code, line.number());
            } else {
                problems.add(
                        "code "
                                + PinLine.shown(code)
                                + " is on lines "
                                + first
                                + " and "
                                + line.number());
            }
        }
        addConstantDuplicates(spec, problems);
        Verify.noProblems(problems);
    }

    private static void addConstantDuplicates(PinSpec spec, List<String> problems) {
        Map<String, Integer> firstPositionOf = new HashMap<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            String code = each.code();
            if (code == null) {
                continue;
            }
            Integer first = firstPositionOf.get(code);
            if (first == null) {
                firstPositionOf.put(code, each.position());
            } else {
                problems.add(
                        "code "
                                + PinLine.shown(code)
                                + " is returned by constants "
                                + first
                                + " and "
                                + each.position());
            }
        }
    }
}

// --- about start ---
// desc: The enum-side checks of the error-code pin: unpinned, removed, kind, keys, columns.
// outline: PinEnumChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks that compare the enum constants with the pin file: every code is pinned, no pinned
 * code is gone, and the kind, the context keys and the extra columns agree.
 *
 * <p>Each check reads the pin and lists the constants on its own, so the kit holds no parsed
 * state.
 * Code identity uses the first token of every pin line. The value checks look only at well-formed
 * lines whose code has a constant, because a malformed line is reported once by the file checks.
 * A code returned by two constants is compared through the first one; the file checks report the
 * repeat. Context keys are compared by position and never sorted. No message holds a context key,
 * a column value, a path or an exception text; texts that come from the pin go through {@link
 * PinLine#shown(String)}.
 *
 * <p>Check names have the shape {@code pin.enum.<rule>} and never change once shipped.
 */
final class PinEnumChecks {

    private static final String GROUP = "pin.enum.";

    private PinEnumChecks() {}

    /**
     * Builds the checks of this group, in their shipped order.
     *
     * @param spec the input of the kit; not null
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(PinSpec spec) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(GROUP + "noUnpinnedCode", () -> noUnpinnedCode(spec)));
        checks.add(new ContractCheck(GROUP + "noRemovedCode", () -> noRemovedCode(spec)));
        checks.add(new ContractCheck(GROUP + "kind", () -> kind(spec)));
        checks.add(new ContractCheck(GROUP + "contextKeys", () -> contextKeys(spec)));
        if (!spec.columns().isEmpty()) {
            checks.add(new ContractCheck(GROUP + "extraColumns", () -> extraColumns(spec)));
        }
        return Collections.unmodifiableList(checks);
    }

    private static void noUnpinnedCode(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Set<String> pinned = pinnedCodes(lines);
        Set<String> reported = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            String code = each.code();
            if (!each.isWritableCode()) {
                problems.add(
                        "constant "
                                + each.position()
                                + " of "
                                + each.enumClassName()
                                + " returns a code that cannot be written on a pin line ("
                                + (code == null ? "null" : PinLine.shown(code))
                                + ")");
            } else if (!pinned.contains(code) && reported.add(code)) {
                problems.add("code " + PinLine.shown(code) + " has no pin line");
            }
        }
        Verify.noProblems(problems);
    }

    private static void noRemovedCode(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Set<String> known = new HashSet<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            if (each.code() != null) {
                known.add(each.code());
            }
        }
        List<String> problems = new ArrayList<>();
        for (PinLine line : lines) {
            String code = line.tokens().get(0);
            if (!known.contains(code)) {
                problems.add(
                        "line " + line.number() + " code " + PinLine.shown(code)
                                + " has no enum constant");
            }
        }
        Verify.noProblems(problems);
    }

    private static void kind(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Map<String, String> kindOf = new HashMap<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            if (each.isWritableCode() && !kindOf.containsKey(each.code())) {
                kindOf.put(each.code(), each.kind().name());
            }
        }
        int extraColumns = spec.columns().size();
        List<String> problems = new ArrayList<>();
        for (PinLine line : lines) {
            String code = line.tokens().get(0);
            if (line.problem(extraColumns) != null || !kindOf.containsKey(code)) {
                continue;
            }
            String pinnedKind = line.tokens().get(PinLine.KIND_INDEX);
            if (!pinnedKind.equals(kindOf.get(code))) {
                problems.add(
                        "line " + line.number() + " code " + PinLine.shown(code)
                                + ": pinned kind " + PinLine.shown(pinnedKind)
                                + ", enum kind " + kindOf.get(code));
            }
        }
        Verify.noProblems(problems);
    }

    private static void contextKeys(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        Map<String, List<String>> keysOf = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            if (!each.isWritableCode() || keysOf.containsKey(each.code())) {
                continue;
            }
            List<String> keys = each.contextKeysSnapshot();
            int bad = firstUnwritable(keys);
            if (bad < 0) {
                keysOf.put(each.code(), keys);
            } else {
                keysOf.put(each.code(), null);
                problems.add(
                        "code " + PinLine.shown(each.code())
                                + ": the context key at position " + (bad + 1)
                                + " cannot be written on a pin line");
            }
        }
        compareKeys(spec, lines, keysOf, problems);
        Verify.noProblems(problems);
    }

    private static void compareKeys(
            PinSpec spec,
            List<PinLine> lines,
            Map<String, List<String>> keysOf,
            List<String> problems) {
        int extraColumns = spec.columns().size();
        for (PinLine line : lines) {
            String code = line.tokens().get(0);
            List<String> enumKeys = keysOf.get(code);
            if (enumKeys == null || line.problem(extraColumns) != null) {
                continue;
            }
            List<String> pinnedKeys = line.keys();
            if (!pinnedKeys.equals(enumKeys)) {
                problems.add(
                        "line " + line.number() + " code " + PinLine.shown(code)
                                + ": context keys differ (pinned " + pinnedKeys.size()
                                + ", enum " + enumKeys.size()
                                + ", first difference at position "
                                + firstDifference(pinnedKeys, enumKeys) + ")");
            }
        }
    }

    private static void extraColumns(PinSpec spec) {
        List<PinLine> lines = PinFile.read(spec).linesOrFail();
        List<PinSpec.Column> columns = spec.columns();
        Map<String, List<String>> valuesOf = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (PinConstant each : PinConstant.listOf(spec)) {
            if (each.isWritableCode() && !valuesOf.containsKey(each.code())) {
                valuesOf.put(each.code(), columnValues(each, columns, problems));
            }
        }
        for (PinLine line : lines) {
            List<String> values = valuesOf.get(line.tokens().get(0));
            if (values == null || line.problem(columns.size()) != null) {
                continue;
            }
            for (int i = 0; i < columns.size(); i++) {
                String value = values.get(i);
                if (value != null && !value.equals(line.tokens().get(PinLine.FIXED_COLUMNS + i))) {
                    problems.add(
                            "line " + line.number() + " code "
                                    + PinLine.shown(line.tokens().get(0))
                                    + ": column " + PinLine.shown(columns.get(i).name())
                                    + " differs");
                }
            }
        }
        Verify.noProblems(problems);
    }

    private static List<String> columnValues(
            PinConstant each, List<PinSpec.Column> columns, List<String> problems) {
        List<String> values = new ArrayList<>();
        for (PinSpec.Column column : columns) {
            String value = column.function().apply(each.constant());
            if (PinLine.isWritableToken(value)) {
                values.add(value);
            } else {
                values.add(null);
                problems.add(
                        "code " + PinLine.shown(each.code()) + ": the value of column "
                                + PinLine.shown(column.name())
                                + " cannot be written on a pin line");
            }
        }
        return values;
    }

    private static Set<String> pinnedCodes(List<PinLine> lines) {
        Set<String> codes = new HashSet<>();
        for (PinLine line : lines) {
            codes.add(line.tokens().get(0));
        }
        return codes;
    }

    private static int firstUnwritable(List<String> keys) {
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            if (!PinLine.isWritableToken(key)
                    || key.equals(PinLine.NO_KEYS)
                    || key.indexOf(PinLine.KEY_SEPARATOR) >= 0) {
                return i;
            }
        }
        return -1;
    }

    private static int firstDifference(List<String> pinned, List<String> actual) {
        int shorter = Math.min(pinned.size(), actual.size());
        for (int i = 0; i < shorter; i++) {
            if (!pinned.get(i).equals(actual.get(i))) {
                return i + 1;
            }
        }
        return shorter + 1;
    }
}

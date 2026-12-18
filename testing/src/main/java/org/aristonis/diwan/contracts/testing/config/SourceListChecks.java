// --- about start ---
// desc: The list-read checks of the source contract: element order and not-a-list cases.
// outline: SourceListChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the list reads of a source: element order, empty lists and the not-a-list cases.
 *
 * <p>Check names have the shape {@code source.list.<rule>} and never change once shipped.
 */
final class SourceListChecks {

    private static final String GROUP = "source.list.";
    private static final String LIST = "servers";

    private SourceListChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("numericOrder", () -> numericOrder(factory)));
        checks.add(check("missingIsEmpty", () -> missingIsEmpty(factory)));
        checks.add(check("singleValueNotAList", () -> singleValueNotAList(factory)));
        checks.add(check("gapNotAList", () -> gapNotAList(factory)));
        checks.add(check("leadingZeroNotAList", () -> leadingZeroNotAList(factory)));
        checks.add(check("negativeIndexNotAList", () -> negativeIndexNotAList(factory)));
        checks.add(check("nonNumericSiblingNotAList", () -> nonNumericSiblingNotAList(factory)));
        checks.add(check("storedNullChildNotAList", () -> storedNullChildNotAList(factory)));
        checks.add(check("noCommaSplit", () -> noCommaSplit(factory)));
        checks.add(check("unmodifiable", () -> unmodifiable(factory)));
        checks.add(check("keysShowIndexes", () -> keysShowIndexes(factory)));
        return Collections.unmodifiableList(new ArrayList<>(checks));
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static void numericOrder(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        // Every index 0..10 is present, written in reverse, so string order and numeric order differ.
        Map<String, String> entries = new LinkedHashMap<>();
        List<String> expected = new ArrayList<>();
        for (int index = 10; index >= 0; index--) {
            entries.put(LIST + "." + index, "v" + index);
        }
        for (int index = 0; index <= 10; index++) {
            expected.add("v" + index);
        }
        ConfigSource config = ConfigVerify.source(factory, entries);

        List<String> list = config.getStringList(LIST);

        Verify.isTrue(list.equals(expected),
                "the list is not in numeric index order 0, 1, 2, ..., 10");
    }

    private static void missingIsEmpty(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(factory, Verify.entries("other", "x"));

        List<String> list = config.getStringList(LIST);

        Verify.isTrue(list != null && list.isEmpty(), "a missing key is not an empty list");
    }

    private static void singleValueNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(factory, Verify.entries(LIST, "a,b"));

        expectNotAList(config);
    }

    private static void gapNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".2", "c"));

        expectNotAList(config);
    }

    private static void leadingZeroNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".01", "b"));

        expectNotAList(config);
    }

    private static void negativeIndexNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".-1", "b"));

        expectNotAList(config);
    }

    private static void nonNumericSiblingNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".name", "b"));

        expectNotAList(config);
    }

    private static void storedNullChildNotAList(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        // A stored null is a child without text, so it leaves a hole in the list.
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".1", null));

        expectNotAList(config);
    }

    private static void noCommaSplit(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a,b", LIST + ".1", "c"));

        List<String> list = config.getStringList(LIST);

        Verify.isTrue(list.equals(Arrays.asList("a,b", "c")),
                "an indexed child was split on commas instead of read as one element");
    }

    private static void unmodifiable(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(
                factory, Verify.entries(LIST + ".0", "a", LIST + ".1", "b"));
        List<String> list = config.getStringList(LIST);

        try {
            list.add("c");
        } catch (UnsupportedOperationException expected) {
            return;
        }
        Verify.fail("the list returned by getStringList can be modified");
    }

    private static void keysShowIndexes(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource config = ConfigVerify.source(factory, Verify.entries(
                LIST + ".0", "a", LIST + ".1", "b", LIST + ".2", "c"));

        Verify.isTrue(config.keys(LIST).equals(new HashSet<>(Arrays.asList("0", "1", "2"))),
                "keys of a list key do not show the indexes 0 to n-1");
    }

    private static void expectNotAList(ConfigSource config) {
        DiwanContractsConfigNotAListException error = ConfigVerify.expectConfig(
                DiwanContractsConfigNotAListException.class,
                DiwanContractsErrorCode.CONFIG_NOT_A_LIST, () -> config.getStringList(LIST));
        Verify.isTrue(LIST.equals(error.context().get("key")),
                "the not-a-list error does not name the key of the list");
    }
}

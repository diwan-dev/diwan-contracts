// --- about start ---
// desc: The snapshot checks of the source contract: a branch reads like its parent, errors name
// the full key, depth and prefix() follow the parent, and results are read-only and hide values.
// outline: SourceSnapshotChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of {@code ConfigSource.snapshot(prefix)} and {@code prefix()}: a snapshot reads like
 * its parent at the full key, names the full key in its errors, counts depth with its prefix,
 * handles the odd shapes of a branch, and returns read-only results that hide values.
 *
 * <p>Check names have the shape {@code source.snapshot.<rule>} and never change once shipped.
 * Every check first proves the exact content of one branch of the sample ({@code a.b.x},
 * {@code a.b.y.z}, {@code a.b.w} and the sibling {@code a.c}), so a snapshot that is always empty
 * fails every check and not only the first. The depth limit is read from {@code maxKeyDepth()},
 * never from the default constant.
 */
final class SourceSnapshotChecks {

    private static final String GROUP = "source.snapshot.";
    private static final String BRANCH = "a.b";
    private static final String TEXT = "deep-text";
    private static final String SECRET = "s3cret-token-value";
    private static final String HOST = "db.internal.example";
    private static final String BACKSLASH_SEGMENT = "back\\slash";
    private static final int BRANCH_SEGMENTS = 2;
    private static final int EXTRA_SEGMENTS = 5;
    private static final String[] MALFORMED_PREFIXES = {".", "a.", ".a", "a..b"};

    /** The enum read through a snapshot. */
    enum Mode { FAST, SLOW }

    private SourceSnapshotChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check
     *     builds its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("readsEqualParent", () -> readsEqualParent(factory)));
        checks.add(check("errorsNameFullKey", () -> errorsNameFullKey(factory)));
        checks.add(check("prefixAndNesting", () -> prefixAndNesting(factory)));
        checks.add(check("depthFollowsParent", () -> depthFollowsParent(factory)));
        checks.add(check("emptyPrefixIsWhole", () -> emptyPrefixIsWhole(factory)));
        checks.add(check("badPrefixRefused", () -> badPrefixRefused(factory)));
        checks.add(check("emptyBranches", () -> emptyBranches(factory)));
        checks.add(check("listOrder", () -> listOrder(factory)));
        checks.add(check("falsyChildren", () -> falsyChildren(factory)));
        checks.add(check("siblingPrefix", () -> siblingPrefix(factory)));
        checks.add(check("specialNames", () -> specialNames(factory)));
        checks.add(check("keysUnmodifiable", () -> keysUnmodifiable(factory)));
        checks.add(check("toStringHidesValues", () -> toStringHidesValues(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static Map<String, String> sample() {
        return Verify.entries("a.b.x", "1", "a.b.y.z", "2", "a.b.w", "4", "a.c", "3");
    }

    private static void proveBranch(ConfigSource snapshot) {
        Verify.same(Optional.of("1"), snapshot.get("x"), "the value of x in the branch a.b");
        Verify.same(Optional.of("2"), snapshot.get("y.z"), "the value of y.z in the branch a.b");
        Verify.same(Optional.of("4"), snapshot.get("w"), "the value of w in the branch a.b");
        Verify.same(names("w", "x", "y"), sortedNamesOf(snapshot, ""), "keys of the branch a.b");
        Verify.same(names("z"), sortedNamesOf(snapshot, "y"), "keys(\"y\") of the branch a.b");
    }

    private static List<String> namesOf(ConfigSource source, String prefix) {
        Set<String> set = source.keys(prefix);
        Verify.isTrue(set != null, "keys must never return null");
        return new ArrayList<>(set);
    }

    private static List<String> sortedNamesOf(ConfigSource source, String prefix) {
        List<String> list = namesOf(source, prefix);
        Collections.sort(list);
        return list;
    }

    private static List<String> names(String... names) {
        return new ArrayList<>(Arrays.asList(names));
    }

    private static void readsEqualParent(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.putAll(Verify.entries("t.flag", "true", "t.span", "PT30S", "t.mode", "FAST",
                "t.list.0", "p", "t.list.1", "q"));
        ConfigSource parent = ConfigVerify.source(factory, entries);
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        for (String key : Arrays.asList("x", "y.z", "w", "missing")) {
            sameAsParent(parent, branch, key);
        }
        Verify.same(parent.require("a.b.x"), branch.require("x"), "require of x");
        ConfigSource typed = parent.snapshot("t");
        Verify.same(Optional.of(true), typed.getBoolean("flag"), "getBoolean of t.flag");
        Verify.same(Optional.of(Duration.ofSeconds(30)), typed.getDuration("span"), "getDuration");
        Verify.same(Optional.of(Mode.FAST), typed.getEnum("mode", Mode.class), "getEnum");
        Verify.same(names("p", "q"), new ArrayList<>(typed.getStringList("list")),
                "getStringList of t.list");
    }

    private static void sameAsParent(ConfigSource parent, ConfigSource branch, String key) {
        String full = BRANCH + "." + key;
        Verify.same(parent.get(full), branch.get(key), "get of " + key);
        Verify.same(parent.getString(full), branch.getString(key), "getString of " + key);
        Verify.same(parent.getInt(full), branch.getInt(key), "getInt of " + key);
        Verify.same(parent.getLong(full), branch.getLong(key), "getLong of " + key);
        Verify.same(parent.getDouble(full), branch.getDouble(key), "getDouble of " + key);
        Verify.same(parent.get(full, Integer.class), branch.get(key, Integer.class),
                "get with a class of " + key);
    }

    private static void errorsNameFullKey(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.put("e.f.bad", SECRET);
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        ConfigSource snapshot = parent.snapshot("e.f");
        expectNamed(DiwanContractsConfigKeyMissingException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MISSING, "e.f.missing",
                () -> snapshot.require("missing"));
        DiwanContractsConfigValueInvalidException invalid =
                expectNamed(DiwanContractsConfigValueInvalidException.class,
                        DiwanContractsErrorCode.CONFIG_VALUE_INVALID, "e.f.bad",
                        () -> snapshot.getInt("bad"));
        Verify.isTrue(invalid.getCause() == null, "the invalid-value error carries a cause");
        ConfigSource nested = parent.snapshot("e").snapshot("f");
        expectNamed(DiwanContractsConfigValueInvalidException.class,
                DiwanContractsErrorCode.CONFIG_VALUE_INVALID, "e.f.bad",
                () -> nested.get("bad", Integer.class));
        expectNamed(DiwanContractsConfigNotAListException.class,
                DiwanContractsErrorCode.CONFIG_NOT_A_LIST, "e.f.bad",
                () -> snapshot.getStringList("bad"));
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> snapshot.get(""));
    }

    private static <E extends DiwanContractsConfigException> E expectNamed(Class<E> type,
            DiwanContractsErrorCode code, String fullKey, Runnable action) {
        E error = ConfigVerify.expectConfig(type, code, action);
        Verify.same(fullKey, error.context().get("key"), "the key of the error context");
        ConfigVerify.neverContains(error, SECRET);
        return error;
    }

    private static void prefixAndNesting(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource parent = ConfigVerify.source(factory, sample());
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        Verify.same("", parent.prefix(), "prefix() of the root source");
        Verify.same(BRANCH, branch.prefix(), "prefix() of snapshot(\"a.b\")");
        ConfigSource nested = parent.snapshot("a").snapshot("b");
        proveBranch(nested);
        Verify.same(BRANCH, nested.prefix(), "prefix() of snapshot(\"a\").snapshot(\"b\")");
        ConfigSource deep = branch.snapshot("y");
        Verify.same("a.b.y", deep.prefix(), "prefix() of a snapshot of a snapshot");
        Verify.same(Optional.of("2"), deep.get("z"), "the value of z in the branch a.b.y");
        Verify.same(names("z"), sortedNamesOf(deep, ""), "keys of the branch a.b.y");
    }

    private static int limitOf(Function<Map<String, String>, ? extends ConfigSource> factory) {
        return DepthKeys.requireLimitInRange(
                ConfigVerify.source(factory, new LinkedHashMap<>()).maxKeyDepth());
    }

    private static void depthFollowsParent(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = limitOf(factory);
        Map<String, String> entries = sample();
        entries.put(DepthKeys.key(limit), TEXT);
        ConfigSource parent = ConfigVerify.source(factory, entries);
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        Verify.same(Integer.valueOf(limit), Integer.valueOf(branch.maxKeyDepth()),
                "maxKeyDepth() of a snapshot");
        ConfigSource nearLimit = parent.snapshot(DepthKeys.key(limit - 1));
        Verify.same(Optional.of(TEXT), nearLimit.get(DepthKeys.segment(limit)),
                "the value under a prefix of maxKeyDepth() minus one segments");
        ConfigSource atLimit = parent.snapshot(DepthKeys.key(limit));
        Verify.isTrue(atLimit.keys("").isEmpty(), "keys of a prefix of maxKeyDepth() segments is not empty");
        ConfigVerify.expectTooDeep(() -> atLimit.get("k"), limit + 1, limit);
        overLimitBelow(branch, limit);
        overLimitBelow(parent.snapshot("a").snapshot("b"), limit);
    }

    private static void overLimitBelow(ConfigSource branch, int limit) {
        String deepKey = DepthKeys.key(limit - 1);
        ConfigVerify.expectTooDeep(() -> branch.get(deepKey), limit + 1, limit);
        ConfigVerify.expectTooDeep(() -> branch.keys(deepKey), limit + 1, limit);
        ConfigVerify.expectTooDeep(() -> branch.require(deepKey), limit + 1, limit);
        ConfigVerify.expectTooDeep(() -> branch.getInt(deepKey), limit + 1, limit);
        ConfigVerify.expectTooDeep(() -> branch.snapshot(deepKey), limit + 1, limit);
        Verify.same(Optional.empty(), branch.get(DepthKeys.key(limit - BRANCH_SEGMENTS)),
                "a key that reaches exactly maxKeyDepth() with the prefix");
    }

    private static void emptyPrefixIsWhole(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource parent = ConfigVerify.source(factory, sample());
        proveBranch(parent.snapshot(BRANCH));
        ConfigSource whole = parent.snapshot("");
        Verify.same("", whole.prefix(), "prefix() of snapshot(\"\") on a root source");
        Verify.same(names("a"), sortedNamesOf(whole, ""), "keys of snapshot(\"\")");
        Verify.same(names("b", "c"), sortedNamesOf(whole, "a"), "keys(\"a\") of snapshot(\"\")");
        Verify.same(Optional.of("3"), whole.get("a.c"), "the value of a.c in snapshot(\"\")");
        ConfigSource same = parent.snapshot(BRANCH).snapshot("");
        Verify.same(BRANCH, same.prefix(), "prefix() of snapshot(\"\") on a branch");
        proveBranch(same);
        proveBranch(whole.snapshot(BRANCH));
    }

    private static void badPrefixRefused(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = limitOf(factory);
        ConfigSource parent = ConfigVerify.source(factory, sample());
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        Verify.expectNpe(() -> parent.snapshot(null));
        Verify.expectNpe(() -> branch.snapshot(null));
        for (String prefix : MALFORMED_PREFIXES) {
            ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> parent.snapshot(prefix));
            ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> branch.snapshot(prefix));
        }
        String tooDeep = DepthKeys.key(limit + 1);
        ConfigVerify.expectTooDeep(() -> parent.snapshot(tooDeep), limit + 1, limit);
        String badAndDeep = DepthKeys.key(limit + EXTRA_SEGMENTS, 2);
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> parent.snapshot(badAndDeep));
    }

    private static void emptyBranches(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.put("v", "val");
        entries.put("n", null);
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        for (String prefix : Arrays.asList("missing", "missing.deeper", "v", "n", "a.b.x")) {
            ConfigSource empty = parent.snapshot(prefix);
            Verify.isTrue(namesOf(empty, "").isEmpty(), "keys of the empty branch " + prefix + " is not empty");
            Verify.isTrue(namesOf(empty, "x").isEmpty(), "keys(x) of the empty branch " + prefix + " is not empty");
            Verify.same(Optional.empty(), empty.get("x"), "get of the empty branch " + prefix);
            Verify.same(prefix, empty.prefix(), "prefix() of the empty branch " + prefix);
        }
        Verify.same(Optional.of("val"), parent.get("v"), "the parent reads a value-only key");
        Verify.same(Optional.of("1"), parent.get("a.b.x"), "the parent still reads a.b.x");
    }

    private static void listOrder(Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.putAll(Verify.entries("l.0", "p", "l.1", "q", "l.2", "r", "l.10", "s"));
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        ConfigSource list = parent.snapshot("l");
        Verify.same(names("0", "1", "10", "2"), namesOf(list, ""),
                "the iteration order of the keys of a list branch");
        Verify.same(Optional.of("s"), list.get("10"), "the value of element 10");
        Verify.same(Optional.of("r"), list.get("2"), "the value of element 2");
    }

    private static void falsyChildren(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.putAll(Verify.entries("f.empty", "", "f.zero", "0", "f.off", "false"));
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        ConfigSource falsy = parent.snapshot("f");
        Verify.same(names("empty", "off", "zero"), sortedNamesOf(falsy, ""), "keys of f");
        Verify.same(Optional.of(""), falsy.get("empty"), "an empty text is a value");
        Verify.same(Optional.of("0"), falsy.get("zero"), "the text 0 is a value");
        Verify.same(Optional.of(0), falsy.getInt("zero"), "getInt of 0");
        Verify.same(Optional.of(false), falsy.getBoolean("off"), "getBoolean of false");
    }

    private static void siblingPrefix(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.put("a.bc.y", "5");
        ConfigSource parent = ConfigVerify.source(factory, entries);
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        Verify.isTrue(namesOf(branch, "c").isEmpty(), "keys(\"c\") of a.b reads the sibling a.bc");
        Verify.same(Optional.empty(), branch.get("c"), "get of c in a.b reads the sibling a.bc");
        Verify.same(Optional.empty(), branch.get("c.y"), "get of c.y in a.b reads a.bc.y");
        ConfigSource sibling = parent.snapshot("a.bc");
        Verify.same(names("y"), sortedNamesOf(sibling, ""), "keys of the sibling a.bc");
        Verify.same(Optional.of("5"), sibling.get("y"), "the value of y in a.bc");
        Verify.same(names("b", "bc", "c"), sortedNamesOf(parent.snapshot("a"), ""), "keys of a");
    }

    private static void specialNames(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        String top = DepthKeys.segment(1);
        String middle = DepthKeys.segment(2);
        String dollar = DepthKeys.segment(3);
        String prefix = top + "." + middle;
        Map<String, String> entries = sample();
        entries.putAll(Verify.entries(prefix + "." + dollar, "v1",
                prefix + "." + BACKSLASH_SEGMENT, "v2", "aab." + middle + "." + dollar, "d1",
                top + ".x1." + dollar, "d2"));
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        for (ConfigSource special : Arrays.asList(parent.snapshot(prefix),
                parent.snapshot(top).snapshot(middle))) {
            Verify.same(prefix, special.prefix(), "prefix() of a branch with special names");
            Verify.same(names(dollar, BACKSLASH_SEGMENT), namesOf(special, ""),
                    "keys of a branch with special names");
            Verify.same(Optional.of("v1"), special.get(dollar), "the value of the segment $1");
            Verify.same(Optional.of("v2"), special.get(BACKSLASH_SEGMENT), "the backslash name");
        }
        Verify.same(names(middle, "x1"), namesOf(parent.snapshot(top), ""),
                "keys of a branch whose name has a plus sign");
    }

    private static void keysUnmodifiable(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource parent = ConfigVerify.source(factory, sample());
        ConfigSource branch = parent.snapshot(BRANCH);
        proveBranch(branch);
        ReadOnlyProbe.assertReadOnly(branch.keys(""), "keys of a snapshot");
        ReadOnlyProbe.assertReadOnly(branch.keys("y"), "keys(\"y\") of a snapshot");
        ReadOnlyProbe.assertReadOnly(parent.snapshot("a").snapshot("b").keys(""),
                "keys of a nested snapshot");
    }

    private static void toStringHidesValues(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Map<String, String> entries = sample();
        entries.putAll(Verify.entries("s.token", SECRET, "s.host", HOST));
        ConfigSource parent = ConfigVerify.source(factory, entries);
        proveBranch(parent.snapshot(BRANCH));
        for (ConfigSource secret : Arrays.asList(parent.snapshot("s"),
                parent.snapshot("s").snapshot(""))) {
            String text = secret.toString();
            Verify.isTrue(text != null, "toString of a snapshot returned null");
            Verify.isTrue(!text.contains(SECRET), "toString of a snapshot prints a value");
            Verify.isTrue(!text.contains(HOST), "toString of a snapshot prints a value");
        }
    }
}

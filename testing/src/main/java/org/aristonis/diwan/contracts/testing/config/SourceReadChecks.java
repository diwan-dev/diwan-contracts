// --- about start ---
// desc: The read-rule checks of the source contract: values, keys, require and key rules.
// outline: SourceReadChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMissingException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the basic read rules of a source: a missing value, the empty string, keys, require
 * and key shape.
 *
 * <p>Check names have the shape {@code source.read.<rule>} and never change once shipped.
 */
final class SourceReadChecks {

    private static final String SECRET = "secret-value-42";
    private static final List<String> MALFORMED_KEYS = Arrays.asList("a..b", ".a", "a.", "");
    private static final List<String> MALFORMED_PREFIXES = Arrays.asList("a.", "a..b");

    private SourceReadChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("source.read.missingIsEmpty", () -> missingIsEmpty(factory)));
        checks.add(new ContractCheck(
                "source.read.emptyStringIsValue", () -> emptyStringIsValue(factory)));
        checks.add(new ContractCheck("source.read.textUnchanged", () -> textUnchanged(factory)));
        checks.add(new ContractCheck(
                "source.read.dotKeysWalkSegments", () -> dotKeysWalkSegments(factory)));
        checks.add(new ContractCheck(
                "source.read.keysOneLevelInOrder", () -> keysOneLevelInOrder(factory)));
        checks.add(new ContractCheck("source.read.keysEmptyPrefix", () -> keysEmptyPrefix(factory)));
        checks.add(new ContractCheck(
                "source.read.keysUnknownPrefix", () -> keysUnknownPrefix(factory)));
        checks.add(new ContractCheck("source.read.keysUnmodifiable", () -> keysUnmodifiable(factory)));
        checks.add(new ContractCheck(
                "source.read.keysMalformedPrefix", () -> keysMalformedPrefix(factory)));
        checks.add(new ContractCheck("source.read.requirePresent", () -> requirePresent(factory)));
        checks.add(new ContractCheck("source.read.requireMissing", () -> requireMissing(factory)));
        checks.add(new ContractCheck("source.read.malformedKeys", () -> malformedKeys(factory)));
        checks.add(new ContractCheck("source.read.nullKey", () -> nullKey(factory)));
        checks.add(new ContractCheck("source.read.neverNull", () -> neverNull(factory)));
        return Collections.unmodifiableList(checks);
    }

    /** Entries with no key beside its own child: leaves, one branch tree and a deep branch. */
    private static Map<String, String> tree() {
        return Verify.entries(
                "a.c", "3", "a.b.y.z", "2", "a.b.x", "1", "d", "4", "e.f", SECRET);
    }

    private static ConfigSource build(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return ConfigVerify.source(factory, tree());
    }

    private static void missingIsEmpty(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Optional<String> missing = source.get("no.such.key");
        Verify.isTrue(missing != null, "a missing key must read as an empty Optional, not null");
        Verify.isTrue(!missing.isPresent(), "a missing key must read as an empty Optional");
    }

    private static void emptyStringIsValue(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries("blank", "", "other", "x"));
        Optional<String> value = source.get("blank");
        Verify.isTrue(value != null && value.isPresent(), "an empty string is a value, not missing");
        Verify.same("", value.get(), "the empty string");
    }

    private static void textUnchanged(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries("padded", " a B "));
        Optional<String> value = source.get("padded");
        Verify.isTrue(value != null && value.isPresent(), "a stored text must be present");
        Verify.same(" a B ", value.get(), "the stored text, with its spaces and letter case");
    }

    private static void dotKeysWalkSegments(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.same("1", read(source, "a.b.x"), "the value of a.b.x");
        Verify.same("2", read(source, "a.b.y.z"), "the value of a.b.y.z");
        Verify.same("3", read(source, "a.c"), "the value of a.c");
        Verify.same("4", read(source, "d"), "the value of d");
        Optional<String> branch = source.get("a.b");
        Verify.isTrue(branch != null && !branch.isPresent(), "a pure branch key has no value");
    }

    private static void keysOneLevelInOrder(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.same(names("b", "c"), namesOf(source, "a"), "the child names of a");
        Verify.same(names("x", "y"), namesOf(source, "a.b"), "the child names of a.b");
        Verify.same(names("z"), namesOf(source, "a.b.y"), "the child names of a.b.y");
    }

    private static void keysEmptyPrefix(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.same(names("a", "d", "e"), namesOf(source, ""), "the first segments of all keys");
    }

    private static void keysUnknownPrefix(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.same(names(), namesOf(source, "no.such"), "the child names of an unknown prefix");
        Verify.same(names(), namesOf(source, "a.c"), "the child names of a leaf key");
    }

    private static void keysUnmodifiable(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        for (String prefix : Arrays.asList("a", "", "no.such")) {
            Set<String> set = source.keys(prefix);
            Verify.isTrue(set != null, "keys must never return null");
            try {
                set.add("extra");
            } catch (UnsupportedOperationException expected) {
                continue;
            }
            Verify.fail("the set from keys(\"" + prefix + "\") must be unmodifiable");
        }
    }

    private static void keysMalformedPrefix(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        for (String prefix : MALFORMED_PREFIXES) {
            ConfigVerify.expectConfig(
                    DiwanContractsConfigKeyMalformedException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> source.keys(prefix));
        }
    }

    private static void requirePresent(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.same("1", source.require("a.b.x"), "the required value of a.b.x");
        Verify.same("4", source.require("d"), "the required value of d");
    }

    private static void requireMissing(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        for (String key : Arrays.asList("a.missing", "a")) {
            DiwanContractsConfigKeyMissingException error = ConfigVerify.expectConfig(
                    DiwanContractsConfigKeyMissingException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MISSING, () -> source.require(key));
            Verify.isTrue(key.equals(error.context().get("key")),
                    "the missing-key error must name the key " + key);
            ConfigVerify.neverContains(error, SECRET);
        }
    }

    private static void malformedKeys(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        for (String key : MALFORMED_KEYS) {
            ConfigVerify.expectConfig(
                    DiwanContractsConfigKeyMalformedException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> source.get(key));
            ConfigVerify.expectConfig(
                    DiwanContractsConfigKeyMalformedException.class,
                    DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> source.require(key));
        }
    }

    private static void nullKey(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.expectNpe(() -> source.get(null));
        Verify.expectNpe(() -> source.keys(null));
        Verify.expectNpe(() -> source.require(null));
    }

    private static void neverNull(Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = build(factory);
        Verify.isTrue(source.get("a.c") != null, "get of a present key is never null");
        Verify.isTrue(source.get("no.such") != null, "get of a missing key is never null");
        Verify.isTrue(source.keys("") != null, "keys of the empty prefix is never null");
        Verify.isTrue(source.keys("a") != null, "keys of a known prefix is never null");
        Verify.isTrue(source.keys("no.such") != null, "keys of an unknown prefix is never null");
    }

    private static String read(ConfigSource source, String key) {
        Optional<String> value = source.get(key);
        Verify.isTrue(value != null && value.isPresent(), "the key " + key + " must have a value");
        return value.get();
    }

    private static List<String> namesOf(ConfigSource source, String prefix) {
        Set<String> set = source.keys(prefix);
        Verify.isTrue(set != null, "keys must never return null");
        return new ArrayList<>(set);
    }

    private static List<String> names(String... names) {
        return new ArrayList<>(Arrays.asList(names));
    }
}

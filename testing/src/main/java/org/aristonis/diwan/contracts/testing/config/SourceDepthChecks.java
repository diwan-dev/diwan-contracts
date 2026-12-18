// --- about start ---
// desc: The depth checks of the source contract: the limit range, a key of exactly the limit read
// plainly and typed, and one more segment refused in every read.
// outline: SourceDepthChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the depth rule of a source: {@code maxKeyDepth()} is in range, a key of exactly
 * that many segments reads (plain and typed), and one more segment is refused in every read.
 *
 * <p>Check names have the shape {@code source.depth.<rule>} and never change once shipped. The
 * limit is read once per check from a source built from an empty map; a limit outside 3 to 1024
 * fails every check of the group with a fixed message, and no huge key is built then. Keys have
 * odd characters in their first segments ({@code a+b}, {@code x(1)}, {@code $1}), so a source
 * that splits on more than the dot is caught.
 */
final class SourceDepthChecks {

    private static final String GROUP = "source.depth.";
    private static final int EXTRA_SEGMENTS = 5;
    private static final String TEXT = "deep-text";
    private static final String REFUSED_MESSAGE =
            "a key of exactly maxKeyDepth() segments is not readable";

    private SourceDepthChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check
     *     builds its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("atLimitReadable", () -> atLimitReadable(factory)));
        checks.add(check("limitInRange", () -> readLimit(factory)));
        checks.add(check("getOverLimitRefused",
                () -> overLimit(factory, (source, key) -> source.get(key))));
        checks.add(check("keysOverLimitRefused",
                () -> overLimit(factory, (source, key) -> source.keys(key))));
        checks.add(check("requireOverLimitRefused",
                () -> overLimit(factory, (source, key) -> source.require(key))));
        checks.add(check("typedReadOverLimitRefused",
                () -> overLimit(factory, (source, key) -> source.getInt(key))));
        checks.add(check("stringListOverLimitRefused",
                () -> overLimit(factory, (source, key) -> source.getStringList(key))));
        checks.add(check("prefixAtLimitValid", () -> prefixAtLimitValid(factory)));
        checks.add(check("malformedBeforeDepth", () -> malformedBeforeDepth(factory)));
        return checks;
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static int readLimit(Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = ConfigVerify.source(factory, new LinkedHashMap<>()).maxKeyDepth();
        return DepthKeys.requireLimitInRange(limit);
    }

    private static ConfigSource atLimitSource(
            Function<Map<String, String>, ? extends ConfigSource> factory, int limit) {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(DepthKeys.key(limit), TEXT);
        return ConfigVerify.source(factory, entries);
    }

    private static void proveAtLimit(ConfigSource source, int limit) {
        Optional<String> value;
        Optional<String> typed;
        Set<String> names;
        try {
            value = source.get(DepthKeys.key(limit));
            typed = source.getString(DepthKeys.key(limit));
            names = source.keys(DepthKeys.key(limit - 1));
        } catch (RuntimeException error) {
            Verify.fail(REFUSED_MESSAGE, Verify.valueFree(error));
            return;
        }
        Verify.isTrue(value != null && value.isPresent() && TEXT.equals(value.get()),
                "get of a key of exactly maxKeyDepth() segments does not return its text");
        Verify.isTrue(typed != null && typed.isPresent() && TEXT.equals(typed.get()),
                "getString of a key of exactly maxKeyDepth() segments does not return its text");
        Verify.isTrue(names != null && names.contains(DepthKeys.segment(limit)),
                "keys of a prefix one segment shorter than maxKeyDepth() misses the last segment");
    }

    private static void atLimitReadable(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = readLimit(factory);
        proveAtLimit(atLimitSource(factory, limit), limit);
    }

    private static void overLimit(Function<Map<String, String>, ? extends ConfigSource> factory,
            BiConsumer<ConfigSource, String> read) {
        int limit = readLimit(factory);
        ConfigSource source = atLimitSource(factory, limit);
        proveAtLimit(source, limit);
        String overLimit = DepthKeys.key(limit + 1);
        ConfigVerify.expectTooDeep(() -> read.accept(source, overLimit), limit + 1, limit);
    }

    private static void prefixAtLimitValid(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = readLimit(factory);
        ConfigSource source = atLimitSource(factory, limit);
        proveAtLimit(source, limit);
        Set<String> names;
        try {
            names = source.keys(DepthKeys.key(limit));
        } catch (RuntimeException error) {
            Verify.fail("keys of a prefix of exactly maxKeyDepth() segments is refused",
                    Verify.valueFree(error));
            return;
        }
        Verify.isTrue(names != null && names.isEmpty(),
                "keys of a leaf prefix of exactly maxKeyDepth() segments is not empty");
    }

    private static void malformedBeforeDepth(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        int limit = readLimit(factory);
        ConfigSource source = atLimitSource(factory, limit);
        proveAtLimit(source, limit);
        String bad = DepthKeys.key(limit + EXTRA_SEGMENTS, 2);
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> source.get(bad));
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, () -> source.keys(bad));
    }
}

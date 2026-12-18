// --- about start ---
// desc: The shape checks of the source contract: a key may hold a value and have keys below it,
// also through a snapshot.
// outline: SourceShapeChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the shape rules of a source: one key may hold a value and also have keys below it.
 *
 * <p>A source built from flat keys keeps both a key's value and the keys below it (with {@code a} =
 * {@code x} and {@code a.b} = {@code y}, {@code get("a")} gives {@code x} and {@code keys("a")}
 * gives {@code b}); a repository refuses that shape, and {@code setAll} reports {@code
 * CONFIG_KEYS_CLASH}.
 *
 * <p>A snapshot of such a key holds only the keys below it, and its parent still reads the value.
 *
 * <p>Check names have the shape {@code source.shape.<rule>} and never change once shipped.
 */
final class SourceShapeChecks {

    private static final String GROUP = "source.shape.";

    private SourceShapeChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory from flat dot keys to a source; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Function<Map<String, String>, ? extends ConfigSource> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(GROUP + "valueAndChildren", () -> valueAndChildren(factory)));
        checks.add(new ContractCheck(GROUP + "snapshotKeepsParentValue",
                () -> snapshotKeepsParentValue(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void valueAndChildren(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries("a", "x", "a.b", "y"));
        Verify.same(Optional.of("x"), source.get("a"), "the value of a key that has keys below it");
        Verify.same(Optional.of("y"), source.get("a.b"), "the value of a key below another key");
        Verify.same(names("b"), namesOf(source, "a"), "keys(\"a\")");
        Verify.same(names("a"), namesOf(source, ""), "keys of the empty prefix");
    }

    private static void snapshotKeepsParentValue(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        ConfigSource source = ConfigVerify.source(factory, Verify.entries("a", "x", "a.b", "y"));
        ConfigSource snapshot = source.snapshot("a");
        Verify.same(names("b"), namesOf(snapshot, ""), "keys of snapshot(\"a\")");
        Verify.same(Optional.of("y"), snapshot.get("b"), "the value of b in snapshot(\"a\")");
        Verify.same(Optional.of("x"), source.get("a"), "the parent value of a after a snapshot");
    }

    private static List<String> namesOf(ConfigSource source, String prefix) {
        Set<String> set = source.keys(prefix);
        Verify.isTrue(set != null, "keys must never return null");
        return new ArrayList<>(new TreeSet<>(set));
    }

    private static List<String> names(String... names) {
        return new ArrayList<>(Arrays.asList(names));
    }
}

// --- about start ---
// desc: The checks of the config file contract: one plain top key, a never-null tree that copyTree
// accepts, and the same tree in the same order on every call.
// outline: ConfigFileChecks, of, oneSegment, neverNull, passesCopyTree, sameOnTwoCalls,
// isForbiddenKeyChar, firstDifference
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigFile;
import org.aristonis.diwan.contracts.config.ConfigKeys;
import org.aristonis.diwan.contracts.config.ConfigValues;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the rules of a {@code ConfigFile}: its key is one plain name, {@code values} never
 * returns null, the tree passes {@code ConfigValues.copyTree} on an empty env, and two calls give
 * equal trees in the same order.
 *
 * <p>Every check builds its own {@code ConfigFile} from the factory and calls it with an {@code
 * EmptyConfigEnv}. A failure names the rule, an error code or a path of keys, and never a value.
 * Check names have the shape {@code configFile.<group>.<rule>} and never change once shipped.
 */
final class ConfigFileChecks {

    private static final String GROUP = "configFile.";
    private static final String ROOT = "(root)";
    private static final String KEY_RULE =
            "key() must be one segment with no dot and no space or control character";
    private static final String NEEDS_ENV =
            "values(env) threw on an empty env: a ConfigFile must not require env names (never"
                    + " call env.require(); leave a key with no default out of the map)";

    private ConfigFileChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory for the file under test; each check builds its
     *     own instance from it; not null
     * @return the four checks of this group, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigFile> factory) {
        Objects.requireNonNull(factory, "factory");
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(GROUP + "key.oneSegment", () -> oneSegment(factory)));
        checks.add(new ContractCheck(GROUP + "values.neverNull", () -> neverNull(factory)));
        checks.add(
                new ContractCheck(GROUP + "values.passesCopyTree", () -> passesCopyTree(factory)));
        checks.add(
                new ContractCheck(
                        GROUP + "values.sameOnTwoCalls", () -> sameOnTwoCalls(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void oneSegment(Supplier<? extends ConfigFile> factory) {
        ConfigFile file = Verify.built(factory, "ConfigFile");
        String first = file.key();
        checkKey(first);
        String second = file.key();
        checkKey(second);
        Verify.isTrue(first.equals(second), "key() must give the same text on every call");
    }

    private static void checkKey(String key) {
        Verify.isTrue(key != null, KEY_RULE + ", but it returned null");
        Verify.isTrue(!key.isEmpty() && isOneSegment(key), KEY_RULE);
        for (int i = 0; i < key.length(); i++) {
            Verify.isTrue(!isForbiddenKeyChar(key.charAt(i)), KEY_RULE);
        }
    }

    private static boolean isOneSegment(String key) {
        try {
            return ConfigKeys.segments(key).size() == 1;
        } catch (DiwanContractsConfigKeyMalformedException malformed) {
            return false;
        }
    }

    private static boolean isForbiddenKeyChar(char c) {
        return Character.isWhitespace(c) || Character.isISOControl(c);
    }

    private static void neverNull(Supplier<? extends ConfigFile> factory) {
        ConfigFile file = Verify.built(factory, "ConfigFile");
        Map<String, Object> tree;
        try {
            tree = file.values(new EmptyConfigEnv());
        } catch (DiwanContractsConfigException refused) {
            // A refused call returned nothing at all; passesCopyTree reports it.
            return;
        }
        Verify.isTrue(
                tree != null, "values(env) must never return null, not even for an empty env");
    }

    private static void passesCopyTree(Supplier<? extends ConfigFile> factory) {
        ConfigFile file = Verify.built(factory, "ConfigFile");
        Map<String, Object> tree;
        try {
            tree = file.values(new EmptyConfigEnv());
        } catch (DiwanContractsConfigException refused) {
            Verify.fail(
                    NEEDS_ENV + ": " + refused.errorCode().caseName(), Verify.valueFree(refused));
            return;
        }
        if (tree == null) {
            return;
        }
        try {
            ConfigValues.copyTree(tree);
        } catch (DiwanContractsConfigException refused) {
            Verify.fail(
                    "copyTree refused values(env): " + refused.errorCode().caseName()
                            + " at key " + refused.context().get("key"),
                    Verify.valueFree(refused));
        }
    }

    private static void sameOnTwoCalls(Supplier<? extends ConfigFile> factory) {
        ConfigFile file = Verify.built(factory, "ConfigFile");
        Map<String, Object> first = valuesOf(file);
        Map<String, Object> second = valuesOf(file);
        if (first == null || second == null) {
            return;
        }
        Verify.isTrue(
                first != second,
                "values(env) must return a new map on every call, not the same one");
        String difference = firstDifference(first, second, "");
        Verify.isTrue(
                difference == null,
                "two calls of values(env) must give equal maps in the same order; they differ at "
                        + difference);
    }

    /** Reads the tree; a null or a refused call gives null, which the other checks own. */
    private static Map<String, Object> valuesOf(ConfigFile file) {
        try {
            return file.values(new EmptyConfigEnv());
        } catch (DiwanContractsConfigException refused) {
            return null;
        }
    }

    private static String firstDifference(Map<?, ?> a, Map<?, ?> b, String path) {
        if (a.size() != b.size()) {
            return label(path) + " (different number of keys)";
        }
        Iterator<? extends Map.Entry<?, ?>> left = a.entrySet().iterator();
        Iterator<? extends Map.Entry<?, ?>> right = b.entrySet().iterator();
        while (left.hasNext() && right.hasNext()) {
            Map.Entry<?, ?> x = left.next();
            Map.Entry<?, ?> y = right.next();
            String child = path.isEmpty() ? String.valueOf(x.getKey()) : path + "." + x.getKey();
            if (!Objects.equals(x.getKey(), y.getKey())) {
                return label(path) + " (different key order)";
            }
            String inner = valueDifference(x.getValue(), y.getValue(), child);
            if (inner != null) {
                return inner;
            }
        }
        return null;
    }

    private static String valueDifference(Object a, Object b, String path) {
        if (a instanceof Map && b instanceof Map) {
            return firstDifference((Map<?, ?>) a, (Map<?, ?>) b, path);
        }
        return Objects.equals(a, b) ? null : label(path);
    }

    private static String label(String path) {
        return path.isEmpty() ? ROOT : path;
    }
}

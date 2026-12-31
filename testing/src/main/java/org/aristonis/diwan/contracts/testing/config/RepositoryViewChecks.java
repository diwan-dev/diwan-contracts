// --- about start ---
// desc: The view rules of a repository: text and typed reads, presence, key listing in natural
// order, the toMap write order and created-node shape, and the map copy.
// outline: RepositoryViewChecks, of, textAndTypedAgree, nativeTextForms, doubleRoundTrip,
// nativeWrongTypeReads, decimalIsNotInteger, listAndBranchTextIsEmpty, listReadsAsIndexedChildren,
// branchReadsLikeList, nullAndBranchPresence, toMapIsNested, toMapKeepsWriteOrder,
// keysStaySorted, createdNodeShapeFollowsWriteOrder, toMapIsUnmodifiable, toMapIsSnapshot, Mode
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.fresh;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the view rules of a repository: the text read and the typed reads agree, a list and
 * a branch read alike, presence, and the map copy.
 *
 * <p>Check names have the shape {@code repository.view.<rule>} and never change once shipped. Each
 * check builds its own repository from the factory. A converted result is compared with a value of
 * the same type, never an {@code Integer} with a {@code Long} or a {@code String}.
 */
final class RepositoryViewChecks {

    private static final String GROUP = "repository.view.";
    private static final DiwanContractsErrorCode INVALID =
            DiwanContractsErrorCode.CONFIG_VALUE_INVALID;
    private static final int THIRTY = 30;
    private static final long OVER_INT = 3_000_000_000L;
    private static final String ADDED_KEY = "added.by.check";
    private static final int SORTED_LIST_SIZE = 11;
    private static final String[] WRITE_ORDER = {"c", "a", "b"};
    private static final double[] ROUND_TRIP_DOUBLES =
            {1.0E-5, -0.0, Double.MAX_VALUE, Double.MIN_VALUE, 0.1};

    /** An enum with one constant, stored natively to check the text of an enum. */
    enum Mode {
        FAST
    }

    private RepositoryViewChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's supplier of a fresh, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check(GROUP, "textAndTypedAgree", () -> textAndTypedAgree(factory)));
        checks.add(check(GROUP, "nativeTextForms", () -> nativeTextForms(factory)));
        checks.add(check(GROUP, "doubleRoundTrip", () -> doubleRoundTrip(factory)));
        checks.add(check(GROUP, "nativeWrongTypeReads", () -> nativeWrongTypeReads(factory)));
        checks.add(check(GROUP, "decimalIsNotInteger", () -> decimalIsNotInteger(factory)));
        checks.add(check(GROUP, "listAndBranchTextIsEmpty",
                () -> listAndBranchTextIsEmpty(factory)));
        checks.add(check(GROUP, "listReadsAsIndexedChildren",
                () -> listReadsAsIndexedChildren(factory)));
        checks.add(check(GROUP, "branchReadsLikeList", () -> branchReadsLikeList(factory)));
        checks.add(check(GROUP, "nullAndBranchPresence", () -> nullAndBranchPresence(factory)));
        checks.add(check(GROUP, "toMapIsNested", () -> toMapIsNested(factory)));
        checks.add(check(GROUP, "toMapKeepsWriteOrder", () -> toMapKeepsWriteOrder(factory)));
        checks.add(check(GROUP, "keysStaySorted", () -> keysStaySorted(factory)));
        checks.add(check(GROUP, "createdNodeShapeFollowsWriteOrder",
                () -> createdNodeShapeFollowsWriteOrder(factory)));
        checks.add(check(GROUP, "toMapIsUnmodifiable", () -> toMapIsUnmodifiable(factory)));
        checks.add(check(GROUP, "toMapIsSnapshot", () -> toMapIsSnapshot(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void textAndTypedAgree(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("as.integer", THIRTY);
        repository.set("as.long", (long) THIRTY);
        repository.set("as.text", "30");
        for (String key : new String[] {"as.integer", "as.long", "as.text"}) {
            Verify.same("30", repository.get(key).orElse(null), "text of " + key);
            Verify.same("30", repository.getString(key).orElse(null), "getString of " + key);
            Verify.same(THIRTY, repository.getInt(key).orElse(null), "getInt of " + key);
            Verify.same((long) THIRTY, repository.getLong(key).orElse(null), "getLong of " + key);
            Verify.same(THIRTY, repository.get(key, int.class).orElse(null), "int read of " + key);
        }
    }

    private static void nativeTextForms(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        double fraction = 2.5;
        double large = 1.0E10;
        Duration span = Duration.ofSeconds(THIRTY);
        repository.set("fraction", fraction);
        repository.set("large", large);
        repository.set("yes", Boolean.TRUE);
        repository.set("no", Boolean.FALSE);
        repository.set("mode", Mode.FAST);
        repository.set("span", span);
        Verify.same(Double.toString(fraction), repository.get("fraction").orElse(null),
                "text of a stored double");
        Verify.same(Double.toString(large), repository.get("large").orElse(null),
                "text of a stored large double");
        Verify.same("true", repository.get("yes").orElse(null), "text of a stored true");
        Verify.same("false", repository.get("no").orElse(null), "text of a stored false");
        Verify.same(Mode.FAST.name(), repository.get("mode").orElse(null), "text of a stored enum");
        Verify.same(span.toString(), repository.get("span").orElse(null),
                "text of a stored duration");
        Verify.same(fraction, repository.getDouble("fraction").orElse(null), "getDouble");
        Verify.same(Boolean.TRUE, repository.getBoolean("yes").orElse(null), "getBoolean of true");
        Verify.same(Boolean.FALSE, repository.getBoolean("no").orElse(null),
                "getBoolean of false");
        Verify.same(Mode.FAST, repository.getEnum("mode", Mode.class).orElse(null), "getEnum");
        Verify.same(span, repository.getDuration("span").orElse(null), "getDuration");
    }

    private static void doubleRoundTrip(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        for (int index = 0; index < ROUND_TRIP_DOUBLES.length; index++) {
            String key = "round" + index;
            double value = ROUND_TRIP_DOUBLES[index];
            repository.set(key, value);
            Verify.same(Double.toString(value), repository.get(key).orElse(null),
                    "text of the stored double " + value);
            Verify.same(value, repository.getDouble(key).orElse(null),
                    "getDouble of the stored double " + value);
        }
    }

    private static void nativeWrongTypeReads(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("number", THIRTY);
        repository.set("flag", Boolean.TRUE);
        expectInvalidAt("number", () -> repository.getBoolean("number"),
                "getBoolean of a stored number");
        expectInvalidAt("number", () -> repository.getDuration("number"),
                "getDuration of a stored number");
        expectInvalidAt("number", () -> repository.getEnum("number", Mode.class),
                "getEnum of a stored number");
        expectInvalidAt("flag", () -> repository.getInt("flag"),
                "getInt of a stored boolean");
    }

    private static void expectInvalidAt(String key, Runnable read, String what) {
        DiwanContractsConfigValueInvalidException error = ConfigVerify.expectConfig(
                DiwanContractsConfigValueInvalidException.class,
                INVALID, read);
        Verify.same(key, error.context().get("key"), what + ": the key of the error context");
    }

    private static void decimalIsNotInteger(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("half", 3.5);
        repository.set("whole", 3.0);
        repository.set("large", 1.0E10);
        repository.set("over", OVER_INT);
        expectRefused("half", "3.5", () -> repository.getInt("half"));
        expectRefused("whole", "3.0", () -> repository.getInt("whole"));
        expectRefused("large", "1.0E10", () -> repository.getLong("large"));
        expectRefused("over", Long.toString(OVER_INT), () -> repository.getInt("over"));
        Verify.same(OVER_INT, repository.getLong("over").orElse(null),
                "getLong above the int range");
        Verify.same(3.5, repository.getDouble("half").orElse(null), "getDouble of 3.5");
    }

    private static void expectRefused(String key, String valueText, Runnable read) {
        DiwanContractsConfigValueInvalidException error = ConfigVerify.expectConfig(
                DiwanContractsConfigValueInvalidException.class,
                INVALID, read);
        ConfigVerify.neverContains(error, valueText);
        Verify.same(key, error.context().get("key"), "the key of the error context for " + key);
    }

    private static void listAndBranchTextIsEmpty(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("native", Arrays.asList("a", "b"));
        repository.setAll(Verify.entries("indexed.0", "x", "indexed.1", "y"));
        repository.set("tree.leaf", "v");
        for (String key : new String[] {"native", "indexed", "tree"}) {
            Verify.isTrue(!repository.get(key).isPresent(), "the text of " + key + " is empty");
            Verify.isTrue(!repository.getString(key).isPresent(),
                    "getString of " + key + " is empty");
            Verify.isTrue(!repository.getInt(key).isPresent(), "getInt of " + key + " is empty");
        }
    }

    private static void listReadsAsIndexedChildren(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("servers", Arrays.asList("alpha", "beta"));
        Verify.isTrue(new HashSet<>(Arrays.asList("0", "1")).equals(repository.keys("servers")),
                "keys of a native list are its indexes");
        Verify.isTrue(Arrays.asList("alpha", "beta").equals(repository.getStringList("servers")),
                "getStringList of a native list");
        Verify.same("alpha", repository.get("servers.0").orElse(null), "text of servers.0");
        Verify.same("beta", repository.get("servers.1").orElse(null), "text of servers.1");
        Verify.isTrue(repository.has("servers.1"), "an element of a list is present");
        Verify.isTrue(!repository.get("servers.2").isPresent(), "an index past the end is empty");
    }

    private static void branchReadsLikeList(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.setAll(Verify.entries("servers.0", "alpha", "servers.1", "beta"));
        Verify.isTrue(new HashSet<>(Arrays.asList("0", "1")).equals(repository.keys("servers")),
                "keys of indexed children are their indexes");
        Verify.isTrue(Arrays.asList("alpha", "beta").equals(repository.getStringList("servers")),
                "getStringList of indexed children");
        Object node = repository.toMap().get("servers");
        Verify.isTrue(node instanceof List, "ordered indexed children appear as a list in toMap");
        Verify.isTrue(Arrays.asList("alpha", "beta").equals(node),
                "the list of ordered indexed children holds alpha and beta in index order");
        Verify.isTrue(repository.has("servers"), "a branch is present");
    }

    private static void nullAndBranchPresence(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("nothing", null);
        repository.set("a.b", 1);
        Verify.isTrue(repository.has("nothing"), "a stored null is present");
        Verify.isTrue(!repository.get("nothing").isPresent(), "a stored null reads as empty text");
        Verify.isTrue(!repository.getInt("nothing").isPresent(), "a stored null reads as empty int");
        Verify.isTrue(repository.has("a"), "a branch is present");
        Verify.isTrue(repository.has("a.b"), "a leaf is present");
        Verify.isTrue(!repository.has("missing"), "a missing key is not present");
        Verify.isTrue(!repository.has("a.c"), "a missing child is not present");
    }

    private static void toMapIsNested(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.setAll(Verify.entries("a.b", "x"));
        repository.set("a.c", THIRTY);
        repository.set("n", null);
        repository.set("list", Arrays.asList("p", "q"));
        repository.set("big", OVER_INT);
        Map<String, Object> map = repository.toMap();
        Verify.isTrue(map != null, "toMap is never null");
        Verify.isTrue(map.get("a") instanceof Map, "a branch is a nested map");
        Map<?, ?> branch = (Map<?, ?>) map.get("a");
        Verify.same("x", branch.get("b"), "a stored text in toMap");
        Verify.same(THIRTY, branch.get("c"), "a stored integer in toMap");
        Verify.same(OVER_INT, map.get("big"), "a stored long in toMap");
        Verify.isTrue(map.containsKey("n"), "a stored null is a key of toMap");
        Verify.isTrue(map.get("n") == null, "a stored null is the value null in toMap");
        Verify.isTrue(map.get("list") instanceof List, "a stored list is a list in toMap");
        Verify.isTrue(Arrays.asList("p", "q").equals(map.get("list")), "the elements of a stored list");
        Verify.isTrue(fresh(factory).toMap() != null && fresh(factory).toMap().isEmpty(),
                "toMap of an empty repository is an empty map");
    }

    private static void toMapKeepsWriteOrder(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        for (String name : WRITE_ORDER) {
            repository.set(name, "1");
        }
        for (String name : WRITE_ORDER) {
            repository.set("n." + name, "1");
        }
        Map<String, Object> map = repository.toMap();
        Verify.isTrue(Arrays.asList("c", "a", "b", "n").equals(keyOrder(map)),
                "the top-level keys of toMap are not in write order");
        Verify.isTrue(Arrays.asList(WRITE_ORDER).equals(keyOrder(map.get("n"))),
                "the keys of a nested map of toMap are not in write order");
    }

    private static void keysStaySorted(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        for (String name : WRITE_ORDER) {
            repository.set(name, "1");
        }
        for (String name : WRITE_ORDER) {
            repository.set("n." + name, "1");
        }
        List<String> elements = new ArrayList<>();
        List<String> indexes = new ArrayList<>();
        for (int index = 0; index < SORTED_LIST_SIZE; index++) {
            elements.add("e" + index);
            indexes.add(Integer.toString(index));
        }
        Collections.sort(indexes);
        repository.set("s", elements);
        Verify.isTrue(
                Arrays.asList("a", "b", "c", "n", "s").equals(
                        new ArrayList<>(repository.keys(""))),
                "the top-level keys are not in natural String order");
        Verify.isTrue(Arrays.asList("a", "b", "c").equals(new ArrayList<>(repository.keys("n"))),
                "the keys of a prefix are not in natural String order");
        Verify.isTrue(indexes.equals(new ArrayList<>(repository.keys("s"))),
                "the keys of a stored list are not in natural String order");
    }

    private static void createdNodeShapeFollowsWriteOrder(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("t.0", "alpha");
        repository.set("t.1", "beta");
        repository.set("u.1", "beta");
        repository.set("u.0", "alpha");
        Map<String, Object> map = repository.toMap();
        Verify.isTrue(Arrays.asList("alpha", "beta").equals(map.get("t")),
                "two sets in order 0, 1 did not create a list");
        Verify.isTrue(
                isMapInOrder(map.get("u"), "1", "0"),
                "two sets in order 1, 0 did not create a map in write order");
        Verify.same("alpha", repository.get("u.0").orElse(null), "text of u.0");
        Verify.same("beta", repository.get("u.1").orElse(null), "text of u.1");
    }

    private static boolean isMapInOrder(Object node, String... expected) {
        return node instanceof Map && Arrays.asList(expected).equals(keyOrder(node));
    }

    private static List<String> keyOrder(Object node) {
        List<String> order = new ArrayList<>();
        if (node instanceof Map<?, ?> map) {
            for (Object name : map.keySet()) {
                order.add(String.valueOf(name));
            }
        }
        return order;
    }

    private static void toMapIsUnmodifiable(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a.b", "x");
        repository.set("list", Collections.singletonList("p"));
        Map<String, Object> map = repository.toMap();
        refuseChange(map);
        refuseChange((Map<?, ?>) map.get("a"));
        refuseChange((List<?>) map.get("list"));
    }

    private static void toMapIsSnapshot(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", "old");
        repository.set("branch.x", "1");
        repository.set("list", Collections.singletonList("p"));
        Map<String, Object> before = repository.toMap();
        repository.set("a", "new");
        repository.set("later", "added");
        repository.set("branch.y", "2");
        repository.push("list", "q");
        Verify.same("old", before.get("a"), "a value of an earlier toMap after a write");
        Verify.isTrue(!before.containsKey("later"), "an earlier toMap gains no key after a write");
        Verify.isTrue(((Map<?, ?>) before.get("branch")).size() == 1,
                "an earlier nested map gains no key after a write");
        Verify.isTrue(Collections.singletonList("p").equals(before.get("list")),
                "an earlier list is unchanged by a later push");
        Verify.same("new", repository.toMap().get("a"), "a value of a later toMap");
        Verify.isTrue(repository.toMap().containsKey("later"), "a later toMap sees the write");
    }

    private static void refuseChange(Map<?, ?> map) {
        Verify.isTrue(map != null, "a nested map is present");
        refuses(() -> rawPut(map), "a map of toMap accepts a put");
        for (Object value : map.values()) {
            if (value instanceof Map<?, ?> nested) {
                refuseChange(nested);
            } else if (value instanceof List<?> list) {
                refuseChange(list);
            }
        }
    }

    private static void refuseChange(List<?> list) {
        Verify.isTrue(list != null, "a list of toMap is present");
        refuses(() -> rawAdd(list), "a list of toMap accepts an add");
    }

    @SuppressWarnings("unchecked")
    private static void rawPut(Map<?, ?> map) {
        ((Map<String, Object>) map).put(ADDED_KEY, "x");
    }

    @SuppressWarnings("unchecked")
    private static void rawAdd(List<?> list) {
        ((List<Object>) list).add("x");
    }

    private static void refuses(Runnable change, String failure) {
        try {
            change.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        Verify.fail(failure);
    }
}

// --- about start ---
// desc: The snapshot rules of a repository: a snapshot is fixed at the call and never shows half
// of a setAll.
// outline: RepositorySnapshotChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.fresh;
import org.aristonis.diwan.contracts.testing.internal.ConcurrentRun;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the snapshot rules of a repository: the snapshot that {@code snapshot(prefix)}
 * returns keeps the state of the call, and it is never a mix of two writes.
 *
 * <p>Check names have the shape {@code repository.snapshot.<rule>} and never change once shipped.
 * Each check builds its own repository from the factory. The rules that hold for every source,
 * such as reads equal to the parent and full keys in errors, are in the {@code source.snapshot.}
 * group.
 *
 * <p>The check {@code neverHalfVisible} is probabilistic: it reads snapshots while a writer calls
 * {@code setAll}, so it can miss a snapshot that is built in several steps and passes by chance.
 * It never fails a snapshot that is built from one state.
 */
final class RepositorySnapshotChecks {

    private static final String GROUP = "repository.snapshot.";
    private static final String MAP_BRANCH = "m";
    private static final String LIST_BRANCH = "l";
    private static final String PAIR_BRANCH = "pair";
    private static final String PAIR_X = "x";
    private static final String PAIR_Y = "y";
    private static final String SEED = "seed";
    private static final String ELEMENT_PREFIX = "v";
    private static final int LIST_SIZE = 11;
    private static final int READER_THREADS = 4;
    private static final int PAIR_WRITES = 500;

    private RepositorySnapshotChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's supplier of a fresh, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check(GROUP, "fixedAtTheCall", () -> fixedAtTheCall(factory)));
        checks.add(check(GROUP, "neverHalfVisible", () -> neverHalfVisible(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static void fixedAtTheCall(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set(MAP_BRANCH + ".x", "1");
        repository.set(MAP_BRANCH + ".y", "2");
        for (int number = 0; number < LIST_SIZE; number++) {
            repository.push(LIST_BRANCH, ELEMENT_PREFIX + number);
        }
        ConfigSource whole = repository.snapshot("");
        ConfigSource map = repository.snapshot(MAP_BRANCH);
        ConfigSource list = repository.snapshot(LIST_BRANCH);
        Map<String, String> wholeBefore = copyOf(whole);
        Map<String, String> mapBefore = copyOf(map);
        Map<String, String> listBefore = copyOf(list);
        List<String> wholeListBefore = new ArrayList<>(whole.getStringList(LIST_BRANCH));
        assertLiterals(whole, map, list);

        repository.set(MAP_BRANCH + ".x", "changed");
        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put(MAP_BRANCH + ".y", "changed");
        pair.put(MAP_BRANCH + ".z", "added");
        pair.put("later", "added");
        repository.setAll(pair);
        repository.push(LIST_BRANCH, ELEMENT_PREFIX + LIST_SIZE);
        repository.prepend(LIST_BRANCH, "first");

        Verify.isTrue(wholeBefore.equals(copyOf(whole)),
                "a snapshot of the empty prefix changed after a later write");
        Verify.isTrue(mapBefore.equals(copyOf(map)),
                "a snapshot of a branch changed after a later set or setAll");
        Verify.isTrue(listBefore.equals(copyOf(list)),
                "a snapshot of a list changed after a later push or prepend");
        Verify.isTrue(wholeListBefore.equals(whole.getStringList(LIST_BRANCH)),
                "a list read from an earlier snapshot changed after a later push or prepend");
        assertLiterals(whole, map, list);
        Verify.isTrue(!map.get("z").isPresent() && !whole.get("later").isPresent(),
                "a key added after the call is visible in an earlier snapshot");
        Verify.same("added", repository.snapshot(MAP_BRANCH).get("z").orElse(null),
                "a key added by a later write in a later snapshot");
        Verify.isTrue(!(whole instanceof ConfigRepository) && !(map instanceof ConfigRepository)
                        && !(list instanceof ConfigRepository),
                "a snapshot is a writable repository");
    }

    private static void assertLiterals(ConfigSource whole, ConfigSource map, ConfigSource list) {
        Verify.same("1", whole.get(MAP_BRANCH + ".x").orElse(null),
                "a value of the snapshot of the empty prefix");
        Verify.same("1", map.get("x").orElse(null), "a value of a branch snapshot");
        Verify.same("2", map.get("y").orElse(null), "a second value of a branch snapshot");
        Verify.same(ELEMENT_PREFIX + (LIST_SIZE - 1),
                list.get(String.valueOf(LIST_SIZE - 1)).orElse(null),
                "the last element of a list snapshot");
        Verify.isTrue(list.keys("").size() == LIST_SIZE,
                "a list snapshot holds a different count of elements");
    }

    private static void neverHalfVisible(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        Map<String, Object> seed = new LinkedHashMap<>();
        seed.put(PAIR_BRANCH + "." + PAIR_X, SEED);
        seed.put(PAIR_BRANCH + "." + PAIR_Y, SEED);
        repository.setAll(seed);
        List<Runnable> readers = new ArrayList<>();
        for (int index = 0; index < READER_THREADS; index++) {
            readers.add(() -> checkPair(repository.snapshot(PAIR_BRANCH)));
        }
        Runnable writer = () -> {
            for (int number = 0; number < PAIR_WRITES; number++) {
                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put(PAIR_BRANCH + "." + PAIR_X, String.valueOf(number));
                pair.put(PAIR_BRANCH + "." + PAIR_Y, String.valueOf(number));
                repository.setAll(pair);
            }
        };
        RepositoryConcurrencyChecks.runTogether(readers, Collections.singletonList(writer),
                TimeUnit.SECONDS.toMillis(ConcurrentRun.START_WAIT_SECONDS));
        checkPair(repository.snapshot(PAIR_BRANCH));
    }

    private static void checkPair(ConfigSource snapshot) {
        Verify.isTrue(snapshot != null, "snapshot returned null during setAll");
        Optional<String> x = snapshot.get(PAIR_X);
        Optional<String> y = snapshot.get(PAIR_Y);
        Verify.isTrue(x.isPresent() && y.isPresent(),
                "a snapshot shows half of a setAll: only one of the two keys is present");
        Verify.isTrue(x.get().equals(y.get()),
                "a snapshot mixes two setAll calls: the two keys hold different writes");
    }

    private static Map<String, String> copyOf(ConfigSource source) {
        Map<String, String> copy = new LinkedHashMap<>();
        collect(source, "", copy);
        return copy;
    }

    private static void collect(ConfigSource source, String prefix, Map<String, String> into) {
        for (String name : source.keys(prefix)) {
            String key = prefix.isEmpty() ? name : prefix + "." + name;
            Optional<String> text = source.get(key);
            if (text.isPresent()) {
                into.put(key, text.get());
            }
            collect(source, key, into);
        }
    }
}

// --- about start ---
// desc: The has and stored-null rules of a repository: a stored null and a missing key differ,
// a branch key is present but reads empty, and a stored null reads empty and is never a text.
// outline: RepositoryHasChecks, of, hasValueNullAndMissing, hasBranch, storedNullReadsEmpty,
// storedNullIsNotText, Mode
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.fresh;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the has and stored-null rules of a repository.
 *
 * <p>Check names have the shape {@code repository.write.<rule>} and never change once shipped.
 */
final class RepositoryHasChecks {

    private RepositoryHasChecks() {}

    /** An enum for the typed reads of a stored null. */
    private enum Mode {
        FAST
    }

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's supplier of a fresh, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("hasValueNullAndMissing", () -> hasValueNullAndMissing(factory)));
        checks.add(check("hasBranch", () -> hasBranch(factory)));
        checks.add(check("storedNullReadsEmpty", () -> storedNullReadsEmpty(factory)));
        checks.add(check("storedNullIsNotText", () -> storedNullIsNotText(factory)));
        return Collections.unmodifiableList(new ArrayList<>(checks));
    }

    private static void hasValueNullAndMissing(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a", 1);
        repository.set("b", null);

        Verify.isTrue(repository.has("a"), "has is false for a key that holds a value");
        Verify.isTrue(repository.has("b"), "has is false for a stored null");
        Verify.isTrue(!repository.has("c"), "has is true for a key that holds nothing");
    }

    private static void hasBranch(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("a.b", 1);

        Verify.isTrue(repository.has("a"), "has is false for a key that has children");
        Verify.isTrue(!repository.get("a").isPresent(),
                "a key that has children reads a text instead of empty");
    }

    private static void storedNullReadsEmpty(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("b", null);

        Verify.isTrue(repository.get("b").equals(Optional.empty()),
                "a stored null does not read as an empty text");
        Verify.isTrue(repository.getInt("b").equals(Optional.empty()),
                "a stored null does not read as an empty int");
        Verify.isTrue(repository.getLong("b").equals(Optional.empty()),
                "a stored null does not read as an empty long");
        Verify.isTrue(repository.getDouble("b").equals(Optional.empty()),
                "a stored null does not read as an empty double");
        Verify.isTrue(repository.getBoolean("b").equals(Optional.empty()),
                "a stored null does not read as an empty boolean");
        Optional<Mode> mode = repository.getEnum("b", Mode.class);
        Verify.isTrue(mode.equals(Optional.empty()),
                "a stored null does not read as an empty enum");
        Optional<Duration> duration = repository.getDuration("b");
        Verify.isTrue(duration.equals(Optional.empty()),
                "a stored null does not read as an empty duration");
        List<String> list = repository.getStringList("b");
        Verify.isTrue(list != null && list.isEmpty(),
                "a stored null does not read as an empty list");
        Verify.isTrue(repository.has("b"), "has is false for a stored null");
    }

    private static void storedNullIsNotText(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = fresh(factory);
        repository.set("b", null);
        Map<String, Object> snapshot = repository.toMap();

        Verify.isTrue(snapshot.containsKey("b") && snapshot.get("b") == null,
                "a stored null is not present in toMap with the value null");
        Verify.isTrue(!repository.get("b").isPresent(),
                "a stored null reads as a text");
    }
}

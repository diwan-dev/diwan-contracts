// --- about start ---
// desc: Test-only broken source that hides the value of a key that has keys below it, with the
// shape check it must fail.
// outline: BrokenSourceShape, cases, DropsValueOfBranch
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variant of the in-memory source whose read returns empty for a key that has keys below
 * it, so a key with a value and children loses its value.
 *
 * <p>The holder lists 1 row; the runner pins that count.
 * The row is judged against the checks whose name starts with {@code source.shape.}. Its
 * expected failures are {@code valueAndChildren} (the value of a key with keys below it is
 * lost) and {@code snapshotKeepsParentValue} (the parent of a snapshot reads empty, so its
 * value is lost too).
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenSourceShape {

    private static final String SCOPE = "source.shape.";

    private BrokenSourceShape() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases =
                new ArrayList<>();
        cases.add(new BrokenCase<>("DropsValueOfBranch", SCOPE, DropsValueOfBranch::new,
                SCOPE + "valueAndChildren", SCOPE + "snapshotKeepsParentValue"));
        return cases;
    }

    /** A source whose read returns empty for a key that has keys below it. */
    private static final class DropsValueOfBranch extends InMemoryConfigSource {
        DropsValueOfBranch(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return keys(key).isEmpty() ? super.get(key) : Optional.empty();
        }
    }
}

// --- about start ---
// desc: Broken repositories that the snapshot checks of the repository kit must catch, as rows.
// outline: BrokenRepositorySnapshot, cases, LiveViewRepository, LiveView
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * The broken repositories of the snapshot checks, each with the checks it must fail.
 *
 * <p>The holder lists 1 row; the runner pins that count. The row name and the check name never
 * change once shipped.
 */
final class BrokenRepositorySnapshot {

    static final String GROUP = "repository.snapshot.";

    static final String FIXED_AT_THE_CALL = GROUP + "fixedAtTheCall";

    private BrokenRepositorySnapshot() {}

    /**
     * Lists the broken repositories of this family.
     *
     * @return the rows, scoped to the fixed-at-the-call check, never {@code null}
     */
    static List<BrokenCase<Supplier<? extends ConfigRepository>>> cases() {
        return List.of(
                row("liveView", LiveViewRepository::new, FIXED_AT_THE_CALL));
    }

    private static BrokenCase<Supplier<? extends ConfigRepository>> row(String name,
            Supplier<? extends ConfigRepository> factory, String... expectedFailed) {
        // A live view can also trip the concurrency check by chance, so the row runs one check.
        return new BrokenCase<>(name, FIXED_AT_THE_CALL, factory, expectedFailed);
    }

    /** A repository whose snapshot re-reads the repository on every call, never fixed. */
    static final class LiveViewRepository extends InMemoryConfigRepository {

        @Override
        public ConfigSource snapshot(String prefix) {
            return new LiveView(this, super.snapshot(prefix));
        }
    }

    /** A view of one prefix that validates through a fixed snapshot but reads the live state. */
    private static final class LiveView implements ConfigSource {

        private final ConfigRepository repository;
        private final ConfigSource fixed;

        LiveView(ConfigRepository repository, ConfigSource fixed) {
            this.repository = repository;
            this.fixed = fixed;
        }

        private String full(String key) {
            if (key.isEmpty()) {
                return fixed.prefix();
            }
            return fixed.prefix().isEmpty() ? key : fixed.prefix() + "." + key;
        }

        @Override
        public int maxKeyDepth() {
            return fixed.maxKeyDepth();
        }

        @Override
        public String prefix() {
            return fixed.prefix();
        }

        @Override
        public Optional<String> get(String key) {
            fixed.get(key);
            return repository.get(full(key));
        }

        @Override
        public Set<String> keys(String prefix) {
            fixed.keys(prefix);
            return repository.keys(full(prefix));
        }

        @Override
        public ConfigSource snapshot(String prefix) {
            return new LiveView(repository, fixed.snapshot(prefix));
        }
    }
}

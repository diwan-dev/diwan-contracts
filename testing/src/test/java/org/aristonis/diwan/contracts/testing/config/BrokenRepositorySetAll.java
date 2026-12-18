// --- about start ---
// desc: Test-only broken repositories that apply a setAll in part, accept a clash or walk the
// caller's list under the lock, for the setAll and lock checks of the repository kit.
// outline: BrokenRepositorySetAll, cases, PartialSetAllRepository, ClashAcceptingRepository,
// LockedWalkRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory repository that trip the setAll and lock checks of the
 * repository kit: a setAll that applies a map entry by entry, one that skips the entry of a
 * key clash, and a set that walks the caller's list under the lock every write needs.
 *
 * <p>The holder lists 3 rows; the runner pins that count. The other write rows are in
 * {@link BrokenRepositoryHas} and {@link BrokenRepositorySet}. Every row is compared against the
 * checks named {@code repository.write.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenRepositorySetAll {

    private static final String SCOPE = "repository.write.";

    private BrokenRepositorySetAll() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Supplier<ConfigRepository>>> cases() {
        List<BrokenCase<Supplier<ConfigRepository>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("PartialSetAllRepository", SCOPE,
                PartialSetAllRepository::new,
                SCOPE + "setAllIsAllOrNothingOnUnsupportedValue",
                SCOPE + "setAllIsAllOrNothingOnConflict",
                SCOPE + "setAllWritesInOrder",
                SCOPE + "setAllClashAppliesNothing"));
        cases.add(new BrokenCase<>("ClashAcceptingRepository", SCOPE,
                ClashAcceptingRepository::new, SCOPE + "setAllClashAppliesNothing"));
        cases.add(new BrokenCase<>("LockedWalkRepository", SCOPE,
                LockedWalkRepository::new, SCOPE + "noLockWhileCallerCodeRuns",
                SCOPE + "setReportsNullElementAsNullType"));
        return cases;
    }

    /** Applies a map entry by entry, so a failure leaves the earlier entries stored. */
    private static final class PartialSetAllRepository extends InMemoryConfigRepository {
        @Override
        public void setAll(Map<String, ?> values) {
            for (Map.Entry<String, ?> entry : new ArrayList<>(values.entrySet())) {
                set(entry.getKey(), entry.getValue());
            }
        }
    }

    /** Accepts a key and its own child in one map and skips the entry that conflicts. */
    private static final class ClashAcceptingRepository extends InMemoryConfigRepository {
        @Override
        public void setAll(Map<String, ?> values) {
            try {
                super.setAll(values);
            } catch (DiwanContractsConfigException error) {
                if (error.errorCode() != DiwanContractsErrorCode.CONFIG_KEYS_CLASH) {
                    throw error;
                }
                for (Map.Entry<String, ?> entry : new ArrayList<>(values.entrySet())) {
                    try {
                        set(entry.getKey(), entry.getValue());
                    } catch (DiwanContractsConfigException skipped) {
                        // The mutant skips the entry that conflicts, to show the clash is lost.
                    }
                }
            }
        }
    }

    /** Walks the caller's list while it holds the lock that every write needs. */
    private static final class LockedWalkRepository extends InMemoryConfigRepository {
        private final Object lock = new Object();

        @Override
        public void set(String key, Object value) {
            synchronized (lock) {
                if (value instanceof List<?> list) {
                    for (Object element : list) {
                        Objects.requireNonNull(element.toString());
                    }
                }
                super.set(key, value);
            }
        }
    }
}

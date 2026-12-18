// --- about start ---
// desc: Test-only broken repositories that mishandle a stored null, for the has and stored-null
// checks of the repository kit.
// outline: BrokenRepositoryHas, cases, NullAsTextRepository, HasFalseForNullRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory repository that trip the has and stored-null checks of the
 * repository kit: a stored null kept as the text {@code null}, and a {@code has} that says a
 * stored null is absent.
 *
 * <p>The holder lists 2 rows; the runner pins that count. The other write rows are in
 * {@link BrokenRepositorySet} and {@link BrokenRepositorySetAll}. Every row is compared against
 * the checks named {@code repository.write.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenRepositoryHas {

    private static final String SCOPE = "repository.write.";

    private BrokenRepositoryHas() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Supplier<ConfigRepository>>> cases() {
        List<BrokenCase<Supplier<ConfigRepository>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("NullAsTextRepository", SCOPE,
                NullAsTextRepository::new, SCOPE + "storedNullReadsEmpty",
                SCOPE + "storedNullIsNotText",
                SCOPE + "setBelowStoredListWritesByIndex",
                SCOPE + "keyBelowListIndexRefused"));
        cases.add(new BrokenCase<>("HasFalseForNullRepository", SCOPE,
                HasFalseForNullRepository::new, SCOPE + "hasValueNullAndMissing",
                SCOPE + "storedNullReadsEmpty",
                SCOPE + "setBelowStoredNullConflicts",
                SCOPE + "setAllStoresManyAndKeepsArgument"));
        return cases;
    }

    /** Stores a stored null as the text null. */
    private static final class NullAsTextRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            super.set(key, value == null ? "null" : value);
        }
    }

    /** Says a stored null is not present. */
    private static final class HasFalseForNullRepository extends InMemoryConfigRepository {
        @Override
        public boolean has(String key) {
            return super.has(key) && !(super.get(key).isEmpty() && keys(key).isEmpty());
        }
    }
}

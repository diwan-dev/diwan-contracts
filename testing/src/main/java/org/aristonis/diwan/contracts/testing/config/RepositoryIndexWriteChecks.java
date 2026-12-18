// --- about start ---
// desc: The index-write rules of a repository: a set below a stored list writes by index, appends
// at the size, and refuses a bad index or an unsupported value (checked before the index) without
// a change; setAll applies its entries in order; a key below a list index, and a push or prepend
// on a list index, are refused.
// outline: RepositoryIndexWriteChecks, check, setAllCheck, keyBelowIndexCheck
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.SERVERS;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the index-write rules of a repository: a set below a stored list, the order of
 * a {@code setAll}, and a key below a list index.
 *
 * <p>The check names keep the group {@code repository.write.} of {@link RepositorySetChecks},
 * which places the checks in their run order, and never change once shipped.
 */
final class RepositoryIndexWriteChecks {

    private static final String REDIS = "redis";
    private static final String REDIS_HOST = "redis.0.host";
    private static final String[] BAD_INDEXES = {"4", "-1", "x", "01", "+1",
        "99999999999999999999", "١"};

    private RepositoryIndexWriteChecks() {}

    /**
     * Builds the check of this rule.
     *
     * @param factory the implementation's factory of a new, empty repository
     * @return the check {@code repository.write.setBelowStoredListWritesByIndex}; never null
     */
    static ContractCheck check(Supplier<? extends ConfigRepository> factory) {
        return RepositoryKit.check("setBelowStoredListWritesByIndex",
                () -> setBelowStoredListWritesByIndex(factory));
    }

    /**
     * Builds the check of the order of a {@code setAll}.
     *
     * @param factory the implementation's factory of a new, empty repository
     * @return the check {@code repository.write.setAllWritesInOrder}; never null
     */
    static ContractCheck setAllCheck(Supplier<? extends ConfigRepository> factory) {
        return RepositoryKit.check("setAllWritesInOrder",
                () -> setAllWritesInOrder(factory));
    }

    /**
     * Builds the check of a key below a list index.
     *
     * @param factory the implementation's factory of a new, empty repository
     * @return the check {@code repository.write.keyBelowListIndexRefused}; never null
     */
    static ContractCheck keyBelowIndexCheck(Supplier<? extends ConfigRepository> factory) {
        return RepositoryKit.check("keyBelowListIndexRefused",
                () -> keyBelowListIndexRefused(factory));
    }

    private static void setBelowStoredListWritesByIndex(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = Verify.built(factory, "repository");
        repository.set(SERVERS, new ArrayList<>(Arrays.asList("x", "y")));
        Map<String, Object> earlier = repository.toMap();
        Map<String, Object> earlierCopy = KitCopies.deepCopyMap(earlier);

        writesAndAppends(repository);
        Verify.isTrue(earlier.equals(earlierCopy),
                "an index write changed a toMap result taken before it");
        refusesBadIndexes(repository);
        refusesUnsupportedValues(repository);
        storesFalsyValues(repository);
    }

    private static void writesAndAppends(ConfigRepository repository) {
        repository.set(SERVERS + ".0", "z");
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("z", "y")),
                "an index write below a stored list did not replace the first element");
        repository.set(SERVERS + ".1", 5);
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("z", 5)),
                "an index write below a stored list did not replace the last element");
        repository.set(SERVERS + ".2", "w");
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("z", 5, "w")),
                "an index write at the size of a stored list did not append");
        Verify.isTrue(repository.getStringList(SERVERS).equals(Arrays.asList("z", "5", "w")),
                "the text view of a stored list does not follow its index writes");
    }

    private static void refusesBadIndexes(ConfigRepository repository) {
        for (String index : BAD_INDEXES) {
            refusedWrite(repository, SERVERS + "." + index, "v",
                    DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                    DiwanContractsConfigSetConflictException.class,
                    "an index write with a bad index was not a conflict");
        }
    }

    private static void refusesUnsupportedValues(ConfigRepository repository) {
        Object[] unsupported = {null, new ArrayList<>(Arrays.asList("a")),
            new LinkedHashMap<String, Object>()};
        for (Object value : unsupported) {
            refusedWrite(repository, SERVERS + ".0", value,
                    DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    DiwanContractsConfigUnsupportedValueException.class,
                    "an index write of an unsupported value was not refused");
        }
        for (Object value : Arrays.asList(null, new LinkedHashMap<String, Object>())) {
            refusedWrite(repository, SERVERS + ".9", value,
                    DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    DiwanContractsConfigUnsupportedValueException.class,
                    "an unsupported value at an index past the end was not checked first");
        }
    }

    private static void storesFalsyValues(ConfigRepository repository) {
        repository.set(SERVERS + ".0", "");
        repository.set(SERVERS + ".1", 0);
        repository.set(SERVERS + ".2", false);
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("", 0, false)),
                "an index write of an empty text, zero or false was not stored");
    }

    private static void refusedWrite(ConfigRepository repository, String key, Object value,
            DiwanContractsErrorCode code, Class<? extends DiwanContractsConfigException> type,
            String message) {
        refused(repository, () -> repository.set(key, value), code, type, message);
    }

    private static void refused(ConfigRepository repository, Runnable action,
            DiwanContractsErrorCode code, Class<? extends DiwanContractsConfigException> type,
            String message) {
        Map<String, Object> before = KitCopies.deepCopyMap(repository.toMap());

        ConfigVerify.expectConfig(type, code, action);

        Verify.isTrue(repository.toMap().equals(before), message + ": the state changed");
    }

    private static Map<String, Object> ordered(String... keysAndValues) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int position = 0; position < keysAndValues.length; position += 2) {
            values.put(keysAndValues[position], keysAndValues[position + 1]);
        }
        return values;
    }

    private static void setAllWritesInOrder(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = Verify.built(factory, "repository");
        repository.set(SERVERS, new ArrayList<>(Arrays.asList("a", "b")));

        refusedSetAll(repository, ordered(SERVERS + ".3", "y", SERVERS + ".2", "x"),
                "a setAll that gives the index 3 before the index 2 was not a conflict");
        refusedSetAll(repository, ordered(SERVERS + ".0", "z", SERVERS + ".9", "q"),
                "a setAll with an index past the end was not all or nothing");
        repository.setAll(ordered(SERVERS + ".2", "x", SERVERS + ".3", "y"));
        Verify.isTrue(repository.toMap().get(SERVERS).equals(Arrays.asList("a", "b", "x", "y")),
                "a setAll of the indexes 2 and 3 in order did not append both");
        refusedSetAll(repository, ordered("w.0", "p", "w.2", "q"),
                "a setAll of the indexes 0 and 2 on a missing key was not a conflict");
        Verify.isTrue(!repository.has("w"), "a refused setAll left a key stored");
        repository.setAll(ordered("w.1", "p", "w.0", "q"));
        Object created = repository.toMap().get("w");
        Verify.isTrue(created instanceof Map
                && new ArrayList<>(((Map<?, ?>) created).keySet()).equals(Arrays.asList("1", "0")),
                "a setAll of the indexes 1 and 0 did not make a map in the order 1, 0");
    }

    private static void refusedSetAll(ConfigRepository repository, Map<String, Object> values,
            String message) {
        refused(repository, () -> repository.setAll(values),
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                DiwanContractsConfigSetConflictException.class, message);
    }

    private static void keyBelowListIndexRefused(Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = Verify.built(factory, "repository");
        repository.set(SERVERS, new ArrayList<>(Arrays.asList("a", "b")));

        for (String key : Arrays.asList(SERVERS + ".0.a", SERVERS + ".2.a", SERVERS + ".5.a")) {
            refusedWrite(repository, key, "v", DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    DiwanContractsConfigUnsupportedValueException.class,
                    "a key below a list index of a stored list was not refused");
        }
        refusedWrite(repository, SERVERS + ".x.a", "v",
                DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                DiwanContractsConfigSetConflictException.class,
                "a key below a segment that is not an index was not a conflict");
        refusesBelowCreatedIndex(repository);
        refusesListWritesByIndex(repository);
        repository.set("redis.1.host", "v");
        Object created = repository.toMap().get(REDIS);
        Verify.isTrue(created instanceof Map && ((Map<?, ?>) created).containsKey("1"),
                "a key below the index 1 of a missing key did not make a map");
    }

    private static void refusesListWritesByIndex(ConfigRepository repository) {
        DiwanContractsErrorCode code = DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE;
        Class<DiwanContractsConfigUnsupportedValueException> type =
                DiwanContractsConfigUnsupportedValueException.class;
        refused(repository, () -> repository.push(SERVERS + ".2", "x"), code, type,
                "a push on an index of a stored list was not refused");
        refused(repository, () -> repository.prepend(SERVERS + ".2", "x"), code, type,
                "a prepend on an index of a stored list was not refused");
    }

    private static void refusesBelowCreatedIndex(ConfigRepository repository) {
        DiwanContractsErrorCode code = DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE;
        Class<DiwanContractsConfigUnsupportedValueException> type =
                DiwanContractsConfigUnsupportedValueException.class;
        String message = "a key below the index 0 of a missing key was not refused";
        refusedWrite(repository, REDIS_HOST, "v", code, type, message);
        refused(repository, () -> repository.setAll(ordered(REDIS_HOST, "v")), code, type,
                message);
        refused(repository, () -> repository.push(REDIS_HOST, "v"), code, type, message);
        refused(repository, () -> repository.prepend(REDIS_HOST, "v"), code, type, message);
        refusedWrite(repository, "queue.0", null, code, type,
                "a null at the index 0 of a missing key was not refused");
    }
}

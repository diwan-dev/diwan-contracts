// --- about start ---
// desc: The list-write rules of a repository: prepend, push and the list reads.
// outline: RepositoryListChecks, of, existingList, missingKeyStartsList, indexedChildren,
// outOfOrderIndexMapBecomesList, nonIndexMapNotAList, replacesNotEdits, storedNullNotAList,
// singleValueNotAList, mapKeyNotAList, blockedPathConflicts, nullElementUnsupported,
// unsupportedElement, scalarElements, readsAreNumericAndUnmodifiable
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigSetConflictException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigUnsupportedValueException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import static org.aristonis.diwan.contracts.testing.config.RepositoryKit.check;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the list-write rules of a repository: prepend, push and the list reads.
 *
 * <p>Check names have the shape {@code repository.list.<rule>} and never change once shipped. A
 * rule that holds for both writes runs {@code prepend} and {@code push} in turn, each on its own
 * fresh repository.
 */
final class RepositoryListChecks {

    private static final String GROUP = "repository.list.";
    private static final String LIST = "servers";
    private static final int LONG_LIST_SIZE = 12;

    private RepositoryListChecks() {}

    /** The two writes of the group, with the place each puts its value. */
    private enum Write {
        PREPEND("prepend", true),
        PUSH("push", false);

        private final String label;
        private final boolean isFirst;

        Write(String label, boolean isFirst) {
            this.label = label;
            this.isFirst = isFirst;
        }

        void apply(ConfigRepository repository, String key, Object value) {
            if (isFirst) {
                repository.prepend(key, value);
            } else {
                repository.push(key, value);
            }
        }

        /** Returns the list that results from adding one element to a list, in this write's place. */
        List<String> expected(List<String> before, String element) {
            List<String> result = new ArrayList<>(before);
            result.add(isFirst ? 0 : result.size(), element);
            return result;
        }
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
        checks.add(check(GROUP, "existingList", () -> existingList(factory)));
        checks.add(check(GROUP, "missingKeyStartsList", () -> missingKeyStartsList(factory)));
        checks.add(check(GROUP, "indexedChildren", () -> indexedChildren(factory)));
        checks.add(check(GROUP, "outOfOrderIndexMapBecomesList",
                () -> outOfOrderIndexMapBecomesList(factory)));
        checks.add(check(GROUP, "replacesNotEdits", () -> replacesNotEdits(factory)));
        checks.add(check(GROUP, "storedNullNotAList", () -> storedNullNotAList(factory)));
        checks.add(check(GROUP, "singleValueNotAList", () -> singleValueNotAList(factory)));
        checks.add(check(GROUP, "mapKeyNotAList", () -> mapKeyNotAList(factory)));
        checks.add(check(GROUP, "nonIndexMapNotAList", () -> nonIndexMapNotAList(factory)));
        checks.add(check(GROUP, "blockedPathConflicts", () -> blockedPathConflicts(factory)));
        checks.add(check(GROUP, "nullElementUnsupported", () -> nullElementUnsupported(factory)));
        checks.add(check(GROUP, "unsupportedElement", () -> unsupportedElement(factory)));
        checks.add(check(GROUP, "scalarElements", () -> scalarElements(factory)));
        checks.add(check(GROUP, "readsAreNumericAndUnmodifiable",
                () -> readsAreNumericAndUnmodifiable(factory)));
        return Collections.unmodifiableList(new ArrayList<>(checks));
    }

    private static void existingList(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST, Arrays.asList("b", "c"));

            write.apply(repository, LIST, "a");

            Verify.isTrue(
                    repository.getStringList(LIST).equals(
                            write.expected(Arrays.asList("b", "c"), "a")),
                    write.label + " on a stored list put the value in the wrong place");
        }
    }

    private static void missingKeyStartsList(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();

            write.apply(repository, LIST, "x");

            Verify.isTrue(repository.getStringList(LIST).equals(Collections.singletonList("x")),
                    write.label + " on a missing key did not start a list of that one value");
            Verify.isTrue(repository.toMap().get(LIST) instanceof List
                    || repository.toMap().get(LIST) instanceof Map,
                    write.label + " on a missing key did not store a list");
        }
    }

    private static void indexedChildren(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.setAll(Verify.entries(LIST + ".0", "b", LIST + ".1", "c"));

            write.apply(repository, LIST, "a");

            List<String> expected = write.expected(Arrays.asList("b", "c"), "a");
            Verify.isTrue(
                    expected.equals(repository.getStringList(LIST)),
                    write.label + " on indexed children put the value in the wrong place");
            Verify.isTrue(expected.equals(repository.toMap().get(LIST)),
                    write.label + " on indexed children did not store a list");
        }
    }

    private static void outOfOrderIndexMapBecomesList(
            Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST + ".1", "b");
            repository.set(LIST + ".0", "a");
            Verify.isTrue(repository.toMap().get(LIST) instanceof Map,
                    write.label + " check setup: keys 1 then 0 did not make a map");

            write.apply(repository, LIST, "z");

            List<String> expected = write.expected(Arrays.asList("a", "b"), "z");
            Verify.isTrue(expected.equals(repository.getStringList(LIST)),
                    write.label + " on a map of the keys 0 and 1 put the value wrongly");
            Verify.isTrue(expected.equals(repository.toMap().get(LIST)),
                    write.label + " on a map of the keys 0 and 1 did not store a list");
        }
    }

    private static void nonIndexMapNotAList(Supplier<? extends ConfigRepository> factory) {
        List<List<String>> maps = Arrays.asList(
                Arrays.asList(".a", ".b"),
                Arrays.asList(".2", ".0"),
                Collections.singletonList(".1"));
        for (Write write : Write.values()) {
            for (int shape = 0; shape < maps.size(); shape++) {
                ConfigRepository repository = factory.get();
                for (String suffix : maps.get(shape)) {
                    repository.set(LIST + suffix, "x");
                }
                Map<String, Object> before = repository.toMap();
                String what = write.label + " on a map that is not 0 to n-1, shape " + shape;

                ConfigVerify.expectConfig(DiwanContractsConfigNotAListException.class,
                        DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                        () -> write.apply(repository, LIST, "z"));

                requireUnchanged(repository, before, what);
            }
        }
    }

    private static void replacesNotEdits(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST, Arrays.asList("b", "c"));
            Object earlier = repository.toMap().get(LIST);
            Map<String, Object> earlierMap = repository.toMap();

            write.apply(repository, LIST, "a");

            Verify.isTrue(earlier instanceof List
                    && earlier.equals(Arrays.asList("b", "c")),
                    write.label + " changed a list returned earlier by toMap");
            Verify.isTrue(earlierMap.get(LIST).equals(Arrays.asList("b", "c")),
                    write.label + " changed a snapshot returned earlier by toMap");
        }
    }

    private static void storedNullNotAList(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST, null);
            Map<String, Object> before = repository.toMap();

            ConfigVerify.expectConfig(DiwanContractsConfigNotAListException.class,
                    DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                    () -> write.apply(repository, LIST, "x"));

            requireUnchanged(repository, before, write.label + " on a stored null");
            Verify.isTrue(repository.has(LIST) && repository.toMap().containsKey(LIST)
                    && repository.toMap().get(LIST) == null,
                    write.label + " on a stored null changed the stored null");
        }
    }

    private static void singleValueNotAList(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST, "x");
            Map<String, Object> before = repository.toMap();

            ConfigVerify.expectConfig(DiwanContractsConfigNotAListException.class,
                    DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                    () -> write.apply(repository, LIST, "y"));

            requireUnchanged(repository, before, write.label + " on a single value");
            Verify.isTrue(repository.get(LIST).equals(Optional.of("x")),
                    write.label + " on a single value changed the value");
        }
    }

    private static void mapKeyNotAList(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set("m.x", 1);
            Map<String, Object> before = repository.toMap();

            ConfigVerify.expectConfig(DiwanContractsConfigNotAListException.class,
                    DiwanContractsErrorCode.CONFIG_NOT_A_LIST,
                    () -> write.apply(repository, "m", "y"));

            requireUnchanged(repository, before, write.label + " on a map key");
        }
    }

    private static void blockedPathConflicts(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository single = factory.get();
            single.set("a", 1);
            Map<String, Object> singleBefore = single.toMap();

            ConfigVerify.expectConfig(DiwanContractsConfigSetConflictException.class,
                    DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                    () -> write.apply(single, "a.b.c", "x"));

            requireUnchanged(single, singleBefore, write.label + " below a single value");

            ConfigRepository stored = factory.get();
            stored.set("a", null);
            Map<String, Object> storedBefore = stored.toMap();

            ConfigVerify.expectConfig(DiwanContractsConfigSetConflictException.class,
                    DiwanContractsErrorCode.CONFIG_SET_CONFLICT,
                    () -> write.apply(stored, "a.b", "x"));

            requireUnchanged(stored, storedBefore, write.label + " below a stored null");
        }
    }

    private static void nullElementUnsupported(Supplier<? extends ConfigRepository> factory) {
        for (Write write : Write.values()) {
            ConfigRepository repository = factory.get();
            repository.set(LIST, Arrays.asList("b"));
            Map<String, Object> before = repository.toMap();

            var error = ConfigVerify.expectConfig(
                    DiwanContractsConfigUnsupportedValueException.class,
                    DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                    () -> write.apply(repository, LIST, null));

            Verify.same("null", error.context().get("type"), write.label + " null element type");
            requireUnchanged(repository, before, write.label + " of a null element");
        }
    }

    private static void unsupportedElement(Supplier<? extends ConfigRepository> factory) {
        Object[] bad = {
            Arrays.asList("a", "b"), Collections.singletonMap("k", "v"), new Object(),
            Float.valueOf(1.5f), Short.valueOf((short) 1), Double.valueOf(Double.NaN),
            Double.valueOf(Double.POSITIVE_INFINITY), Duration.ofSeconds(-5)
        };
        for (Write write : Write.values()) {
            for (Object value : bad) {
                ConfigRepository repository = factory.get();
                repository.set(LIST, Arrays.asList("b"));
                Map<String, Object> before = repository.toMap();
                String what = write.label + " of " + value.getClass().getName();

                try {
                    ConfigVerify.expectConfig(DiwanContractsConfigUnsupportedValueException.class,
                            DiwanContractsErrorCode.CONFIG_UNSUPPORTED_VALUE,
                            () -> write.apply(repository, LIST, value));
                } catch (AssertionError failure) {
                    throw new AssertionError(what + ": " + failure.getMessage(),
                            failure);
                }

                requireUnchanged(repository, before, what);
            }
        }
    }

    private static void scalarElements(Supplier<? extends ConfigRepository> factory) {
        Object[] good = {"text", 7, 8L, 1.5d, true, Duration.ofSeconds(5)};
        for (Write write : Write.values()) {
            for (Object value : good) {
                ConfigRepository repository = factory.get();

                write.apply(repository, LIST, value);

                Verify.isTrue(repository.getStringList(LIST).size() == 1,
                        write.label + " of " + value.getClass().getName()
                                + " did not store one element");
            }
            ConfigRepository typed = factory.get();
            write.apply(typed, LIST, 7);
            write.apply(typed, LIST, 8L);
            List<?> stored = elements(typed.toMap().get(LIST));
            Verify.isTrue(stored.size() == 2 && stored.contains(7) && stored.contains(8L),
                    write.label + " did not keep a scalar element as its own type");
        }
    }

    private static void readsAreNumericAndUnmodifiable(
            Supplier<? extends ConfigRepository> factory) {
        ConfigRepository repository = factory.get();
        List<String> expected = new ArrayList<>();
        for (int index = 0; index < LONG_LIST_SIZE; index++) {
            repository.push(LIST, "v" + index);
            expected.add("v" + index);
        }

        List<String> read = repository.getStringList(LIST);

        Verify.isTrue(read.equals(expected),
                "the list after pushes is not in numeric index order 0, 1, 2, 10");
        try {
            read.add("x");
            Verify.fail("the list read after writes is modifiable");
        } catch (UnsupportedOperationException expectedFailure) {
            // The list is unmodifiable, as the contract requires.
        }
        Verify.isTrue(repository.getStringList(LIST).equals(expected),
                "a refused change of the read list reached the repository");
    }

    private static List<?> elements(Object stored) {
        if (stored instanceof List<?> list) {
            return list;
        }
        if (stored instanceof Map<?, ?> branch) {
            List<Object> values = new ArrayList<>();
            for (int index = 0; index < branch.size(); index++) {
                values.add(branch.get(Integer.toString(index)));
            }
            return values;
        }
        Verify.fail("the stored list is neither a list nor indexed children");
        return Collections.emptyList();
    }

    private static void requireUnchanged(
            ConfigRepository repository, Map<String, Object> before, String what) {
        Verify.isTrue(repository.toMap().equals(before), what + " changed the repository");
    }
}

// --- about start ---
// desc: Tests the list checks of the source kit against a correct source and broken ones.
// outline: SourceListKitTest
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ConfigSourceContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class SourceListKitTest {

    private static final String LIST_PREFIX = "source.list.";
    private static final String NUMERIC_INDEX = "0|[1-9][0-9]*";
    private static final Comparator<String> NUMERIC_ORDER =
            Comparator.comparingInt(Integer::parseInt);

    private static List<ContractCheck> listChecks(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        return new ConfigSourceContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(LIST_PREFIX))
                .collect(Collectors.toList());
    }

    private static Set<String> failedNames(
            Function<Map<String, String>, ? extends ConfigSource> factory) {
        Set<String> failed = new TreeSet<>();
        for (ContractCheck check : listChecks(factory)) {
            try {
                check.run();
            } catch (AssertionError expected) {
                failed.add(check.name());
            }
        }
        return failed;
    }

    private static List<String> readChildren(ConfigSource source, String key, List<String> names) {
        List<String> elements = new ArrayList<>();
        for (String name : names) {
            elements.add(
                    source.get(key + "." + name).orElseThrow(() -> ConfigException.notAList(key)));
        }
        return Collections.unmodifiableList(elements);
    }

    /** Reads the children in string order, so index 10 comes before 2. */
    private static final class StringOrderSource extends InMemoryConfigSource {
        StringOrderSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            Set<String> names = keys(key);
            if (get(key).isPresent()) {
                throw ConfigException.notAList(key);
            }
            return readChildren(this, key, new ArrayList<>(names));
        }
    }

    /** Splits every element on commas. */
    private static final class CommaSplitSource extends InMemoryConfigSource {
        CommaSplitSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            return super.getStringList(key).stream()
                    .flatMap(text -> Stream.of(text.split(",")))
                    .collect(Collectors.toUnmodifiableList());
        }
    }

    /** Reads a single value as an empty list. */
    private static final class SingleValueEmptySource extends InMemoryConfigSource {
        SingleValueEmptySource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            if (get(key).isPresent()) {
                return Collections.emptyList();
            }
            return super.getStringList(key);
        }
    }

    /** Accepts any integer names: a gap is skipped and {@code 01} counts as index 1. */
    private static final class LenientIndexSource extends InMemoryConfigSource {
        LenientIndexSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            if (get(key).isPresent()) {
                throw ConfigException.notAList(key);
            }
            List<String> names = keys(key).stream()
                    .filter(name -> name.matches("-?[0-9]+"))
                    .sorted(NUMERIC_ORDER)
                    .collect(Collectors.toList());
            if (names.size() != keys(key).size()) {
                throw ConfigException.notAList(key);
            }
            return readChildren(this, key, names);
        }
    }

    /** Ignores a sibling that is not an index. */
    private static final class IgnoreSiblingSource extends InMemoryConfigSource {
        IgnoreSiblingSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            if (get(key).isPresent()) {
                throw ConfigException.notAList(key);
            }
            List<String> indexes = keys(key).stream()
                    .filter(name -> name.matches(NUMERIC_INDEX))
                    .sorted(NUMERIC_ORDER)
                    .collect(Collectors.toList());
            if (indexes.isEmpty()) {
                return Collections.emptyList();
            }
            return readChildren(this, key, indexes);
        }
    }

    static Stream<Object[]> brokenSources() {
        Function<Map<String, String>, ConfigSource> stringOrder = StringOrderSource::new;
        Function<Map<String, String>, ConfigSource> commaSplit = CommaSplitSource::new;
        Function<Map<String, String>, ConfigSource> singleEmpty = SingleValueEmptySource::new;
        Function<Map<String, String>, ConfigSource> gapAccepted =
                LenientIndexSource::new;
        Function<Map<String, String>, ConfigSource> ignoreSibling = IgnoreSiblingSource::new;
        return Stream.of(
                new Object[] {"stringOrder", stringOrder, LIST_PREFIX + "numericOrder"},
                new Object[] {"commaSplit", commaSplit, LIST_PREFIX + "noCommaSplit"},
                new Object[] {"singleValueEmpty", singleEmpty, LIST_PREFIX + "singleValueNotAList"},
                new Object[] {"gapAccepted", gapAccepted, LIST_PREFIX + "gapNotAList"},
                new Object[] {
                    "leadingZeroAccepted", gapAccepted, LIST_PREFIX + "leadingZeroNotAList"},
                new Object[] {"siblingIgnored", ignoreSibling,
                    LIST_PREFIX + "nonNumericSiblingNotAList"});
    }

    @Test
    void listChecksHoldAtLeastOneCheck() {
        // Act
        List<ContractCheck> checks = listChecks(InMemoryConfigSource::new);

        // Assert
        assertFalse(checks.isEmpty());
    }

    @Test
    void everyListCheckPassesOnACorrectSource() {
        // Act and Assert
        for (ContractCheck check : listChecks(InMemoryConfigSource::new)) {
            assertDoesNotThrow(check::run, check.name());
        }
    }

    @Test
    void listCheckNamesAreUnique() {
        // Act
        List<String> names = listChecks(InMemoryConfigSource::new).stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(names.size(), new TreeSet<>(names).size());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenSources")
    void brokenSourceFailsTheMatchingCheck(
            String label, Function<Map<String, String>, ConfigSource> factory, String checkName) {
        // Act
        Set<String> failed = failedNames(factory);

        // Assert
        assertTrue(failed.contains(checkName), label + " failed only " + failed);
    }

    @Test
    void brokenSourceFailureMessageNamesTheRule() {
        // Arrange
        ContractCheck check = listChecks(CommaSplitSource::new).stream()
                .filter(candidate -> candidate.name().equals(LIST_PREFIX + "noCommaSplit"))
                .findFirst()
                .orElseThrow();

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().startsWith("rule " + check.name() + ": "));
    }
}

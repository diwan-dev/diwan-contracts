// --- about start ---
// desc: Test-only broken config sources that break the list rules, with the checks each must fail.
// outline: BrokenSourceList, cases, StringOrderSource, CommaSplitSource, SingleValueEmptySource,
// LenientIndexSource, IgnoreSiblingSource
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigNotAListException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken config sources whose defect is in how a list is read: children in string order,
 * elements split on commas, a single value read as an empty list, gap and leading-zero indexes
 * accepted, and a non-index sibling ignored.
 *
 * <p>Each variant is a nested subclass of {@link InMemoryConfigSource} that overrides
 * {@code getStringList}. The holder has five rows; the runner pins that
 * count.
 *
 * <p>Thread safety: stateless; the nested sources are not thread safe, like their parent.
 */
final class BrokenSourceList {

    /** Prefix of the check names of the list rules. */
    static final String LIST_PREFIX = "source.list.";

    private static final String NUMERIC_INDEX = "0|[1-9][0-9]*";
    private static final Comparator<String> NUMERIC_ORDER =
            Comparator.comparingInt(Integer::parseInt);

    private BrokenSourceList() {}

    /**
     * Builds the cases of this holder.
     *
     * @return a new list of cases in table order
     */
    static List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("stringOrder", LIST_PREFIX,
                (Function<Map<String, String>, ConfigSource>) StringOrderSource::new,
                LIST_PREFIX + "numericOrder",
                LIST_PREFIX + "gapNotAList",
                LIST_PREFIX + "leadingZeroNotAList",
                LIST_PREFIX + "negativeIndexNotAList",
                LIST_PREFIX + "nonNumericSiblingNotAList"));
        cases.add(new BrokenCase<>("commaSplit", LIST_PREFIX,
                (Function<Map<String, String>, ConfigSource>) CommaSplitSource::new,
                LIST_PREFIX + "noCommaSplit"));
        cases.add(new BrokenCase<>("singleValueEmpty", LIST_PREFIX,
                (Function<Map<String, String>, ConfigSource>) SingleValueEmptySource::new,
                LIST_PREFIX + "singleValueNotAList"));
        cases.add(new BrokenCase<>("lenientIndex", LIST_PREFIX,
                (Function<Map<String, String>, ConfigSource>) LenientIndexSource::new,
                LIST_PREFIX + "gapNotAList",
                LIST_PREFIX + "leadingZeroNotAList",
                LIST_PREFIX + "negativeIndexNotAList"));
        cases.add(new BrokenCase<>("ignoreSibling", LIST_PREFIX,
                (Function<Map<String, String>, ConfigSource>) IgnoreSiblingSource::new,
                LIST_PREFIX + "nonNumericSiblingNotAList",
                LIST_PREFIX + "gapNotAList",
                LIST_PREFIX + "leadingZeroNotAList",
                LIST_PREFIX + "negativeIndexNotAList"));
        return cases;
    }

    private static List<String> readChildren(ConfigSource source, String key, List<String> names) {
        List<String> elements = new ArrayList<>();
        for (String name : names) {
            elements.add(
                    source.get(key + "." + name)
                            .orElseThrow(() -> new DiwanContractsConfigNotAListException(key)));
        }
        return Collections.unmodifiableList(elements);
    }

    /** Reads the children in string order, so index 10 comes before 2. */
    static final class StringOrderSource extends InMemoryConfigSource {
        StringOrderSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            Set<String> names = keys(key);
            if (get(key).isPresent()) {
                throw new DiwanContractsConfigNotAListException(key);
            }
            return readChildren(this, key, new ArrayList<>(names));
        }
    }

    /** Splits every element on commas. */
    static final class CommaSplitSource extends InMemoryConfigSource {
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
    static final class SingleValueEmptySource extends InMemoryConfigSource {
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
    static final class LenientIndexSource extends InMemoryConfigSource {
        LenientIndexSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            if (get(key).isPresent()) {
                throw new DiwanContractsConfigNotAListException(key);
            }
            List<String> names = keys(key).stream()
                    .filter(name -> name.matches("-?[0-9]+"))
                    .sorted(NUMERIC_ORDER)
                    .collect(Collectors.toList());
            if (names.size() != keys(key).size()) {
                throw new DiwanContractsConfigNotAListException(key);
            }
            return readChildren(this, key, names);
        }
    }

    /** Ignores a sibling that is not an index. */
    static final class IgnoreSiblingSource extends InMemoryConfigSource {
        IgnoreSiblingSource(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public List<String> getStringList(String key) {
            if (get(key).isPresent()) {
                throw new DiwanContractsConfigNotAListException(key);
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
}

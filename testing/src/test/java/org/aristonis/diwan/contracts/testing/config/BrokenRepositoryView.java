// --- about start ---
// desc: Test-only broken repositories for the view checks: typed and text reads, double text,
// toMap copy and order, and key listing.
// outline: BrokenRepositoryView, cases, IntegerDiffers, Truncating, Cutting, DoubleText,
// PlainDoubleText, ZeroLosesSign, LenientBoolean, LenientDuration, LenientEnum, LenientInt,
// OtherKeyContext, ValueInMessage, ModifiableMap, LiveMap, NullAbsent, SortedToMapRepository,
// MapForIndexedKeysRepository, KeysInWriteOrderRepository, ListKeysNumericRepository,
// NumericSortShapeRepository
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.InMemoryConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * The broken variants of the reference repository that break the view checks of the repository
 * kit: typed reads, native text forms, the copy that {@code toMap} returns and the order of
 * keys.
 *
 * <p>The holder has 20 rows; the runner pins that count. The row scope is
 * {@code repository.view.}, and each row lists every view check its repository fails.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenRepositoryView {

    private static final String PREFIX = "repository.view.";

    private BrokenRepositoryView() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Supplier<ConfigRepository>>> cases() {
        List<BrokenCase<Supplier<ConfigRepository>>> cases = new ArrayList<>();
        cases.add(
                new BrokenCase<>(
                        "IntegerDiffers",
                        PREFIX,
                        IntegerDiffers::new,
                        PREFIX + "textAndTypedAgree"));
        cases.add(
                new BrokenCase<>(
                        "Truncating",
                        PREFIX,
                        Truncating::new,
                        PREFIX + "decimalIsNotInteger"));
        cases.add(
                new BrokenCase<>(
                        "Cutting",
                        PREFIX,
                        Cutting::new,
                        PREFIX + "decimalIsNotInteger"));
        cases.add(
                new BrokenCase<>(
                        "DoubleText",
                        PREFIX,
                        DoubleText::new,
                        PREFIX + "nativeTextForms"));
        cases.add(
                new BrokenCase<>(
                        "PlainDoubleText",
                        PREFIX,
                        PlainDoubleText::new,
                        PREFIX + "doubleRoundTrip"));
        cases.add(
                new BrokenCase<>(
                        "ZeroLosesSign",
                        PREFIX,
                        ZeroLosesSign::new,
                        PREFIX + "doubleRoundTrip"));
        cases.add(
                new BrokenCase<>(
                        "LenientBoolean",
                        PREFIX,
                        LenientBoolean::new,
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "LenientDuration",
                        PREFIX,
                        LenientDuration::new,
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "LenientEnum",
                        PREFIX,
                        LenientEnum::new,
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "LenientInt",
                        PREFIX,
                        LenientInt::new,
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "OtherKeyContext",
                        PREFIX,
                        OtherKeyContext::new,
                        PREFIX + "decimalIsNotInteger",
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "ValueInMessage",
                        PREFIX,
                        ValueInMessage::new,
                        PREFIX + "decimalIsNotInteger",
                        PREFIX + "nativeWrongTypeReads"));
        cases.add(
                new BrokenCase<>(
                        "ModifiableMap",
                        PREFIX,
                        ModifiableMap::new,
                        PREFIX + "toMapIsUnmodifiable",
                        PREFIX + "toMapKeepsWriteOrder"));
        cases.add(
                new BrokenCase<>(
                        "LiveMap",
                        PREFIX,
                        LiveMap::new,
                        PREFIX + "toMapIsSnapshot",
                        PREFIX + "branchReadsLikeList",
                        PREFIX + "toMapIsNested",
                        PREFIX + "toMapKeepsWriteOrder",
                        PREFIX + "createdNodeShapeFollowsWriteOrder",
                        PREFIX + "toMapIsUnmodifiable"));
        cases.add(
                new BrokenCase<>(
                        "NullAbsent",
                        PREFIX,
                        NullAbsent::new,
                        PREFIX + "nullAndBranchPresence"));
        cases.add(
                new BrokenCase<>(
                        "SortedToMapRepository",
                        PREFIX,
                        SortedToMapRepository::new,
                        PREFIX + "toMapKeepsWriteOrder",
                        PREFIX + "createdNodeShapeFollowsWriteOrder",
                        PREFIX + "toMapIsUnmodifiable"));
        cases.add(
                new BrokenCase<>(
                        "MapForIndexedKeysRepository",
                        PREFIX,
                        MapForIndexedKeysRepository::new,
                        PREFIX + "createdNodeShapeFollowsWriteOrder",
                        PREFIX + "branchReadsLikeList",
                        PREFIX + "toMapIsNested",
                        PREFIX + "toMapIsUnmodifiable",
                        PREFIX + "toMapIsSnapshot"));
        cases.add(
                new BrokenCase<>(
                        "KeysInWriteOrderRepository",
                        PREFIX,
                        KeysInWriteOrderRepository::new,
                        PREFIX + "keysStaySorted"));
        cases.add(
                new BrokenCase<>(
                        "ListKeysNumericRepository",
                        PREFIX,
                        ListKeysNumericRepository::new,
                        PREFIX + "keysStaySorted"));
        cases.add(
                new BrokenCase<>(
                        "NumericSortShapeRepository",
                        PREFIX,
                        NumericSortShapeRepository::new,
                        PREFIX + "createdNodeShapeFollowsWriteOrder"));
        return cases;
    }

    /** Reads the stored integer one higher as an int, so it differs from the same text. */
    private static final class IntegerDiffers extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            Optional<Integer> read = super.getInt(key);
            return key.equals("as.integer") && read.isPresent()
                    ? Optional.of(read.get() + 1) : read;
        }
    }

    /** Cuts a decimal text to an int instead of refusing it. */
    private static final class Truncating extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            Optional<String> text = get(key);
            if (text.isPresent() && text.get().contains(".")) {
                return Optional.of((int) Double.parseDouble(text.get()));
            }
            return super.getInt(key);
        }
    }

    /** Cuts a long above the int range to an int instead of refusing it. */
    private static final class Cutting extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            Optional<String> text = get(key);
            if (text.isPresent() && text.get().matches("-?[0-9]+")) {
                return Optional.of((int) Long.parseLong(text.get()));
            }
            return super.getInt(key);
        }
    }

    /** Gives a double a text that is not Double.toString. */
    private static final class DoubleText extends InMemoryConfigRepository {
        @Override
        public Optional<String> get(String key) {
            return super.get(key).map(text -> text.equals("2.5") ? "2.50" : text);
        }
    }

    /** Returns a map that a caller can change. */
    private static final class ModifiableMap extends InMemoryConfigRepository {
        @Override
        public Map<String, Object> toMap() {
            return new TreeMap<>(super.toMap());
        }
    }

    /** Returns a read-only view of a map that later writes still change. */
    private static final class LiveMap extends InMemoryConfigRepository {
        private final Map<String, Object> live = new TreeMap<>();

        @Override
        public void set(String key, Object value) {
            super.set(key, value);
            live.put(key, value);
        }

        @Override
        public Map<String, Object> toMap() {
            return Collections.unmodifiableMap(live);
        }
    }

    /** Reports a stored null as absent. */
    private static final class NullAbsent extends InMemoryConfigRepository {
        @Override
        public boolean has(String key) {
            return super.has(key) && (super.get(key).isPresent() || !keys(key).isEmpty());
        }
    }

    /** Returns a map whose keys run in natural order instead of write order. */
    private static final class SortedToMapRepository extends InMemoryConfigRepository {
        @Override
        public Map<String, Object> toMap() {
            return Collections.unmodifiableMap(sorted(super.toMap()));
        }

        @SuppressWarnings("unchecked")
        private static Map<String, Object> sorted(Map<String, Object> source) {
            Map<String, Object> result = new TreeMap<>();
            for (Map.Entry<String, Object> entry : source.entrySet()) {
                Object value = entry.getValue();
                result.put(entry.getKey(),
                        value instanceof Map ? sorted((Map<String, Object>) value) : value);
            }
            return result;
        }
    }

    /** Shows a stored list as a map with the keys 0 to n-1 in toMap. */
    private static final class MapForIndexedKeysRepository extends InMemoryConfigRepository {
        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : super.toMap().entrySet()) {
                result.put(entry.getKey(), asMap(entry.getValue()));
            }
            return Collections.unmodifiableMap(result);
        }

        private static Object asMap(Object value) {
            if (!(value instanceof List<?> list)) {
                return value;
            }
            Map<String, Object> indexed = new LinkedHashMap<>();
            for (int index = 0; index < list.size(); index++) {
                indexed.put(Integer.toString(index), list.get(index));
            }
            return Collections.unmodifiableMap(indexed);
        }
    }

    /** Lists the keys of a prefix in write order instead of natural String order. */
    private static final class KeysInWriteOrderRepository extends InMemoryConfigRepository {
        @Override
        public Set<String> keys(String prefix) {
            Object node = nodeAt(toMap(), prefix);
            if (!(node instanceof Map<?, ?> branch)) {
                return super.keys(prefix);
            }
            Set<String> names = new LinkedHashSet<>();
            for (Object name : branch.keySet()) {
                names.add(String.valueOf(name));
            }
            return Collections.unmodifiableSet(names);
        }
    }

    /** Lists the keys of a stored list in numeric order instead of natural String order. */
    private static final class ListKeysNumericRepository extends InMemoryConfigRepository {
        @Override
        public Set<String> keys(String prefix) {
            if (!(nodeAt(toMap(), prefix) instanceof List<?> list)) {
                return super.keys(prefix);
            }
            Set<String> names = new LinkedHashSet<>();
            for (int index = 0; index < list.size(); index++) {
                names.add(Integer.toString(index));
            }
            return Collections.unmodifiableSet(names);
        }
    }

    /** Makes a list of a created node whose keys are 0 to n-1 in any write order. */
    private static final class NumericSortShapeRepository extends InMemoryConfigRepository {
        @Override
        public void set(String key, Object value) {
            super.set(key, value);
            int dot = key.lastIndexOf('.');
            if (dot < 0) {
                return;
            }
            String parent = key.substring(0, dot);
            if (!(nodeAt(toMap(), parent) instanceof Map<?, ?> branch)) {
                return;
            }
            List<Object> elements = new ArrayList<>();
            for (int index = 0; index < branch.size(); index++) {
                if (!branch.containsKey(Integer.toString(index))) {
                    return;
                }
                elements.add(branch.get(Integer.toString(index)));
            }
            super.set(parent, elements);
        }
    }

    /** Writes a small double as plain decimal text instead of Double.toString. */
    private static final class PlainDoubleText extends InMemoryConfigRepository {
        @Override
        public Optional<String> get(String key) {
            return super.get(key).map(text -> text.equals("1.0E-5") ? "0.00001" : text);
        }
    }

    /** Reads a stored negative zero as positive zero. */
    private static final class ZeroLosesSign extends InMemoryConfigRepository {
        @Override
        public Optional<Double> getDouble(String key) {
            return super.getDouble(key).map(value -> value == 0.0 ? 0.0 : value);
        }
    }

    /** Reads any text other than true as false instead of refusing it. */
    private static final class LenientBoolean extends InMemoryConfigRepository {
        @Override
        public Optional<Boolean> getBoolean(String key) {
            return get(key).map(text -> text.equals("true"));
        }
    }

    /** Reads a bare number as seconds instead of refusing it. */
    private static final class LenientDuration extends InMemoryConfigRepository {
        @Override
        public Optional<Duration> getDuration(String key) {
            Optional<String> text = get(key);
            if (text.isPresent() && text.get().matches("[0-9]+")) {
                return Optional.of(Duration.ofSeconds(Long.parseLong(text.get())));
            }
            return super.getDuration(key);
        }
    }

    /** Reads a text that names no constant as absent instead of refusing it. */
    private static final class LenientEnum extends InMemoryConfigRepository {
        @Override
        public <E extends Enum<E>> Optional<E> getEnum(String key, Class<E> type) {
            return get(key).filter(text -> !text.matches("[0-9]+"))
                    .flatMap(text -> super.getEnum(key, type));
        }
    }

    /** Reads the text true as the int 1 instead of refusing it. */
    private static final class LenientInt extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            Optional<String> text = get(key);
            if (text.isPresent() && text.get().equals("true")) {
                return Optional.of(1);
            }
            return super.getInt(key);
        }
    }

    /** Names another key in the error of a refused decimal. */
    private static final class OtherKeyContext extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            try {
                return super.getInt(key);
            } catch (DiwanContractsConfigException error) {
                throw new DiwanContractsConfigValueInvalidException("other", Integer.class);
            }
        }
    }

    /** Repeats the stored value in the key of the error of a refused decimal. */
    private static final class ValueInMessage extends InMemoryConfigRepository {
        @Override
        public Optional<Integer> getInt(String key) {
            try {
                return super.getInt(key);
            } catch (DiwanContractsConfigException error) {
                throw new DiwanContractsConfigValueInvalidException(
                        key + "=" + get(key).orElse(""), Integer.class);
            }
        }
    }

    private static Object nodeAt(Map<String, Object> root, String prefix) {
        Object node = root;
        for (String segment : prefix.isEmpty() ? new String[0] : prefix.split("\\.")) {
            node = node instanceof Map<?, ?> branch ? branch.get(segment) : null;
        }
        return node;
    }
}

// --- about start ---
// desc: Tests the view checks of the repository kit against a correct and broken repositories.
// outline: RepositoryViewKitTest, IntegerDiffers, Truncating, Cutting, DoubleText, ModifiableMap,
// LiveMap, NullAbsent, ReverseOrder, PlainDoubleText, ZeroLosesSign, LenientBoolean,
// LenientDuration, LenientEnum, LenientInt, OtherKeyContext, ValueInMessage
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigValueInvalidException;
import org.aristonis.diwan.contracts.testing.ConfigRepositoryContract;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RepositoryViewKitTest {

    private static final String PREFIX = "repository.view.";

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

    /** Returns a map whose keys run in reverse order. */
    private static final class ReverseOrder extends InMemoryConfigRepository {
        @Override
        public Map<String, Object> toMap() {
            Map<String, Object> reversed = new TreeMap<>(Collections.reverseOrder());
            reversed.putAll(super.toMap());
            return Collections.unmodifiableMap(reversed);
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

    private static List<ContractCheck> viewChecks(Supplier<? extends ConfigRepository> factory) {
        return new ConfigRepositoryContract(factory).checks().stream()
                .filter(check -> check.name().startsWith(PREFIX))
                .collect(Collectors.toList());
    }

    private static ContractCheck check(Supplier<? extends ConfigRepository> factory, String rule) {
        return viewChecks(factory).stream()
                .filter(check -> check.name().equals(PREFIX + rule))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check " + rule));
    }

    static Stream<ContractCheck> checksOfCorrectRepository() {
        return viewChecks(InMemoryConfigRepository::new).stream();
    }

    static Stream<Arguments> brokenRepositories() {
        return Stream.of(
                Arguments.of("textAndTypedAgree", (Supplier<ConfigRepository>) IntegerDiffers::new),
                Arguments.of("decimalIsNotInteger", (Supplier<ConfigRepository>) Truncating::new),
                Arguments.of("decimalIsNotInteger", (Supplier<ConfigRepository>) Cutting::new),
                Arguments.of("nativeTextForms", (Supplier<ConfigRepository>) DoubleText::new),
                Arguments.of("doubleRoundTrip", (Supplier<ConfigRepository>) PlainDoubleText::new),
                Arguments.of("doubleRoundTrip", (Supplier<ConfigRepository>) ZeroLosesSign::new),
                Arguments.of(
                        "nativeWrongTypeReads", (Supplier<ConfigRepository>) LenientBoolean::new),
                Arguments.of(
                        "nativeWrongTypeReads", (Supplier<ConfigRepository>) LenientDuration::new),
                Arguments.of("nativeWrongTypeReads", (Supplier<ConfigRepository>) LenientEnum::new),
                Arguments.of("nativeWrongTypeReads", (Supplier<ConfigRepository>) LenientInt::new),
                Arguments.of(
                        "decimalIsNotInteger", (Supplier<ConfigRepository>) OtherKeyContext::new),
                Arguments.of(
                        "decimalIsNotInteger", (Supplier<ConfigRepository>) ValueInMessage::new),
                Arguments.of(
                        "toMapIsUnmodifiable", (Supplier<ConfigRepository>) ModifiableMap::new),
                Arguments.of("toMapIsSnapshot", (Supplier<ConfigRepository>) LiveMap::new),
                Arguments.of("nullAndBranchPresence", (Supplier<ConfigRepository>) NullAbsent::new),
                Arguments.of("toMapIsSorted", (Supplier<ConfigRepository>) ReverseOrder::new));
    }

    @Test
    void correctRepositoryHasViewChecksWithUniqueNames() {
        // Act
        List<ContractCheck> checks = viewChecks(InMemoryConfigRepository::new);

        // Assert
        assertFalse(checks.isEmpty());
        Set<String> names = new HashSet<>();
        for (ContractCheck check : checks) {
            assertTrue(names.add(check.name()), "duplicate name " + check.name());
        }
    }

    @ParameterizedTest
    @MethodSource("checksOfCorrectRepository")
    void correctRepositoryPassesEveryViewCheck(ContractCheck check) {
        // Act and Assert
        check.run();
    }

    @ParameterizedTest
    @MethodSource("brokenRepositories")
    void brokenRepositoryFailsTheMatchingCheckByName(
            String rule, Supplier<ConfigRepository> factory) {
        // Arrange
        ContractCheck check = check(factory, rule);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, check::run);

        // Assert
        assertTrue(failure.getMessage().startsWith("rule " + PREFIX + rule + ":"));
    }

    @Test
    void everyCheckBuildsItsOwnRepositoryFromTheFactory() {
        // Arrange
        AtomicInteger builds = new AtomicInteger();
        Supplier<ConfigRepository> counting = () -> {
            builds.incrementAndGet();
            return new InMemoryConfigRepository();
        };

        // Act
        List<ContractCheck> checks = viewChecks(counting);
        int before = builds.get();
        checks.forEach(ContractCheck::run);

        // Assert
        assertTrue(builds.get() - before >= checks.size());
    }

    @Test
    void factoryReturningNullFailsEveryViewCheck() {
        // Arrange
        Supplier<ConfigRepository> nullFactory = () -> null;

        // Act and Assert
        for (ContractCheck check : viewChecks(nullFactory)) {
            AssertionError failure = assertThrows(AssertionError.class, check::run);
            assertNotNull(failure.getMessage());
            assertTrue(failure.getMessage().startsWith("rule " + check.name() + ":"));
        }
    }
}

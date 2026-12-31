// --- about start ---
// desc: Tests the Jsonable kit: a correct fixture passes, no-op stubs fail every check, and
// each broken stub fails exactly the checks of the rule it breaks.
// outline: JsonableKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class JsonableKitTest {

    private static final String NOT_NULL = "jsonable.content.notNull";
    private static final String MATCHES = "jsonable.content.matchesExpected";
    private static final String COMPACT = "jsonable.text.compact";
    private static final String OUTER = "jsonable.text.noLeadingOrTrailingText";
    private static final String REPEAT = "jsonable.repeat.sameValueEachCall";

    private static final List<String> ALL_NAMES =
            Arrays.asList(NOT_NULL, MATCHES, COMPACT, OUTER, REPEAT);

    private static final String GOOD = "{\"a\":1}";
    private static final String MARKER = "secret-value-42";
    private static final String LONE_SURROGATE =
            "{\"a\":\"" + (char) Integer.parseInt("D800", 16) + "\"}";

    private static Object expected() {
        return Collections.singletonMap("a", 1);
    }

    private static JsonableContract kitOver(String... texts) {
        List<String> list = Arrays.asList(texts);
        return new JsonableContract(() -> new FixedJsonable(list), expected());
    }

    private static Set<String> names(String... names) {
        return new LinkedHashSet<>(Arrays.asList(names));
    }

    private static Set<String> failedBy(JsonableContract kit) {
        return KitCheckNames.failedNames(kit.checks());
    }

    private static DynamicTest brokenStub(String label, JsonableContract kit, Set<String> failed) {
        return DynamicTest.dynamicTest(label, () -> assertEquals(failed, failedBy(kit)));
    }

    @Test
    void referenceFixturePassesVerifyAll() {
        // Arrange
        JsonableContract kit = kitOver(GOOD);

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll);
    }

    @Test
    void referenceFixtureFailsNoCheck() {
        // Act
        Set<String> failed = failedBy(kitOver(GOOD));

        // Assert
        assertTrue(failed.isEmpty(), "failed: " + failed);
    }

    @Test
    void nullFactoryIsRejectedWithNullPointerException() {
        // Arrange
        Supplier<Jsonable> factory = null;

        // Act and Assert
        assertThrows(NullPointerException.class, () -> new JsonableContract(factory, expected()));
    }

    @Test
    void expectedOutsideTheValueModelIsRejectedWithIllegalArgumentException() {
        // Arrange
        Supplier<Jsonable> factory = () -> new FixedJsonable(Arrays.asList(GOOD));

        // Act and Assert
        assertThrows(IllegalArgumentException.class,
                () -> new JsonableContract(factory, new Object()));
    }

    @Test
    void nullExpectedIsAllowed() {
        // Arrange
        Supplier<Jsonable> factory = () -> new FixedJsonable(Arrays.asList("null"));

        // Act and Assert
        assertDoesNotThrow(() -> new JsonableContract(factory, null));
    }

    @Test
    void checksAreUnmodifiable() {
        // Arrange
        List<ContractCheck> checks = kitOver(GOOD).checks();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> checks.remove(0));
    }

    @Test
    void checkNamesAreUniqueAndInTheFixedOrder() {
        // Act
        List<String> names = kitOver(GOOD).checks().stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertEquals(ALL_NAMES, names);
        assertEquals(names.size(), new HashSet<>(names).size());
    }

    @Test
    void checkNamesHaveTheShapeJsonableGroupRule() {
        // Act
        List<String> names = kitOver(GOOD).checks().stream()
                .map(ContractCheck::name)
                .collect(Collectors.toList());

        // Assert
        assertTrue(names.stream().allMatch(name -> name.matches("jsonable\\.\\w+\\.\\w+")));
    }

    @TestFactory
    Stream<DynamicTest> noOpStubsFailEveryCheck() {
        return Stream.of(
                brokenStub("empty object", kitOver("{}"), new LinkedHashSet<>(ALL_NAMES)),
                brokenStub("null text", kitOver((String) null), new LinkedHashSet<>(ALL_NAMES)));
    }

    @TestFactory
    Stream<DynamicTest> brokenStubsFailExactlyTheirNamedChecks() {
        return Stream.of(
                brokenStub("whitespace outside strings", kitOver("{ \"a\": 1 }"),
                        names(COMPACT)),
                brokenStub("trailing line feed", kitOver(GOOD + "\n"), names(COMPACT, OUTER)),
                brokenStub("leading space", kitOver(" " + GOOD), names(COMPACT, OUTER)),
                brokenStub("two values", kitOver("{}{}"), new LinkedHashSet<>(ALL_NAMES)),
                brokenStub("lone surrogate", kitOver(LONE_SURROGATE),
                        new LinkedHashSet<>(ALL_NAMES)),
                brokenStub("second call differs", kitOver(GOOD, "{\"a\":2}"), names(REPEAT)));
    }

    @Test
    void fixtureThatThrowsDiwanContractsJsonEncodingExceptionFailsEveryCheck() {
        // Arrange
        RuntimeException failure = new DiwanContractsJsonNotFiniteException();
        JsonableContract kit = new JsonableContract(
                () -> new FixedJsonable(Arrays.asList(GOOD), failure), expected());

        // Act
        Set<String> failed = failedBy(kit);

        // Assert
        assertEquals(new LinkedHashSet<>(ALL_NAMES), failed);
    }

    @Test
    void thrownDiwanContractsJsonEncodingExceptionIsReportedAsAFailureOfTheData() {
        // Arrange
        RuntimeException failure = new DiwanContractsJsonNotFiniteException();
        JsonableContract kit = new JsonableContract(
                () -> new FixedJsonable(Arrays.asList(GOOD), failure), expected());

        // Act
        AssertionError error = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertTrue(error.getMessage().contains("failure of the data"), error.getMessage());
    }

    @Test
    void verifyAllNamesEveryFailedCheckOfANoOpStub() {
        // Arrange
        JsonableContract kit = kitOver("{}");

        // Act
        AssertionError error = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        for (String name : ALL_NAMES) {
            assertTrue(error.getMessage().contains(name), error.getMessage());
        }
    }

    static Stream<Arguments> passingValues() {
        return Stream.of(
                Arguments.of("null", null, "null"),
                Arguments.of("zero", 0, "0"),
                Arguments.of("false", false, "false"),
                Arguments.of("empty string", "", "\"\""),
                Arguments.of("empty list", Collections.emptyList(), "[]"),
                Arguments.of("empty map", Collections.emptyMap(), "{}"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("passingValues")
    void referenceFixtureOfEachSimpleValuePassesVerifyAll(
            String label, Object expected, String text) {
        // Arrange
        JsonableContract kit = new JsonableContract(
                () -> new FixedJsonable(Arrays.asList(text)), expected);

        // Act and Assert
        assertDoesNotThrow(kit::verifyAll, label);
    }

    @Test
    void emptyObjectAgainstANullExpectedValueFailsTheContentChecks() {
        // Arrange
        JsonableContract kit = new JsonableContract(
                () -> new FixedJsonable(Arrays.asList("{}")), null);

        // Act
        Set<String> failed = failedBy(kit);

        // Assert
        assertEquals(new LinkedHashSet<>(ALL_NAMES), failed);
    }

    @Test
    void failureTraceOfAThrowingFixtureNeverCarriesTheMessage() {
        // Arrange
        RuntimeException failure = new RuntimeException(MARKER);
        JsonableContract kit = new JsonableContract(
                () -> new FixedJsonable(Arrays.asList(GOOD), failure), expected());

        // Act
        AssertionError error = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertFalse(KitFailureTrace.fullTrace(error).contains(MARKER));
    }

    @Test
    void failureTraceOfAnInvalidTextNeverCarriesTheText() {
        // Arrange
        JsonableContract kit = kitOver("{\"a\":\"" + MARKER + "\" x}");

        // Act
        AssertionError error = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertFalse(KitFailureTrace.fullTrace(error).contains(MARKER));
    }

    @Test
    void secondCallThatDiffersFailsTheRepeatCheckWithTheDifferenceMessage() {
        // Arrange
        JsonableContract kit = kitOver(GOOD, "{\"a\":2}");
        ContractCheck repeat = kit.checks().stream()
                .filter(check -> REPEAT.equals(check.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no check named " + REPEAT));

        // Act
        AssertionError error = assertThrows(AssertionError.class, repeat::run);

        // Assert
        assertTrue(error.getMessage().contains("the second call gives another value"),
                error.getMessage());
    }
}

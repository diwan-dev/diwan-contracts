// --- about start ---
// desc: Tests of ContractCheck: refused null or blank arguments, the rule-prefixed failure
// message, and verifyAll running every check and reporting every failure.
// outline: ContractCheckTest
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of {@link ContractCheck}. */
final class ContractCheckTest {

    private static final String NAME = "source.read.sample";

    @Test
    void refusesNullName() {
        assertThrows(NullPointerException.class, () -> new ContractCheck(null, () -> { }));
    }

    @Test
    void refusesNullBody() {
        assertThrows(NullPointerException.class, () -> new ContractCheck(NAME, null));
    }

    @Test
    void refusesBlankName() {
        assertThrows(IllegalArgumentException.class, () -> new ContractCheck("  ", () -> { }));
    }

    @Test
    void nameAndToStringReturnTheRuleName() {
        ContractCheck check = new ContractCheck(NAME, () -> { });

        assertEquals(NAME, check.name());
        assertEquals(NAME, check.toString());
    }

    @Test
    void runPassesWhenTheBodyReturns() {
        ContractCheck check = new ContractCheck(NAME, () -> { });

        assertDoesNotThrow(check::run);
    }

    @Test
    void runPrefixesAnAssertionFailureWithTheRuleNameAndKeepsItAsCause() {
        AssertionError original = new AssertionError("detail");
        ContractCheck check = new ContractCheck(NAME, () -> {
            throw original;
        });

        AssertionError failure = assertThrows(AssertionError.class, check::run);

        assertEquals("rule " + NAME + ": detail", failure.getMessage());
        assertSame(original, failure.getCause());
    }

    @Test
    void runNamesTheClassOfAnUnexpectedExceptionAndNeverItsText() {
        ContractCheck check = new ContractCheck(NAME, () -> {
            throw new IllegalStateException("secret-value");
        });

        AssertionError failure = assertThrows(AssertionError.class, check::run);

        assertEquals(
                "rule " + NAME + ": threw java.lang.IllegalStateException", failure.getMessage());
        assertFalse(String.valueOf(failure.getCause().getMessage()).contains("secret-value"));
    }

    @Test
    void verifyAllDoesNothingWhenEveryCheckPasses() {
        List<ContractCheck> checks = List.of(
                new ContractCheck("a.b.one", () -> { }), new ContractCheck("a.b.two", () -> { }));

        assertDoesNotThrow(() -> ContractCheck.verifyAll(checks, "source"));
    }

    @Test
    void verifyAllRunsEveryCheckAndReportsEveryFailure() {
        List<String> ran = new ArrayList<>();
        List<ContractCheck> checks = List.of(
                new ContractCheck("a.b.one", () -> {
                    ran.add("one");
                    throw new AssertionError("first");
                }),
                new ContractCheck("a.b.two", () -> ran.add("two")),
                new ContractCheck("a.b.three", () -> {
                    ran.add("three");
                    throw new AssertionError("third");
                }));

        AssertionError failure = assertThrows(
                AssertionError.class, () -> ContractCheck.verifyAll(checks, "source"));

        assertEquals(List.of("one", "two", "three"), ran);
        assertEquals(
                "2 of 3 source rules failed:\nrule a.b.one: first\nrule a.b.three: third",
                failure.getMessage());
        assertEquals(2, failure.getSuppressed().length);
        assertTrue(failure.getSuppressed()[0].getMessage().startsWith("rule a.b.one"));
    }
}

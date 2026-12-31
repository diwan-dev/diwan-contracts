// --- about start ---
// desc: Tests of the generic BrokenCase row: refused null arguments, the unmodifiable expected
// set and the scope accessors.
// outline: BrokenCaseTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Tests of {@link BrokenCase}. */
final class BrokenCaseTest {

    private static final Object FACTORY = new Object();

    @Test
    void refusesNullName() {
        assertThrows(NullPointerException.class, () -> new BrokenCase<>(null, FACTORY, "a"));
    }

    @Test
    void refusesNullFactory() {
        assertThrows(NullPointerException.class, () -> new BrokenCase<>("n", (Object) null, "a"));
    }

    @Test
    void refusesNullScope() {
        assertThrows(
                NullPointerException.class, () -> new BrokenCase<>("n", null, FACTORY, "a"));
    }

    @Test
    void refusesNullExpectedArray() {
        assertThrows(
                NullPointerException.class,
                () -> new BrokenCase<>("n", FACTORY, (String[]) null));
    }

    @Test
    void refusesNullExpectedName() {
        assertThrows(NullPointerException.class, () -> new BrokenCase<>("n", FACTORY, "a", null));
    }

    @Test
    void expectedFailedCannotBeChanged() {
        BrokenCase<Object> row = new BrokenCase<>("n", FACTORY, "a", "b");

        assertThrows(UnsupportedOperationException.class, () -> row.expectedFailed().add("c"));
    }

    @Test
    void expectedFailedKeepsTheNamesGiven() {
        BrokenCase<Object> row = new BrokenCase<>("n", FACTORY, "a", "b");

        assertEquals(Set.of("a", "b"), row.expectedFailed());
    }

    @Test
    void expectedFailedIsNotAffectedByLaterChangesToTheArray() {
        String[] names = {"a"};
        BrokenCase<Object> row = new BrokenCase<>("n", FACTORY, names);

        names[0] = "z";

        assertEquals(Set.of("a"), row.expectedFailed());
    }

    @Test
    void formWithoutScopeHasAnEmptyScopeThatCoversEveryCheck() {
        BrokenCase<Object> row = new BrokenCase<>("n", FACTORY, "a");

        assertEquals("", row.scope());
        assertTrue(row.covers("any.check"));
    }

    @Test
    void scopeSelectsChecksByPrefix() {
        BrokenCase<Object> row = new BrokenCase<>("n", "repository.write.", FACTORY, "a");

        assertEquals("repository.write.", row.scope());
        assertTrue(row.covers("repository.write.set"));
        assertFalse(row.covers("repository.read.get"));
    }

    @Test
    void nameAndFactoryAreReturnedAsGiven() {
        BrokenCase<Object> row = new BrokenCase<>("variant", FACTORY);

        assertEquals("variant", row.name());
        assertSame(FACTORY, row.factory());
        assertTrue(row.expectedFailed().isEmpty());
    }
}

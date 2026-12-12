// --- about start ---
// desc: Tests the public shape of the pin kit: its members, check names and caller-side run.
// outline: ErrorCodePinShapeTest
// --- about end ---
package org.aristonis.diwan.contracts.pin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.ErrorCodePin;
import org.junit.jupiter.api.Test;

class ErrorCodePinShapeTest {

    private static ErrorCodePin goodKit() {
        return new ErrorCodePin(
                () -> ErrorCodePinShapeTest.class.getResourceAsStream("pin-a.txt"),
                "pin-a.txt",
                PinFixtures.GoodCode.class);
    }

    private static List<String> namesOf(List<ContractCheck> checks) {
        List<String> names = new ArrayList<>();
        for (ContractCheck check : checks) {
            names.add(check.name());
        }
        return names;
    }

    @Test
    void isAPublicFinalClassWithTheFourMembers() {
        int modifiers = ErrorCodePin.class.getModifiers();
        TreeSet<String> publicMethods = new TreeSet<>();
        for (Method method : ErrorCodePin.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                publicMethods.add(method.getName());
            }
        }
        int publicConstructors = 0;
        for (Constructor<?> constructor : ErrorCodePin.class.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                publicConstructors++;
            }
        }

        assertTrue(Modifier.isPublic(modifiers));
        assertTrue(Modifier.isFinal(modifiers));
        assertEquals(1, publicConstructors);
        assertEquals(
                new TreeSet<>(Arrays.asList("checks", "verifyAll", "withColumn")), publicMethods);
        assertTrue(Modifier.isPublic(ContractCheck.class.getModifiers()));
        assertTrue(Modifier.isFinal(ContractCheck.class.getModifiers()));
    }

    @Test
    void contractCheckConstructorStaysNonPublic() {
        for (Constructor<?> constructor : ContractCheck.class.getDeclaredConstructors()) {
            assertFalse(Modifier.isPublic(constructor.getModifiers()));
        }
    }

    @Test
    void checksListIsUnmodifiableAndRebuiltPerCall() {
        ErrorCodePin kit = goodKit();

        List<ContractCheck> first = kit.checks();
        List<ContractCheck> second = kit.checks();

        assertThrows(UnsupportedOperationException.class, () -> first.add(first.get(0)));
        assertNotSame(first, second);
        assertEquals(namesOf(first), namesOf(second));
    }

    @Test
    void verifyAllReturnsNormallyForACorrectPin() {
        ErrorCodePin kit = goodKit();

        kit.verifyAll();

        assertTrue(PinRuns.failedNames(kit.checks()).isEmpty());
    }

    @Test
    void checkNamesAreTheEightAndTheNineInOrder() {
        List<String> eight =
                Arrays.asList(
                        "pin.file.present",
                        "pin.file.notEmpty",
                        "pin.file.wellFormed",
                        "pin.file.noDuplicateCodes",
                        "pin.enum.noUnpinnedCode",
                        "pin.enum.noRemovedCode",
                        "pin.enum.kind",
                        "pin.enum.contextKeys");
        List<String> nine = new ArrayList<>(eight);
        nine.add("pin.enum.extraColumns");

        List<String> withoutColumn = namesOf(goodKit().checks());
        List<String> withColumn = namesOf(goodKit().withColumn("extra", code -> "x").checks());

        assertEquals(eight, withoutColumn);
        assertEquals(nine, withColumn);
        assertFalse(withColumn.contains("pin.enum.order"));
    }
}

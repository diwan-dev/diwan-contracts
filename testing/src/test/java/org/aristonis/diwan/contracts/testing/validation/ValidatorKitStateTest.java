// --- about start ---
// desc: Proves that the validator kit leaves locale, time zone, system properties and threads
// as it found them, and that a failing run prints no input marker.
// outline: ValidatorKitStateTest, liveThreadNames, brokenFactory
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ReferenceFactory;
import org.junit.jupiter.api.Test;

class ValidatorKitStateTest {

    private static final String SECRET = "secret-value-42";

    private static final String KIT_MARKER = "kit-input-marker-93";

    private static final String LEAKING_VARIANT = "MessageHoldsInput";

    private static List<String> liveThreadNames() {
        List<String> names = new ArrayList<>();
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            names.add(thread.getName());
        }
        return names;
    }

    private static Factory brokenFactory(String name) {
        List<BrokenCase<Factory>> all = new ArrayList<>();
        all.addAll(BrokenRun.cases());
        all.addAll(BrokenInput.cases());
        all.addAll(BrokenPath.cases());
        all.addAll(BrokenResult.cases());
        all.addAll(BrokenReadOnly.cases());
        for (BrokenCase<Factory> candidate : all) {
            if (candidate.name().equals(name)) {
                return candidate.factory();
            }
        }
        throw new AssertionError("no broken variant named " + name);
    }

    @Test
    void globalStateIsEqualBeforeAndAfterVerifyAll() {
        // Arrange
        ValidatorContract contract = new ValidatorContract(ReferenceFactory::new);
        Locale locale = Locale.getDefault();
        TimeZone zone = TimeZone.getDefault();
        Properties properties = new Properties();
        properties.putAll(System.getProperties());
        List<String> threadsBefore = liveThreadNames();

        // Act
        contract.verifyAll();

        // Assert
        assertEquals(locale, Locale.getDefault());
        assertEquals(zone, TimeZone.getDefault());
        assertEquals(properties, System.getProperties());
        List<String> startedByTheKit = liveThreadNames();
        startedByTheKit.removeAll(threadsBefore);
        assertTrue(startedByTheKit.isEmpty(), "the kit left a thread running");
    }

    @Test
    void aFailingRunPrintsNoMarker() {
        // Arrange
        ValidatorContract contract = new ValidatorContract(() -> brokenFactory(LEAKING_VARIANT));

        // Act
        AssertionError failure = assertThrows(AssertionError.class, contract::verifyAll);

        // Assert
        String trace = KitFailureTrace.fullTrace(failure);
        assertFalse(trace.contains(KIT_MARKER), "the trace carries the kit marker");
        assertFalse(trace.contains(SECRET), "the trace carries the secret marker");
        assertFalse(failure.getMessage().contains(KIT_MARKER), "the message carries the marker");
    }
}

// --- about start ---
// desc: Tests that the verifier kit passes the reference verifier and fails by name on a verifier
// that breaks only one rule.
// outline: VerifierKitTest
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.aristonis.diwan.contracts.internal.KitFailureTrace;
import org.aristonis.diwan.contracts.testing.internal.KitCheckNames;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;
import org.aristonis.diwan.contracts.validation.HitSource;
import org.aristonis.diwan.contracts.validation.HitSourceUnreachable;
import org.aristonis.diwan.contracts.validation.ReferenceVerifier;
import org.aristonis.diwan.contracts.validation.UncompromisedVerifier;
import org.junit.jupiter.api.Test;

class VerifierKitTest {

    private static final String SECRET = "secret-value-42";

    private static HitSource adapt(VerifierSource source) {
        return value -> {
            try {
                return source.timesSeen(value);
            } catch (VerifierSource.Unreachable | VerifierSource.ErrorAnswer signal) {
                throw new HitSourceUnreachable();
            }
        };
    }

    private static UncompromisedVerifier reference(VerifierSource source) {
        return new ReferenceVerifier(adapt(source));
    }

    private static UncompromisedVerifierContract kit(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        return new UncompromisedVerifierContract(factory);
    }

    private static Set<String> failed(
            Function<VerifierSource, ? extends UncompromisedVerifier> factory) {
        return KitCheckNames.failedNames(kit(factory).checks());
    }

    @Test
    void referenceVerifierPassesEveryCheck() {
        // Arrange
        UncompromisedVerifierContract kit = kit(VerifierKitTest::reference);

        // Act & Assert
        kit.verifyAll();
    }

    @Test
    void kitHoldsEightChecksInAFixedOrder() {
        // Arrange
        List<String> expected = Arrays.asList(
                "verifier.threshold.atLimitPasses", "verifier.threshold.aboveLimitFails",
                "verifier.threshold.negativeRejected", "verifier.empty.failsWithoutAsking",
                "verifier.empty.zeroIsAValue", "verifier.unavailable.unreachableThrows",
                "verifier.unavailable.errorAnswerThrows", "verifier.unavailable.neverPasses");

        // Act
        List<String> names = kit(VerifierKitTest::reference).checks().stream()
                .map(check -> check.name()).collect(Collectors.toList());

        // Assert
        assertEquals(expected, names);
    }

    @Test
    void factoryThatReturnsNullFailsEveryCheck() {
        // Arrange
        UncompromisedVerifierContract kit = kit(source -> null);

        // Act
        Set<String> failed = KitCheckNames.failedNames(kit.checks());

        // Assert
        assertEquals(kit.checks().size(), failed.size());
    }

    @Test
    void nullFactoryIsRejected() {
        // Arrange, Act & Assert
        assertThrows(NullPointerException.class, () -> new UncompromisedVerifierContract(null));
    }

    @Test
    void verifierThatPassesWhenTheSourceFailsBreaksTheUnavailableRules() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> {
                try {
                    return real.verify(value, threshold);
                } catch (DiwanContractsValidationException unavailable) {
                    return true;
                }
            };
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.unavailable.unreachableThrows",
                "verifier.unavailable.errorAnswerThrows",
                "verifier.unavailable.neverPasses"), failed);
    }

    @Test
    void verifierThatAddsTheValueAsCauseBreaksTheUnavailableThrows() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> {
                try {
                    return real.verify(value, threshold);
                } catch (DiwanContractsValidationException unavailable) {
                    unavailable.initCause(new IllegalStateException(value.toString()));
                    throw unavailable;
                }
            };
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.unavailable.unreachableThrows",
                "verifier.unavailable.errorAnswerThrows"), failed);
    }

    @Test
    void verifierThatSuppressesTheValueBreaksTheUnavailableThrows() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> {
                try {
                    return real.verify(value, threshold);
                } catch (DiwanContractsValidationException unavailable) {
                    unavailable.addSuppressed(new IllegalStateException(value.toString()));
                    throw unavailable;
                }
            };
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.unavailable.unreachableThrows",
                "verifier.unavailable.errorAnswerThrows"), failed);
    }

    @Test
    void failureReportNeverRepeatsTheLeakedValue() {
        // Arrange
        List<String> leaked = new ArrayList<>();
        UncompromisedVerifierContract kit = kit(source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> {
                try {
                    return real.verify(value, threshold);
                } catch (DiwanContractsValidationException unavailable) {
                    leaked.add(value.toString());
                    unavailable.addSuppressed(new IllegalStateException(value.toString()));
                    throw unavailable;
                }
            };
        });

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertFalse(leaked.isEmpty());
        assertTrue(failure.getMessage().contains("verifier.unavailable.unreachableThrows"));
        for (String text : leaked) {
            KitFailureTrace.assertNoValue(failure, text);
        }
    }

    @Test
    void verifierThatCountsOneTooManyBreaksTheRulesThatPass() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory =
                source -> reference(value -> source.timesSeen(value) + 1);

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(
                KitCheckNames.setOf(
                        "verifier.threshold.atLimitPasses",
                        "verifier.empty.zeroIsAValue"),
                failed);
    }

    @Test
    void verifierThatAcceptsOneTooManyBreaksTheFailRule() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory =
                source -> reference(value -> Math.max(0, source.timesSeen(value) - 1));

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(
                KitCheckNames.setOf(
                        "verifier.threshold.aboveLimitFails",
                        "verifier.empty.zeroIsAValue"),
                failed);
    }

    @Test
    void verifierThatClampsANegativeThresholdBreaksTheNegativeRule() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> real.verify(value, Math.max(threshold, 0));
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.threshold.negativeRejected"), failed);
    }

    @Test
    void verifierThatAsksForAnEmptyValueBreaksTheEmptyRule() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) -> {
                if (value.length() == 0) {
                    source.timesSeen(value);
                    return false;
                }
                return real.verify(value, threshold);
            };
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.empty.failsWithoutAsking"), failed);
    }

    @Test
    void verifierThatTreatsZeroAsEmptyBreaksTheZeroRule() {
        // Arrange
        Function<VerifierSource, UncompromisedVerifier> factory = source -> {
            UncompromisedVerifier real = reference(source);
            return (value, threshold) ->
                    !"0".contentEquals(value) && real.verify(value, threshold);
        };

        // Act
        Set<String> failed = failed(factory);

        // Assert
        assertEquals(KitCheckNames.setOf("verifier.empty.zeroIsAValue"), failed);
    }

    @Test
    void verifierThatLetsTheSignalEscapeIsReportedWithoutItsMarker() {
        // Arrange
        UncompromisedVerifierContract kit = kit(source -> (value, threshold) ->
                source.timesSeen(value) <= threshold);

        // Act
        AssertionError failure = assertThrows(AssertionError.class, kit::verifyAll);

        // Assert
        assertTrue(failure.getMessage().contains("verifier.unavailable.unreachableThrows"));
        KitFailureTrace.assertNoValue(failure, "source-marker-31");
        KitFailureTrace.assertNoValue(failure, SECRET);
    }
}

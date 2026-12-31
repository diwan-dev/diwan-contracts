// --- about start ---
// desc: Tests what a rule receives: a missing field, a present null, and a wrong-typed value,
// and which rule method a missing field reaches.
// outline: RuleInputTest, validatorFor, validatorAt, Recorder, TextRecorder, PresentLike,
// Forwarding
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleInputTest {

    private static Validator validatorAt(
            String key, Map<String, Object> data, ValidationRule... rules) {
        Map<String, List<ValidationRule>> ruleMap = new LinkedHashMap<>();
        ruleMap.put(key, Arrays.asList(rules));
        return new ReferenceFactory().make(data, ruleMap);
    }

    private static Validator validatorFor(Map<String, Object> data, ValidationRule... rules) {
        return validatorAt("x", data, rules);
    }

    @Test
    void missingFieldNeverReachesANonImplicitRule() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(), new SampleRules.Required(), counting);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, counting.calls());
    }

    @Test
    void missingFieldReachesAnImplicitRuleThatReportsItsFailure() {
        // Arrange
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(),
                new SampleRules.Required(),
                new SampleRules.Counting());

        // Act
        boolean hasX = validator.errors().has("x");

        // Assert
        assertTrue(hasX);
    }

    @Test
    void presentNullReachesTheRuleOnce() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertEquals(1, counting.calls());
    }

    @Test
    void presentNullIsPassedAsNull() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertNull(counting.values().get(0));
    }

    @Test
    void presentNullIsPassedWithItsAttributeName() {
        // Arrange
        SampleRules.Counting counting = new SampleRules.Counting();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", null);
        Validator validator = validatorFor(data, counting);

        // Act
        validator.fails();

        // Assert
        assertEquals("x", counting.attributes().get(0));
    }

    @Test
    void wrongTypeIsAFailure() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", Integer.valueOf(7));
        Validator validator = validatorFor(data, new SampleRules.MaxLength());

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void wrongTypeDoesNotThrow() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", Integer.valueOf(7));
        Validator validator = validatorFor(data, new SampleRules.MaxLength());

        // Act and Assert
        assertDoesNotThrow(validator::fails);
    }

    @Test
    void missingFieldCallsValidateMissingOnceAndNeverValidate() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator = validatorFor(Collections.<String, Object>emptyMap(), recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("missing:x"), recorder.log);
    }

    @Test
    void presentNullCallsValidateAndNeverValidateMissing() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator =
                validatorFor(Collections.<String, Object>singletonMap("x", null), recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("validate:x=null"), recorder.log);
    }

    @Test
    void presentNullThatIsAllowedStillCallsValidate() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator = validatorFor(
                Collections.<String, Object>singletonMap("x", null),
                new SampleRules.Nullable(),
                recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("validate:x=null"), recorder.log);
    }

    @Test
    void presentValueCallsValidateOnly() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator =
                validatorFor(Collections.<String, Object>singletonMap("x", "v"), recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("validate:x=v"), recorder.log);
    }

    @Test
    void ruleThatIsNotImplicitGetsNeitherCallForAMissingField() {
        // Arrange
        Recorder recorder = new Recorder(false);
        Validator validator = validatorFor(Collections.<String, Object>emptyMap(), recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.emptyList(), recorder.log);
    }

    @Test
    void missingNestedFieldCallsValidateMissingWithItsPath() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Map<String, Object> data = Collections.<String, Object>singletonMap(
                "user", new LinkedHashMap<String, Object>());
        Validator validator = validatorAt("user.name", data, recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("missing:user.name"), recorder.log);
    }

    @Test
    void onlyTheWildcardItemWithoutTheKeyCallsValidateMissing() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Map<String, Object> data = Collections.<String, Object>singletonMap(
                "items",
                Arrays.asList(
                        Collections.<String, Object>singletonMap("name", "a"),
                        Collections.<String, Object>emptyMap()));
        Validator validator = validatorAt("items.*.name", data, recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(
                Arrays.asList("validate:items.0.name=a", "missing:items.1.name"), recorder.log);
    }

    @Test
    void ruleAddedBySometimesCallsValidateMissingForAMissingField() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator = validatorFor(Collections.<String, Object>emptyMap());
        validator.sometimes("y", Arrays.<ValidationRule>asList(recorder), data -> true);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("missing:y"), recorder.log);
    }

    @Test
    void implicitTypeRuleCastsAMissingFieldWithoutValidateMissing() {
        // Arrange
        TextRecorder type = new TextRecorder();
        Validator validator = validatorFor(Collections.<String, Object>emptyMap(), type);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("cast:x=null"), type.log);
    }

    @Test
    void afterRuleNeverGetsValidateMissing() {
        // Arrange
        Recorder recorder = new Recorder(true);
        Validator validator = validatorFor(Collections.<String, Object>emptyMap());
        validator.after(recorder);

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("validate:={}"), recorder.log);
    }

    @Test
    void ruleThatRequiresPresenceAcceptsAPresentNull() {
        // Arrange
        Validator validator = validatorFor(
                Collections.<String, Object>singletonMap("x", null), new PresentLike());

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void ruleThatRequiresPresenceRejectsAMissingField() {
        // Arrange
        Validator validator =
                validatorFor(Collections.<String, Object>emptyMap(), new PresentLike());

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void forwardingWrapperKeepsThePassForAPresentNull() {
        // Arrange
        Validator validator = validatorFor(
                Collections.<String, Object>singletonMap("x", null),
                new Forwarding(new PresentLike()));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void forwardingWrapperKeepsTheFailureForAMissingField() {
        // Arrange
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(), new Forwarding(new PresentLike()));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void failingValidateMissingSkipsTheRemainingRulesOfThePath() {
        // Arrange
        Recorder later = new Recorder(true);
        Validator validator = validatorFor(
                Collections.<String, Object>emptyMap(), new PresentLike(), later);

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.emptyList(), later.log);
    }

    private static final class Recorder implements ValidationRule {

        private final boolean implicit;
        private final List<String> log = new ArrayList<>();

        Recorder(boolean implicit) {
            this.implicit = implicit;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            log.add("validate:" + attribute + "=" + value);
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            log.add("missing:" + attribute);
        }

        @Override
        public String ruleName() {
            return "recorder";
        }

        @Override
        public boolean implicit() {
            return implicit;
        }
    }

    private static final class TextRecorder implements TypeRule<String> {

        private final List<String> log = new ArrayList<>();

        @Override
        public String cast(String attribute, Object value, Failures fail) {
            log.add("cast:" + attribute + "=" + value);
            return null;
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            log.add("missing:" + attribute);
        }

        @Override
        public String ruleName() {
            return "text";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    private static final class PresentLike implements ValidationRule {

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            // Any present value passes, null included.
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            fail.fail("The " + attribute + " field must be present.");
        }

        @Override
        public String ruleName() {
            return "present";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    private static final class Forwarding implements ValidationRule {

        private final ValidationRule inner;

        Forwarding(ValidationRule inner) {
            this.inner = inner;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            inner.validate(attribute, value, fail);
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            inner.validateMissing(attribute, fail);
        }

        @Override
        public String ruleName() {
            return inner.ruleName();
        }

        @Override
        public boolean implicit() {
            return inner.implicit();
        }

        @Override
        public boolean allowsNull() {
            return inner.allowsNull();
        }

        @Override
        public boolean stopsOnFailure() {
            return inner.stopsOnFailure();
        }
    }
}

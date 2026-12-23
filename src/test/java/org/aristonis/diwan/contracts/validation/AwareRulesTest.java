// --- about start ---
// desc: Tests that aware rules are set up before every rule call, a missing field included, and
// share one read-only view.
// outline: AwareRulesTest, MissingProbe
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AwareRulesTest {

    private static Map<String, Object> sampleData(List<Object> tags) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("city", "Cairo");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("a", "one");
        data.put("b", "two");
        data.put("profile", profile);
        data.put("tags", tags);
        return data;
    }

    private static Map<String, Object> sampleData() {
        return sampleData(new ArrayList<Object>(Arrays.asList("x", "y")));
    }

    private static Map<String, List<ValidationRule>> rulesFor(ValidationRule probe) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.singletonList(probe));
        rules.put("b", Collections.singletonList(probe));
        return rules;
    }

    private static void runOnce(Map<String, Object> data, SampleRules.AwareProbe probe) {
        Validator validator = new ReferenceFactory().make(data, rulesFor(probe));
        validator.fails();
    }

    @Test
    void callbacksComeBeforeEveryValidateCall() {
        // Arrange
        SampleRules.AwareProbe probe = new SampleRules.AwareProbe();

        // Act
        runOnce(sampleData(), probe);

        // Assert
        assertEquals(
                Arrays.asList("setData", "validate:a", "setData", "validate:b"),
                probe.log);
    }

    @Test
    void topLevelDataViewRejectsChange() {
        // Arrange
        SampleRules.AwareProbe probe = new SampleRules.AwareProbe();

        // Act
        runOnce(sampleData(), probe);

        // Assert
        assertTrue(probe.topLevelRejected);
    }

    @Test
    void nestedDataViewRejectsChange() {
        // Arrange
        SampleRules.AwareProbe probe = new SampleRules.AwareProbe();

        // Act
        runOnce(sampleData(), probe);

        // Assert
        assertTrue(probe.nestedRejected);
    }

    @Test
    void setDataCopiesNestedStructures() {
        // Arrange
        List<Object> tags = new ArrayList<Object>(Arrays.asList("x", "y"));
        SampleRules.AwareProbe probe = new SampleRules.AwareProbe();
        Validator validator = new ReferenceFactory().make(sampleData(tags), rulesFor(probe));

        // Act
        tags.add("added-by-caller");
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("x", "y"), probe.copy().get("tags"));
    }

    @Test
    void separateProbeInstancesEachGetTheirOwnCalls() {
        // Arrange
        SampleRules.AwareProbe first = new SampleRules.AwareProbe();
        SampleRules.AwareProbe second = new SampleRules.AwareProbe();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.<ValidationRule>singletonList(first));
        rules.put("b", Collections.<ValidationRule>singletonList(second));

        // Act
        new ReferenceFactory().make(sampleData(), rules).fails();

        // Assert
        assertEquals(Arrays.asList("setData", "validate:a"), first.log);
        assertEquals(Arrays.asList("setData", "validate:b"), second.log);
    }

    @Test
    void everyDataAwareCallGetsTheSameViewInstance() {
        // Arrange
        SampleRules.AwareProbe probe = new SampleRules.AwareProbe();

        // Act
        runOnce(sampleData(), probe);

        // Assert
        assertEquals(2, probe.views.size());
        assertSame(probe.views.get(0), probe.views.get(1));
    }

    @Test
    void differentDataAwareRulesShareTheSameViewInstance() {
        // Arrange
        SampleRules.AwareProbe first = new SampleRules.AwareProbe();
        SampleRules.AwareProbe second = new SampleRules.AwareProbe();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.<ValidationRule>singletonList(first));
        rules.put("b", Collections.<ValidationRule>singletonList(second));
        Validator validator = new ReferenceFactory().make(sampleData(), rules);
        validator.after(second);

        // Act
        validator.fails();

        // Assert
        assertSame(first.views.get(0), second.views.get(0));
        assertSame(first.views.get(0), second.views.get(1));
    }

    @Test
    void sharedViewRejectsChangeFromAnyRule() {
        // Arrange
        SampleRules.AwareProbe first = new SampleRules.AwareProbe();
        SampleRules.AwareProbe second = new SampleRules.AwareProbe();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("a", Collections.<ValidationRule>singletonList(first));
        rules.put("b", Collections.<ValidationRule>singletonList(second));

        // Act
        new ReferenceFactory().make(sampleData(), rules).fails();

        // Assert
        assertTrue(first.topLevelRejected);
        assertTrue(second.topLevelRejected);
        assertTrue(second.nestedRejected);
    }

    @Test
    void callbacksComeBeforeValidateMissing() {
        // Arrange
        MissingProbe probe = new MissingProbe();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("missing", Collections.<ValidationRule>singletonList(probe));

        // Act
        new ReferenceFactory().make(sampleData(), rules).fails();

        // Assert
        assertEquals(Arrays.asList("setData", "setCasts", "validateMissing:missing"), probe.log);
    }

    @Test
    void validateMissingReadsOtherFields() {
        // Arrange
        MissingProbe probe = new MissingProbe();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("missing", Collections.<ValidationRule>singletonList(probe));
        rules.put("count", Collections.<ValidationRule>singletonList(
                new SampleRules.IntegerType(false)));
        Map<String, Object> data = sampleData();
        data.put("count", "7");

        // Act
        new ReferenceFactory().make(data, rules).fails();

        // Assert
        assertEquals("one", probe.seenInput);
        assertEquals(Integer.valueOf(7), probe.seenCast);
    }

    private static final class MissingProbe
            implements ValidationRule, DataAwareRule, CastAwareRule {

        private final List<String> log = new ArrayList<>();
        private Map<String, Object> data;
        private CastValues casts;
        private Object seenInput;
        private Object seenCast;

        @Override
        public void setData(Map<String, Object> data) {
            log.add("setData");
            this.data = data;
        }

        @Override
        public void setCasts(CastValues casts) {
            log.add("setCasts");
            this.casts = casts;
        }

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            log.add("validate:" + attribute);
        }

        @Override
        public void validateMissing(String attribute, Failures fail) {
            log.add("validateMissing:" + attribute);
            seenInput = data.get("a");
            seenCast = casts.get("count");
        }

        @Override
        public String ruleName() {
            return "missing_probe";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }
}

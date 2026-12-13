// --- about start ---
// desc: Tests the Factory contract: pass and fail, copy at make, null arguments, the single make.
// outline: ReferenceFactoryTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReferenceFactoryTest {

    private static final String SECRET = "secret-value-42";

    private final Factory factory = new ReferenceFactory();

    private static Map<String, List<ValidationRule>> rulesFor(String field, ValidationRule rule) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(field, new ArrayList<>(Arrays.asList(rule)));
        return rules;
    }

    private static Map<String, Object> dataOf(String field, Object value) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(field, value);
        return data;
    }

    @Test
    void makeReportsNoFailureWhenEveryRulePasses() {
        // Arrange
        Validator validator = factory.make(
                dataOf("name", "Ann"), rulesFor("name", new SampleRules.MaxLength()));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void makeReportsFailureWhenARuleFails() {
        // Arrange
        Validator validator = factory.make(
                dataOf("name", SECRET), rulesFor("name", new SampleRules.MaxLength()));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertTrue(fails);
    }

    @Test
    void changingDataAfterMakeDoesNotChangeTheResult() {
        // Arrange
        Map<String, Object> data = dataOf("name", "Ann");
        Validator validator = factory.make(data, rulesFor("name", new SampleRules.MaxLength()));
        data.put("name", SECRET);

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void changingANestedListAfterMakeDoesNotChangeTheResult() {
        // Arrange
        List<Object> tags = new ArrayList<>(Arrays.asList("ab"));
        Validator validator = factory.make(
                dataOf("tags", tags), rulesFor("tags.0", new SampleRules.MaxLength()));
        tags.set(0, SECRET);

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void changingRulesAfterMakeDoesNotChangeTheResult() {
        // Arrange
        Map<String, List<ValidationRule>> rules = rulesFor("name", new SampleRules.Never());
        Validator validator = factory.make(dataOf("name", "Ann"), rules);
        rules.get("name").add(new SampleRules.Failing("bad", "always bad"));
        rules.put("other", new ArrayList<ValidationRule>(
                Arrays.<ValidationRule>asList(new SampleRules.Failing("bad", "always bad"))));

        // Act
        boolean fails = validator.fails();

        // Assert
        assertFalse(fails);
    }

    @Test
    void makeRejectsNullData() {
        // Arrange
        Map<String, List<ValidationRule>> rules = rulesFor("name", new SampleRules.Never());

        // Act and Assert
        assertThrows(NullPointerException.class, () -> factory.make(null, rules));
    }

    @Test
    void makeRejectsNullRules() {
        // Arrange
        Map<String, Object> data = dataOf("name", "Ann");

        // Act and Assert
        assertThrows(NullPointerException.class, () -> factory.make(data, null));
    }

    @Test
    void factoryOffersOnlyMakeWithDataAndRules() {
        // Arrange
        Method[] methods = Factory.class.getDeclaredMethods();

        // Act
        Method only = methods.length == 1 ? methods[0] : null;

        // Assert
        assertEquals(1, methods.length);
        assertEquals("make", only.getName());
        assertEquals(2, only.getParameterCount());
    }

    @Test
    void ruleTextWithAPlaceholderComesBackUnchanged() {
        // Arrange
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "");
        Validator validator = factory.make(
                data, rulesFor("name", new SampleRules.Failing("bad", "Please enter :attribute")));

        // Act
        String message = validator.errors().field("name").first().get().message();

        // Assert
        assertEquals("Please enter :attribute", message);
    }
}

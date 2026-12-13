// --- about start ---
// desc: Tests that a rule on a list index runs only for index names made of plain digits that
// desc: name an existing item, through the reference factory and the counting sample rule.
// outline: IndexGrammarTest, elevenTags, ruleOn, ImplicitCounting
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IndexGrammarTest {

    private static final String ARABIC_INDIC_ONE = "١";

    private static Map<String, Object> elevenTags() {
        List<String> tags = Arrays.asList("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", tags);
        return data;
    }

    private static Map<String, Object> twoTags() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", Arrays.asList("a", "b"));
        return data;
    }

    private static Map<String, List<ValidationRule>> ruleOn(String key, ValidationRule rule) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put(key, Arrays.asList(rule));
        return rules;
    }

    @Test
    void zeroOneAndTenNameItemsOnlyWhenTheyExist() {
        // Arrange
        SampleRules.Counting zero = new SampleRules.Counting();
        SampleRules.Counting one = new SampleRules.Counting();
        SampleRules.Counting ten = new SampleRules.Counting();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("tags.0", Arrays.<ValidationRule>asList(zero));
        rules.put("tags.1", Arrays.<ValidationRule>asList(one));
        rules.put("tags.10", Arrays.<ValidationRule>asList(ten));
        SampleRules.Counting shortTen = new SampleRules.Counting();
        Validator validator = new ReferenceFactory().make(elevenTags(), rules);
        Validator shortValidator = new ReferenceFactory().make(
                twoTags(), ruleOn("tags.10", shortTen));

        // Act
        validator.fails();
        shortValidator.fails();

        // Assert
        assertEquals(1, zero.calls());
        assertEquals(1, one.calls());
        assertEquals(1, ten.calls());
        assertEquals(0, shortTen.calls());
    }

    @Test
    void leadingZeroSignAndNonAsciiDigitNameNoItem() {
        // Arrange
        SampleRules.Counting leadingZero = new SampleRules.Counting();
        SampleRules.Counting signed = new SampleRules.Counting();
        SampleRules.Counting arabicDigit = new SampleRules.Counting();
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        rules.put("tags.01", Arrays.<ValidationRule>asList(leadingZero));
        rules.put("tags.+1", Arrays.<ValidationRule>asList(signed));
        rules.put("tags." + ARABIC_INDIC_ONE, Arrays.<ValidationRule>asList(arabicDigit));
        Validator validator = new ReferenceFactory().make(elevenTags(), rules);

        // Act
        validator.fails();

        // Assert
        assertEquals(0, leadingZero.calls());
        assertEquals(0, signed.calls());
        assertEquals(0, arabicDigit.calls());
    }

    /** Implicit rule that records each call; it never fails. */
    private static final class ImplicitCounting implements ValidationRule {

        private final List<String> attributes = new ArrayList<>();
        private final List<Object> values = new ArrayList<>();

        @Override
        public void validate(String attribute, Object value, Failures fail) {
            attributes.add(attribute);
            values.add(value);
        }

        @Override
        public String ruleName() {
            return "implicit_count";
        }

        @Override
        public boolean implicit() {
            return true;
        }
    }

    @Test
    void implicitRuleOnBadIndexNamesRunsOnceWithNullAndNameAsWritten() {
        // Arrange
        String[] badNames = {"tags.01", "tags.+1", "tags." + ARABIC_INDIC_ONE};
        ImplicitCounting[] rules = new ImplicitCounting[badNames.length];
        Map<String, List<ValidationRule>> rulesByKey = new LinkedHashMap<>();
        for (int i = 0; i < badNames.length; i++) {
            rules[i] = new ImplicitCounting();
            rulesByKey.put(badNames[i], Arrays.<ValidationRule>asList(rules[i]));
        }
        Validator validator = new ReferenceFactory().make(elevenTags(), rulesByKey);

        // Act
        validator.fails();

        // Assert
        for (int i = 0; i < badNames.length; i++) {
            assertEquals(1, rules[i].attributes.size());
            assertEquals(badNames[i], rules[i].attributes.get(0));
            assertNull(rules[i].values.get(0));
        }
    }

    @Test
    void numberBeyondIntNamesNoItem() {
        // Arrange
        SampleRules.Counting beyondInt = new SampleRules.Counting();
        Validator validator = new ReferenceFactory().make(
                elevenTags(), ruleOn("tags.99999999999", beyondInt));

        // Act
        validator.fails();

        // Assert
        assertEquals(0, beyondInt.calls());
    }
}

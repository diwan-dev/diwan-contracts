// --- about start ---
// desc: Tests that every collection a validation result hands out is read-only and a copy.
// outline: ReadOnlyResultsTest
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;
import org.junit.jupiter.api.Test;

class ReadOnlyResultsTest {

    private static final String SECRET = "secret-value-42";

    private static ValidationError error(String field) {
        return new ReferenceError(field, SECRET, "failed", new SampleRules.Required());
    }

    private static List<ValidationError> sourceOf(String... fields) {
        List<ValidationError> source = new ArrayList<>();
        for (String field : fields) {
            source.add(error(field));
        }
        return source;
    }

    private static Validator failingValidator(Map<String, List<ValidationRule>> rules) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "");
        return new ReferenceFactory().make(data, rules);
    }

    private static Map<String, List<ValidationRule>> requiredOnName() {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        List<ValidationRule> list = new ArrayList<>();
        list.add(new SampleRules.Required());
        rules.put("name", list);
        return rules;
    }

    private static Map<String, Object> userData() {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("name", "ann");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", user);
        return data;
    }

    private static Validator passingValidator(Map<String, Object> data) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        List<ValidationRule> list = new ArrayList<>();
        list.add(new SampleRules.MaxLength());
        rules.put("user.name", list);
        return new ReferenceFactory().make(data, rules);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> nestedUser(Map<String, Object> validated) {
        return (Map<String, Object>) validated.get("user");
    }

    // ---- ValidationErrors.fields()

    @Test
    void errorsFieldsRejectsChange() {
        // Arrange
        Set<String> fields = ReferenceErrors.of(sourceOf("a")).fields();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> fields.add("z"));
    }

    @Test
    void errorsFieldsDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        Set<String> fields = ReferenceErrors.of(source).fields();

        // Act
        source.add(error("z"));

        // Assert
        assertEquals(1, fields.size());
    }

    // ---- ValidationErrors.all()

    @Test
    void errorsAllRejectsChange() {
        // Arrange
        List<ValidationError> all = ReferenceErrors.of(sourceOf("a")).all();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> all.add(error("z")));
    }

    @Test
    void errorsAllDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        List<ValidationError> all = ReferenceErrors.of(source).all();

        // Act
        source.add(error("z"));

        // Assert
        assertEquals(1, all.size());
    }

    // ---- ValidationErrors.toMap()

    @Test
    void errorsToMapRejectsChange() {
        // Arrange
        Map<String, List<ValidationError>> map = ReferenceErrors.of(sourceOf("a")).toMap();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> map.put("z", new ArrayList<ValidationError>()));
    }

    @Test
    void errorsToMapDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        Map<String, List<ValidationError>> map = ReferenceErrors.of(source).toMap();

        // Act
        source.add(error("z"));

        // Assert
        assertEquals(1, map.size());
    }

    @Test
    void errorsToMapInnerListRejectsChange() {
        // Arrange
        List<ValidationError> inner = ReferenceErrors.of(sourceOf("a")).toMap().get("a");

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> inner.add(error("a")));
    }

    @Test
    void errorsToMapInnerListDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        List<ValidationError> inner = ReferenceErrors.of(source).toMap().get("a");

        // Act
        source.add(error("a"));

        // Assert
        assertEquals(1, inner.size());
    }

    // ---- FieldErrors.rules()

    @Test
    void fieldRulesRejectsChange() {
        // Arrange
        List<String> rules = new ReferenceFieldErrors(sourceOf("a")).rules();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> rules.add("z"));
    }

    @Test
    void fieldRulesDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        List<String> rules = new ReferenceFieldErrors(source).rules();

        // Act
        source.add(new ReferenceError("a", SECRET, "failed", new SampleRules.MaxLength()));

        // Assert
        assertEquals(Arrays.asList("required"), rules);
    }

    // ---- FieldErrors.all()

    @Test
    void fieldAllRejectsChange() {
        // Arrange
        List<ValidationError> all = new ReferenceFieldErrors(sourceOf("a")).all();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> all.add(error("a")));
    }

    @Test
    void fieldAllDoesNotFollowItsSource() {
        // Arrange
        List<ValidationError> source = sourceOf("a");
        List<ValidationError> all = new ReferenceFieldErrors(source).all();

        // Act
        source.add(error("a"));

        // Assert
        assertEquals(1, all.size());
    }

    // ---- DiwanContractsValidationFailedException.errors().all()

    @Test
    void exceptionErrorsAllRejectsChange() {
        // Arrange
        DiwanContractsValidationFailedException thrown =
                new DiwanContractsValidationFailedException(new LiveListErrors(sourceOf("a")));
        List<ValidationError> all = thrown.errors().all();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> all.add(error("z")));
    }

    @Test
    void exceptionErrorsAllDoesNotFollowItsSource() {
        // Arrange
        LiveListErrors source = new LiveListErrors(sourceOf("a"));
        List<ValidationError> all =
                new DiwanContractsValidationFailedException(source).errors().all();

        // Act
        source.live().add(error("z"));

        // Assert
        assertEquals(1, all.size());
    }

    // ---- DiwanContractsValidationFailedException.errors().toMap()

    @Test
    void exceptionErrorsToMapRejectsChange() {
        // Arrange
        DiwanContractsValidationFailedException thrown =
                new DiwanContractsValidationFailedException(new LiveListErrors(sourceOf("a")));
        Map<String, List<ValidationError>> map = thrown.errors().toMap();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> map.put("z", new ArrayList<ValidationError>()));
    }

    @Test
    void exceptionErrorsToMapDoesNotFollowItsSource() {
        // Arrange
        LiveListErrors source = new LiveListErrors(sourceOf("a"));
        Map<String, List<ValidationError>> map =
                new DiwanContractsValidationFailedException(source).errors().toMap();

        // Act
        source.toMap().put("z", new ArrayList<ValidationError>());

        // Assert
        assertEquals(1, map.size());
    }

    @Test
    void exceptionErrorsToMapInnerListRejectsChange() {
        // Arrange
        DiwanContractsValidationFailedException thrown =
                new DiwanContractsValidationFailedException(new LiveListErrors(sourceOf("a")));
        List<ValidationError> inner = thrown.errors().toMap().get("a");

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> inner.add(error("a")));
    }

    @Test
    void exceptionErrorsToMapInnerListDoesNotFollowItsSource() {
        // Arrange
        LiveListErrors source = new LiveListErrors(sourceOf("a"));
        List<ValidationError> inner =
                new DiwanContractsValidationFailedException(source).errors().toMap().get("a");

        // Act
        source.toMap().get("a").add(error("a"));

        // Assert
        assertEquals(1, inner.size());
    }

    // ---- Validator.validated()

    @Test
    void validatedRejectsChange() {
        // Arrange
        Map<String, Object> validated = passingValidator(userData()).validated();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> validated.put("z", "x"));
    }

    @Test
    void validatedDoesNotFollowItsSource() {
        // Arrange
        Map<String, Object> data = userData();
        Map<String, Object> validated = passingValidator(data).validated();

        // Act
        data.put("extra", "x");

        // Assert
        assertEquals(1, validated.size());
    }

    @Test
    void validatedNestedMapRejectsChange() {
        // Arrange
        Map<String, Object> user = nestedUser(passingValidator(userData()).validated());

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, () -> user.put("z", "x"));
    }

    @Test
    void validatedNestedMapDoesNotFollowItsSource() {
        // Arrange
        Map<String, Object> data = userData();
        Map<String, Object> user = nestedUser(passingValidator(data).validated());

        // Act
        nestedUser(data).put("name", "bob");

        // Assert
        assertEquals("ann", user.get("name"));
    }

    // ---- Validator.failed()

    @Test
    void failedRejectsChange() {
        // Arrange
        Map<String, List<ValidationRule>> failed =
                failingValidator(requiredOnName()).failed();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> failed.put("z", new ArrayList<ValidationRule>()));
    }

    @Test
    void failedDoesNotFollowItsSource() {
        // Arrange
        Map<String, List<ValidationRule>> rules = requiredOnName();
        Map<String, List<ValidationRule>> failed = failingValidator(rules).failed();

        // Act
        rules.put("other", new ArrayList<ValidationRule>());

        // Assert
        assertEquals(1, failed.size());
    }

    @Test
    void failedInnerListRejectsChange() {
        // Arrange
        List<ValidationRule> inner =
                failingValidator(requiredOnName()).failed().get("name");

        // Act and Assert
        assertThrows(UnsupportedOperationException.class,
                () -> inner.add(new SampleRules.TextOnly()));
    }

    @Test
    void failedInnerListDoesNotFollowItsSource() {
        // Arrange
        Map<String, List<ValidationRule>> rules = requiredOnName();
        List<ValidationRule> inner = failingValidator(rules).failed().get("name");

        // Act
        rules.get("name").add(new SampleRules.TextOnly());

        // Assert
        assertEquals(1, inner.size());
    }
}

// --- about start ---
// desc: The checks of the text and data a validator hands back: a rule's text reaches the errors
//   and the bag unchanged, the bag mirrors the errors, identical texts collapse in the bag, and
//   validated data keeps only ruled keys in the input shape (lists stay lists, maps stay maps),
//   also when no ruled child of a parent is present.
// outline: ValidatorContentChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * The checks of the text and data a validator hands back: a rule's text reaches {@code errors()}
 * and the message bag exactly as the rule gave it, the bag lists the same fields and texts as the
 * errors, and identical texts under one field collapse to one in the bag. The validated group
 * checks {@code validated()} and {@code validate()}: only ruled keys remain, nesting and
 * {@code null} are kept, a list keeps its type and input order, a parent map or list whose ruled
 * children are all missing comes back empty, and a failed run throws.
 *
 * <p>Check names have the shape {@code validator.messages.<rule>} and
 * {@code validator.validated.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorContentChecks {

    private static final String FIELD = "a";
    private static final String OTHER_FIELD = "c";
    private static final String FAILING_NAME = "kit_fail";
    private static final String SECOND_NAME = "kit_req";
    private static final String THIRD_NAME = "kit_max";
    private static final String SAME_TEXT = "same";
    private static final String ADDRESS = "address";
    private static final String ADDRESS_CITY = "address.city";
    private static final String CITY = "city";
    private static final String TAGS = "tags";
    private static final String VALIDATED = "validated()";
    private static final char DOTLESS_I = '\u0131';
    private static final String SPECIAL_TEXT =
            "Enter :attribute :ATTRIBUTE :Attribute $1 \\ x\n" + DOTLESS_I;

    private ValidatorContentChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.messages.ruleTextUnchanged",
                () -> ruleTextUnchanged(factory)));
        checks.add(new ContractCheck("validator.messages.bagMirrorsErrors",
                () -> bagMirrorsErrors(factory)));
        checks.add(new ContractCheck("validator.messages.bagDedupsIdenticalTexts",
                () -> bagDedupsIdenticalTexts(factory)));
        addValidated(checks, factory);
        return checks;
    }

    private static void addValidated(
            List<ContractCheck> checks, Supplier<? extends Factory> factory) {
        checks.add(new ContractCheck("validator.validated.onlyOwnRuleKeys",
                () -> onlyOwnRuleKeys(factory)));
        checks.add(new ContractCheck("validator.validated.nestingNullAndMissing",
                () -> nestingNullAndMissing(factory)));
        checks.add(new ContractCheck("validator.validated.parentAndChildInEitherOrder",
                () -> parentAndChildInEitherOrder(factory)));
        checks.add(new ContractCheck("validator.validated.parentBringsNoUncheckedChildren",
                () -> parentBringsNoUncheckedChildren(factory)));
        checks.add(new ContractCheck("validator.validated.parentMapWithNoRuledChildIsEmpty",
                () -> parentMapWithNoRuledChildIsEmpty(factory)));
        checks.add(new ContractCheck("validator.validated.parentListWithNoRuledChildIsEmpty",
                () -> parentListWithNoRuledChildIsEmpty(factory)));
        checks.add(new ContractCheck("validator.validated.throwsFailedWithErrors",
                () -> throwsFailedWithErrors(factory)));
        checks.add(new ContractCheck("validator.validated.listStaysList",
                () -> listStaysList(factory)));
    }

    private static void ruleTextUnchanged(Supplier<? extends Factory> factory) {
        String text = fresh(SPECIAL_TEXT);
        ValidationRule failing = new ValidatorRules.Failing(FAILING_NAME, text);
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), failing));
        ValidationErrors errors = validator.errors();
        Verify.isTrue(errors.has(fresh(FIELD)),
                "the failing field has no error, so the rule text cannot be compared");
        List<ValidationError> own = errors.field(fresh(FIELD)).all();
        Verify.isTrue(own.size() == 1,
                "the failing field has " + own.size() + " errors, expected one");
        assertText(own.get(0).message(), "the error message");
        List<String> bagTexts = validator.getMessageBag().get(fresh(FIELD));
        Verify.isTrue(bagTexts != null && bagTexts.size() == 1,
                "the bag does not hold exactly one text for the failing field");
        assertText(bagTexts.get(0), "the bag text");
    }

    private static void assertText(String actual, String what) {
        Verify.isTrue(actual != null, what + " is null");
        Verify.isTrue(SPECIAL_TEXT.equals(actual) && actual.length() == SPECIAL_TEXT.length(),
                what + " differs from the rule text it was given");
    }

    private static void bagMirrorsErrors(Supplier<? extends Factory> factory) {
        Validator failing = make(factory,
                data(fresh(OTHER_FIELD), 1, fresh(FIELD), 2),
                rules(fresh(OTHER_FIELD),
                        new ValidatorRules.Failing(FAILING_NAME, fresh("first text")),
                        fresh(FIELD),
                        new ValidatorRules.Failing(SECOND_NAME, fresh("second text")),
                        new ValidatorRules.Failing(THIRD_NAME, fresh("third text"))));
        ValidationErrors errors = failing.errors();
        MessageBag bag = failing.getMessageBag();
        Verify.isTrue(errors.count() == 3,
                "the validator reported " + errors.count() + " errors, expected three");
        Verify.isTrue(bag != null, "getMessageBag returned null");
        List<String> errorFields = new ArrayList<>(errors.fields());
        ValidatorEquality.assertSame(errorFields, new ArrayList<>(bag.keys()),
                "the bag keys against the error fields");
        for (String field : errorFields) {
            List<String> expected = new ArrayList<>();
            for (ValidationError error : errors.field(field).all()) {
                expected.add(error.message());
            }
            ValidatorEquality.assertSame(expected, bag.get(field),
                    "the bag texts of a field against its error messages");
        }
        Validator passing = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), new ValidatorRules.Counting()));
        Verify.isTrue(passing.getMessageBag().isEmpty(),
                "a passing run gave a bag that is not empty");
    }

    private static void bagDedupsIdenticalTexts(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD),
                        new ValidatorRules.Failing(FAILING_NAME, fresh(SAME_TEXT)),
                        new ValidatorRules.Failing(SECOND_NAME, fresh(SAME_TEXT))));
        int count = validator.errors().field(fresh(FIELD)).all().size();
        Verify.isTrue(count == 2,
                "the validator reported " + count + " errors for the field, expected two");
        List<String> texts = validator.getMessageBag().get(fresh(FIELD));
        Verify.isTrue(texts != null && texts.size() == 1,
                "the bag did not collapse two identical texts under one field into one");
    }

    private static Map<String, Object> passing(
            Supplier<? extends Factory> factory, Map<String, Object> input, String... fields) {
        Object[] fieldAndRules = new Object[fields.length * 2];
        for (int i = 0; i < fields.length; i++) {
            fieldAndRules[i * 2] = fresh(fields[i]);
            fieldAndRules[i * 2 + 1] = new ValidatorRules.Counting();
        }
        return make(factory, input, rules(fieldAndRules)).validated();
    }

    private static Map<String, Object> city() {
        return data(fresh(CITY), fresh("x"));
    }

    private static void onlyOwnRuleKeys(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh("a"), 1, fresh("b"), 2, fresh("c"), 3);
        Map<String, Object> expected = data(fresh("a"), 1, fresh("c"), 3);
        Map<String, Object> viaValidated = passing(factory, input, "a", "c");
        ValidatorEquality.assertSame(expected, viaValidated, "validated() with two ruled keys");
        Verify.isTrue(!viaValidated.isEmpty(), "validated() is empty for ruled keys");
        ReadOnlyProbe.assertReadOnly(viaValidated, VALIDATED);
        Validator other = make(factory, input,
                rules(fresh("a"), new ValidatorRules.Counting(),
                        fresh("c"), new ValidatorRules.Counting()));
        Map<String, Object> viaValidate = other.validate();
        ValidatorEquality.assertSame(expected, viaValidate, "validate() with two ruled keys");
        ReadOnlyProbe.assertReadOnly(viaValidate, "validate()");
    }

    private static void nestingNullAndMissing(Supplier<? extends Factory> factory) {
        Map<String, Object> address = city();
        address.put(fresh("zip"), 1);
        Map<String, Object> input = data(fresh(ADDRESS), address, fresh("n"), null,
                fresh("p"), null, fresh("s"), fresh("str"));
        Map<String, Object> actual = passing(
                factory, input, ADDRESS_CITY, "n", "m", "p.x", "s.x");
        Map<String, Object> expected = data(fresh(ADDRESS), city(), fresh("n"), null);
        ValidatorEquality.assertSame(expected, actual, "validated() with nested and null input");
        Verify.isTrue(actual.containsKey(fresh("n")),
                "validated() dropped a key whose value is null");
    }

    private static void parentAndChildInEitherOrder(Supplier<? extends Factory> factory) {
        Map<String, Object> expected = data(fresh(ADDRESS), city());
        Map<String, Object> address = city();
        address.put(fresh("zip"), 1);
        Map<String, Object> parentFirst = passing(
                factory, data(fresh(ADDRESS), address), ADDRESS, ADDRESS_CITY);
        ValidatorEquality.assertSame(expected, parentFirst, "validated() with parent first");
        Map<String, Object> childFirst = passing(
                factory, data(fresh(ADDRESS), address), ADDRESS_CITY, ADDRESS);
        ValidatorEquality.assertSame(expected, childFirst, "validated() with child first");
    }

    private static void parentBringsNoUncheckedChildren(Supplier<? extends Factory> factory) {
        Map<String, Object> whole = city();
        whole.put(fresh("zip"), 1);
        Map<String, Object> input = data(fresh(ADDRESS), whole);
        ValidatorEquality.assertSame(data(fresh(ADDRESS), whole),
                passing(factory, input, ADDRESS), "validated() with the parent ruled alone");
        ValidatorEquality.assertSame(data(fresh(ADDRESS), city()),
                passing(factory, input, ADDRESS, ADDRESS_CITY),
                "validated() with the parent and one child ruled");
    }

    private static void parentMapWithNoRuledChildIsEmpty(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh(ADDRESS), data(fresh("zip"), 1));
        ValidatorEquality.assertSame(data(fresh(ADDRESS), data()),
                passing(factory, input, ADDRESS, ADDRESS_CITY),
                "validated() with a ruled map and its ruled child missing");
        Validator later = make(factory, input,
                rules(fresh(ADDRESS), new ValidatorRules.Counting()));
        later.sometimes(fresh(ADDRESS_CITY),
                Collections.<ValidationRule>singletonList(new ValidatorRules.Counting()),
                given -> true);
        ValidatorEquality.assertSame(data(fresh(ADDRESS), data()), later.validated(),
                "validated() with the rule of the missing child added by sometimes");
        plainParentStaysAsItIs(factory, fresh("str"));
        plainParentStaysAsItIs(factory, null);
    }

    private static void plainParentStaysAsItIs(
            Supplier<? extends Factory> factory, Object value) {
        ValidatorEquality.assertSame(data(fresh(ADDRESS), value),
                passing(factory, data(fresh(ADDRESS), value), ADDRESS, ADDRESS_CITY),
                "validated() with a ruled parent that is neither a map nor a list");
    }

    private static void parentListWithNoRuledChildIsEmpty(Supplier<? extends Factory> factory) {
        Map<String, Object> input = data(fresh("items"), list(data(fresh("evil"), 1)));
        ValidatorEquality.assertSame(data(fresh("items"), list()),
                passing(factory, input, "items", "items.*.name"),
                "validated() with a ruled list and no ruled child in any item");
        // Each item is a parent named by a star, and only the first one has the ruled child.
        Map<String, Object> mixed = data(fresh("items"), list(
                data(fresh("name"), fresh("a"), fresh("evil"), 1), data(fresh("evil"), 2)));
        ValidatorEquality.assertSame(
                data(fresh("items"), list(data(fresh("name"), fresh("a")), data())),
                passing(factory, mixed, "items.*", "items.*.name"),
                "validated() with ruled items of which one has no ruled child");
    }

    private static void throwsFailedWithErrors(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), new ValidatorRules.Failing(FAILING_NAME, fresh(SAME_TEXT))));
        DiwanContractsValidationFailedException fromValidated =
                Verify.expectCoded(DiwanContractsValidationFailedException.class,
                        DiwanContractsErrorCode.VALIDATION_FAILED, validator::validated);
        DiwanContractsValidationFailedException fromValidate =
                Verify.expectCoded(DiwanContractsValidationFailedException.class,
                        DiwanContractsErrorCode.VALIDATION_FAILED, validator::validate);
        ValidatorEquality.assertSame(describe(validator.errors()),
                describe(fromValidated.errors()), "the errors of validated() against errors()");
        ValidatorEquality.assertSame(describe(validator.errors()),
                describe(fromValidate.errors()), "the errors of validate() against errors()");
    }

    private static List<Object> describe(ValidationErrors errors) {
        List<Object> described = new ArrayList<>(errors.fields());
        for (ValidationError error : errors.all()) {
            described.add(error.field());
            described.add(error.message());
            described.add(error.rule().ruleName());
        }
        return described;
    }

    private static void listStaysList(Supplier<? extends Factory> factory) {
        Map<String, Object> tags = data(fresh(TAGS), list(fresh("a"), fresh("b"), fresh("c")));
        assertTags(passing(factory, tags, "tags.1"), list(fresh("b")), "one index");
        assertTags(passing(factory, tags, "tags.*"),
                list(fresh("a"), fresh("b"), fresh("c")), "a wildcard");
        assertTags(passing(factory, tags, "tags.2", "tags.0"),
                list(fresh("a"), fresh("c")), "two indexes in reverse order");
        Map<String, Object> people = data(fresh("people"), list(
                data(fresh("name"), fresh("n1"), fresh("age"), 1),
                data(fresh("name"), fresh("n2"), fresh("age"), 2)));
        Map<String, Object> kept = passing(factory, people, "people.*.name");
        ValidatorEquality.assertSame(
                data(fresh("people"), list(data(fresh("name"), fresh("n1")),
                        data(fresh("name"), fresh("n2")))),
                kept, "validated() with a rule on every list item");
        Verify.isTrue(kept.get(fresh("people")) instanceof List,
                "a list of maps came back as another type");
        Map<String, Object> map = data(fresh("m"), data(fresh("x"), 1, fresh("y"), 2));
        Map<String, Object> keptMap = passing(factory, map, "m.y");
        ValidatorEquality.assertSame(data(fresh("m"), data(fresh("y"), 2)), keptMap,
                "validated() with a map input");
        Verify.isTrue(keptMap.get(fresh("m")) instanceof Map, "a map came back as another type");
    }

    private static void assertTags(
            Map<String, Object> actual, List<Object> expected, String what) {
        Object kept = actual.get(fresh(TAGS));
        Verify.isTrue(kept instanceof List, "validated() with " + what + " did not keep a List");
        ValidatorEquality.assertSame(expected, kept, "the kept items of " + what);
    }
}

// --- about start ---
// desc: Tests the cast values a field-aware rule reads: one cast per list and path, what has and
//   hasCast tell apart, and where the errors and throws of a cast made on demand go.
// outline: CastValuesRunTest, Asking, AskingOnMissing, Casting, AskingEveryItem
// --- about end ---
package org.aristonis.diwan.contracts.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;
import org.junit.jupiter.api.Test;

class CastValuesRunTest {

    private final Factory factory = new ReferenceFactory();

    /** Field-aware rule that hands the view to the test. */
    private static final class Asking implements FieldAwareRule {

        private final Consumer<FieldValues> asker;

        Asking(Consumer<FieldValues> asker) {
            this.asker = asker;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            asker.accept(fields);
        }

        @Override
        public String ruleName() {
            return "asking";
        }
    }

    /** Implicit field-aware rule that asks for a path, and catches the throw, when missing. */
    private static final class AskingOnMissing implements FieldAwareRule {

        private final String path;

        AskingOnMissing(String path) {
            this.path = path;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            // The field is missing, so the validator never calls this.
        }

        @Override
        public void validateMissing(String attribute, FieldValues fields, Failures fail) {
            try {
                fields.getCast(path);
            } catch (IllegalStateException ignored) {
                // The run has to end although the rule carries on.
            }
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return "asking_on_missing";
        }
    }

    /** Type rule that casts with the given function and counts its calls. */
    private static final class Casting implements TypeRule<Object> {

        private final BiFunction<Object, Failures, Object> caster;
        private int calls;

        Casting(BiFunction<Object, Failures, Object> caster) {
            this.caster = caster;
        }

        @Override
        public Object cast(String attribute, Object value, Failures fail) {
            calls++;
            return caster.apply(value, fail);
        }

        @Override
        public String ruleName() {
            return "casting";
        }
    }

    /** Field-aware rule that is implicit, so it is also called for a field that is missing. */
    private static final class AskingEveryItem implements FieldAwareRule {

        private final Consumer<FieldValues> asker;

        AskingEveryItem(Consumer<FieldValues> asker) {
            this.asker = asker;
        }

        @Override
        public void validate(String attribute, Object value, FieldValues fields, Failures fail) {
            asker.accept(fields);
        }

        @Override
        public boolean implicit() {
            return true;
        }

        @Override
        public String ruleName() {
            return "asking_every_item";
        }
    }

    private static Map<String, Object> data(Object... pairs) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            data.put((String) pairs[i], pairs[i + 1]);
        }
        return data;
    }

    private static Map<String, List<ValidationRule>> rules(Object... pairs) {
        Map<String, List<ValidationRule>> rules = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            List<ValidationRule> list = new ArrayList<>();
            for (Object rule : (List<?>) pairs[i + 1]) {
                list.add((ValidationRule) rule);
            }
            rules.put((String) pairs[i], list);
        }
        return rules;
    }

    private static List<Object> read(FieldValues fields, String path) {
        return Arrays.asList(fields.has(path), fields.hasCast(path), fields.getCast(path));
    }

    private static List<String> fields(Validator validator) {
        List<String> fields = new ArrayList<>();
        for (ValidationError error : validator.errors().all()) {
            fields.add(error.field());
        }
        return fields;
    }

    private static Asking swallowing(String path) {
        return new Asking(fields -> {
            try {
                fields.getCast(path);
            } catch (RuntimeException | Error ignored) {
                // The run has to end although the rule carries on.
            }
        });
    }

    @Test
    void fieldAskedBeforeItsTurnIsCastOnce() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        SampleRules.Counting next = new SampleRules.Counting();
        Validator validator = factory.make(data("end", "30", "start", "25"), rules(
                "end", Arrays.asList(new Asking(fields -> {
                    seen.add(fields.getCast("start"));
                    seen.add(fields.getCast("start"));
                })),
                "start", Arrays.asList(type, next)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(25, 25), seen);
        assertEquals(1, type.calls());
        assertEquals(Collections.singletonList(25), next.values());
    }

    @Test
    void fieldAskedAfterItsTurnIsNotCastAgain() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("start", "25", "end", "30"), rules(
                "start", Arrays.asList(type),
                "end", Arrays.asList(new Asking(fields -> seen.add(fields.getCast("start"))))));

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.singletonList(25), seen);
        assertEquals(1, type.calls());
    }

    @Test
    void lastTypedListDecidesWhatIsRead() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Casting first = new Casting((value, fail) -> "first");
        Casting last = new Casting((value, fail) -> "last");
        Validator validator = factory.make(data("a", "x", "items", Arrays.asList("7")), rules(
                "a", Arrays.asList(new Asking(fields -> seen.add(fields.getCast("items.0")))),
                "items.*", Arrays.asList(first),
                "items.0", Arrays.asList(last)));

        // Act
        Map<String, Object> result = validator.validated();

        // Assert
        assertEquals(Collections.singletonList("last"), seen);
        assertEquals(1, first.calls);
        assertEquals(1, last.calls);
        assertEquals(Collections.singletonList("last"), result.get("items"));
    }

    @Test
    void typeRuleSharedByTwoListsCastsEachPathOnce() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("x", "0", "a", "1", "b", "2"), rules(
                "x", Arrays.asList(new Asking(fields -> {
                    seen.add(fields.getCast("b"));
                    seen.add(fields.getCast("a"));
                })),
                "a", Arrays.asList(type),
                "b", Arrays.asList(type)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(2, 1), seen);
        assertEquals(2, type.calls());
    }

    @Test
    void missingAndFailedFieldsHaveNoValue() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType failing = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("a", "x", "bad", "abc"), rules(
                "a", Arrays.asList(new Asking(fields -> {
                    seen.add(read(fields, "missing"));
                    seen.add(read(fields, "bad"));
                })),
                "bad", Arrays.asList(failing)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(
                Arrays.asList(false, false, null), Arrays.asList(true, false, null)), seen);
        assertEquals(1, failing.calls());
    }

    @Test
    void allowedNullIsNotCastAndAnUntypedPathGivesItsInput() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("a", "x", "n", null, "u", "7"), rules(
                "a", Arrays.asList(new Asking(fields -> {
                    seen.add(read(fields, "n"));
                    seen.add(read(fields, "u"));
                })),
                "n", Arrays.asList(new SampleRules.Nullable(), type)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(
                Arrays.asList(true, true, null), Arrays.asList(true, true, "7")), seen);
        assertEquals(0, type.calls());
    }

    @Test
    void pathsFollowTheFactoryGrammar() {
        // Arrange
        List<Boolean> seen = new ArrayList<>();
        Map<String, Object> input = data(
                "tags", Arrays.asList("x", "y"),
                "map", data("01", "z", "*", "s"));
        Validator validator = factory.make(input, rules("tags", Arrays.asList(
                new Asking(fields -> {
                    for (String path : Arrays.asList("tags.1", "map.01", "tags.01")) {
                        seen.add(fields.hasCast(path));
                    }
                }))));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(true, true, false), seen);
    }

    @Test
    void starPathReadsTheCastValueOfTheSameItem() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Validator validator = factory.make(
                data("items", Arrays.asList(
                        data("end", "1", "start", "9"), data("end", "2", "start", "8"))),
                rules(
                        "items.*.end", Arrays.asList(new Asking(
                                fields -> seen.add(fields.getCast("items.*.start")))),
                        "items.*.start", Arrays.asList(new SampleRules.IntegerType(false))));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(9, 8), seen);
    }

    @Test
    void castOfAnItemIsReadByItsRealKey() {
        // Arrange
        Map<Object, Object> items = new LinkedHashMap<>();
        items.put("a.b", data("n", "1"));
        items.put(2, data("n", "2"));
        items.put(null, data("n", "3"));
        items.put("", data("n", "4"));
        List<Object> seen = new ArrayList<>();
        AskingEveryItem asking = new AskingEveryItem(fields -> {
            seen.add(fields.get("items.*.n"));
            seen.add(fields.getCast("items.*.n"));
        });

        // Act
        factory.make(data("items", items), rules(
                "items.*.code", Arrays.asList(asking),
                "items.*.n", Arrays.asList(new SampleRules.IntegerType(false)))).fails();

        // Assert
        assertEquals(Arrays.asList("1", 1, "2", 2, "3", 3, "4", 4), seen);
    }

    @Test
    void implicitRuleAskingItsOwnFieldCastsItOnce() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        SampleRules.Counting next = new SampleRules.Counting();
        AskingEveryItem asking =
                new AskingEveryItem(fields -> seen.add(fields.getCast(fields.ruleKey())));
        Validator validator = factory.make(data("items", Arrays.asList("7")), rules(
                "items.*", Arrays.asList(asking, type, next)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.singletonList(7), seen);
        assertEquals(1, type.calls());
        assertEquals(Collections.singletonList(7), next.values());
    }

    @Test
    void pathsOfOneListAskingEachOtherCastEachOnce() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(data("items", Arrays.asList("1", "2")), rules(
                "items.*", Arrays.asList(type, new Asking(fields -> {
                    seen.add(fields.getCast("items.0"));
                    seen.add(fields.getCast("items.1"));
                }))));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList(1, 2, 1, 2), seen);
        assertEquals(2, type.calls());
    }

    @Test
    void castPathIsLookedUpInTheInputAndNotInTheCastOfAParent() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Casting type = new Casting((value, fail) -> data("b", 9));
        Validator validator = factory.make(data("c", "x", "a", data("b", "1")), rules(
                "c", Arrays.asList(new Asking(fields -> {
                    seen.add(fields.getCast("a.b"));
                    seen.add(fields.getCast("a"));
                })),
                "a", Arrays.asList(type)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Arrays.asList("1", data("b", 9)), seen);
    }

    @Test
    void textKeyOfAMapItemNamesTheListPositionOfAnotherPath() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Validator validator = factory.make(
                data("items", data("0", "x"), "prices", Arrays.asList("5")),
                rules(
                        "items.*", Arrays.asList(new Asking(
                                fields -> seen.add(fields.getCast("prices.*")))),
                        "prices.*", Arrays.asList(type)));

        // Act
        validator.fails();

        // Assert
        assertEquals(Collections.singletonList(5), seen);
        assertEquals(1, type.calls());
    }

    @Test
    void integerKeyOfAMapItemNamesNoListPosition() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        Map<Object, Object> items = new LinkedHashMap<>();
        items.put(1, "x");

        // Act
        factory.make(
                data("items", items, "prices", Arrays.asList("5", "6")),
                rules(
                        "items.*", Arrays.asList(new Asking(fields -> {
                            seen.addAll(read(fields, "prices.*"));
                            seen.add(fields.get("prices.*"));
                            seen.add(type.calls());
                        })),
                        "prices.*", Arrays.asList(type))).fails();

        // Assert
        assertEquals(Arrays.asList(false, false, null, null, 0), seen);
    }

    @Test
    void castThrowUnderAStarEndsTheRunAlthoughTheRuleCatchesIt() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        // Only the cast on demand throws, so only a kept throw can end the run.
        boolean[] isThrown = new boolean[1];
        Casting type = new Casting((value, fail) -> {
            if (!isThrown[0]) {
                isThrown[0] = true;
                throw boom;
            }
            return value;
        });
        Validator validator = factory.make(
                data("items", Arrays.asList(data("a", "x", "b", "y"))),
                rules(
                        "items.*.a", Arrays.asList(swallowing("items.*.b")),
                        "items.*.b", Arrays.asList(type)));

        // Act
        IllegalStateException thrown =
                assertThrows(IllegalStateException.class, validator::fails);

        // Assert
        assertSame(boom, thrown);
    }

    @Test
    void returnedMapsAndListsAreReadOnly() {
        // Arrange
        List<Object> seen = new ArrayList<>();
        Casting type = new Casting((value, fail) ->
                data("list", new ArrayList<>(Arrays.asList("x"))));
        Validator validator = factory.make(data("a", "x", "m", "y"), rules(
                "a", Arrays.asList(new Asking(fields -> seen.add(fields.getCast("m")))),
                "m", Arrays.asList(type)));

        // Act
        validator.fails();

        // Assert
        Map<?, ?> map = (Map<?, ?>) seen.get(0);
        List<?> list = (List<?>) map.get("list");
        assertThrows(UnsupportedOperationException.class, map::clear);
        assertThrows(UnsupportedOperationException.class, list::clear);
    }

    @Test
    void errorsOfACastOnDemandAreRecordedAtTheFieldTurn() {
        // Arrange
        SampleRules.IntegerType type = new SampleRules.IntegerType(false);
        SampleRules.Counting besideAsking = new SampleRules.Counting();
        Validator validator = factory.make(data("a", "x", "c", "y", "d", "abc"), rules(
                "a", Arrays.asList(new SampleRules.Bail(),
                        new Asking(fields -> fields.getCast("d")), besideAsking),
                "c", Arrays.asList(new SampleRules.Failing("fails", "The c field is not valid.")),
                "d", Arrays.asList(type)));

        // Act
        List<String> fields = fields(validator);

        // Assert
        assertEquals(Arrays.asList("c", "d"), fields);
        assertEquals(1, besideAsking.calls());
        assertEquals(1, type.calls());
    }

    @Test
    void errorsOfACastOnDemandAreDroppedWhenTheRunStopsFirst() {
        // Arrange
        Validator validator = factory.make(data("a", "x", "b", "abc"), rules(
                "a", Arrays.asList(new Asking(fields -> fields.getCast("b")),
                        new SampleRules.Failing("fails", "The a field is not valid.")),
                "b", Arrays.asList(new SampleRules.IntegerType(false))));

        // Act
        List<String> fields = fields(validator.stopOnFirstFailure());

        // Assert
        assertEquals(Collections.singletonList("a"), fields);
    }

    @Test
    void castThrowEndsTheRunAlthoughTheRuleCatchesItAndThrowsAnother() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Casting type = new Casting((value, fail) -> {
            throw boom;
        });
        Casting untouched = new Casting((value, fail) -> value);
        SampleRules.Counting next = new SampleRules.Counting();
        SampleRules.Counting after = new SampleRules.Counting();
        Asking asking = new Asking(fields -> {
            for (String path : Arrays.asList("b", "b", "c")) {
                try {
                    fields.getCast(path);
                } catch (IllegalStateException ignored) {
                    // Asking again must not cast again.
                }
            }
            throw new IllegalArgumentException("other");
        });
        Validator validator = factory.make(data("a", "x", "b", "y", "c", "z"), rules(
                "a", Arrays.asList(asking, next),
                "b", Arrays.asList(type),
                "c", Arrays.asList(untouched)));
        validator.after(after);

        // Act
        IllegalStateException first =
                assertThrows(IllegalStateException.class, validator::fails);
        IllegalStateException later =
                assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, first);
        assertSame(boom, later);
        assertEquals(1, type.calls);
        assertEquals(0, untouched.calls);
        assertEquals(0, next.calls());
        assertEquals(0, after.calls());
    }

    @Test
    void castThrowCaughtInValidateMissingStillEndsTheRun() {
        // Arrange
        IllegalStateException boom = new IllegalStateException("boom");
        Casting type = new Casting((value, fail) -> {
            throw boom;
        });
        SampleRules.Counting after = new SampleRules.Counting();
        Validator validator = factory.make(data("b", "y"), rules(
                "missing", Arrays.asList(new AskingOnMissing("b")),
                "b", Arrays.asList(type)));
        validator.after(after);

        // Act
        IllegalStateException first =
                assertThrows(IllegalStateException.class, validator::fails);
        IllegalStateException later =
                assertThrows(IllegalStateException.class, validator::errors);

        // Assert
        assertSame(boom, first);
        assertSame(boom, later);
        assertEquals(1, type.calls);
        assertEquals(0, after.calls());
    }

    @Test
    void virtualMachineErrorOfACastOnDemandEndsTheRun() {
        // Arrange
        StackOverflowError fatal = new StackOverflowError("deep");
        SampleRules.Counting next = new SampleRules.Counting();
        Validator validator = factory.make(data("a", "x", "b", "y"), rules(
                "a", Arrays.asList(swallowing("b"), next),
                "b", Arrays.asList(new Casting((value, fail) -> {
                    throw fatal;
                }))));

        // Act
        StackOverflowError thrown = assertThrows(StackOverflowError.class, validator::fails);

        // Assert
        assertSame(fatal, thrown);
        assertEquals(0, next.calls());
    }

    @Test
    void virtualMachineErrorThrownAfterACastThrowPassesThrough() {
        // Arrange
        StackOverflowError fatal = new StackOverflowError("deep");
        Asking asking = new Asking(fields -> {
            try {
                fields.getCast("b");
            } catch (IllegalStateException ignored) {
                // The rule then fails in a way no run may store.
            }
            throw fatal;
        });
        Validator validator = factory.make(data("a", "x", "b", "y"), rules(
                "a", Arrays.asList(asking),
                "b", Arrays.asList(new Casting((value, fail) -> {
                    throw new IllegalStateException("boom");
                }))));

        // Act
        StackOverflowError thrown = assertThrows(StackOverflowError.class, validator::fails);

        // Assert
        assertSame(fatal, thrown);
    }

    @Test
    void nullMessageThrowsAtTheFailCallOfACastOnDemand() {
        // Arrange
        Casting type = new Casting((value, fail) -> {
            fail.fail(null);
            return "unreached";
        });
        Validator validator = factory.make(data("a", "x", "b", "y"), rules(
                "a", Arrays.asList(swallowing("b")),
                "b", Arrays.asList(type)));

        // Act and Assert
        assertThrows(NullPointerException.class, validator::fails);
        assertEquals(1, type.calls);
    }

    @Test
    void emptyMessageThrowsAtTheFailCallOfACastOnDemand() {
        // Arrange
        Casting type = new Casting((value, fail) -> {
            fail.fail("");
            return "unreached";
        });
        Validator validator = factory.make(data("a", "x", "b", "y"), rules(
                "a", Arrays.asList(swallowing("b")),
                "b", Arrays.asList(type)));

        // Act and Assert
        assertThrows(DiwanContractsMessageEmptyException.class, validator::fails);
        assertEquals(1, type.calls);
    }
}

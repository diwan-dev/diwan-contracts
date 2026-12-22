// --- about start ---
// desc: Rule-key paths of a validator: star expansion, the run path by path, and which list
//   indexes name an item.
// outline: ValidatorPathChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.support.MessageBag;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ValidatorEquality;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of the rule-key grammar of a validator: a star in a rule key runs the rule once for
 * each item of a list or each value of a map, under the concrete path of that item, and a list
 * finishes the rules of one path before it starts the next one. A list index in a rule key names
 * an item only when it is ASCII digits without a leading zero, so {@code tags.01},
 * {@code tags.+1} and an Arabic-Indic digit name no item and the field counts as missing.
 *
 * <p>Check names have the shape {@code validator.wildcard.<rule>} or {@code validator.path.<rule>}
 * and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorPathChecks {

    private static final String LIST_FIELD = "tags";
    private static final String MAP_FIELD = "m";
    private static final String FAILING_NAME = "kit_fail";
    private static final String FAIL_TEXT = "the kit rule failed";
    private static final int LONG_LIST_SIZE = 12;
    private static final int PATH_LIST_SIZE = 11;
    private static final String SHORT_LIST_INDEX = "10";
    private static final String[] PLAIN_INDEXES = {"0", "1", "10"};
    private static final String[] NO_ITEM_INDEXES = {"01", "+1", "\u0661", "99999999999",
        "1\n", "0\n", " 1", "-1"};
    private static final String[] NUMERIC_MAP_KEYS = {"01", "2", "10"};
    private static final String[] REGEX_MAP_KEYS = {"a+b", "x(1)", "$1", "a\\b"};

    private ValidatorPathChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.wildcard.concretePathPerItem",
                () -> concretePathPerItem(factory)));
        checks.add(new ContractCheck("validator.wildcard.emptyListRunsNothing",
                () -> emptyListRunsNothing(factory)));
        checks.add(new ContractCheck("validator.wildcard.mapValuesAndListOrder",
                () -> mapValuesAndListOrder(factory)));
        checks.add(new ContractCheck("validator.wildcard.nonContainerItemIsMissing",
                () -> nonContainerItemIsMissing(factory)));
        checks.add(new ContractCheck("validator.wildcard.twoStarsCrossProduct",
                () -> twoStarsCrossProduct(factory)));
        checks.add(new ContractCheck("validator.wildcard.pathByPath",
                () -> pathByPath(factory)));
        checks.add(new ContractCheck("validator.path.indexPlainDigitsOnly",
                () -> indexPlainDigitsOnly(factory)));
        return checks;
    }

    private static void pathByPath(Supplier<? extends Factory> factory) {
        List<String> log = new ArrayList<>();
        Validator validator = make(factory, pathsInput(),
                rules(fresh(LIST_FIELD + ".*"), new ValidatorStopRules.Logging("kit_first", log),
                        new ValidatorStopRules.Logging("kit_second", log)));
        validator.fails();
        ValidatorEquality.assertSame(list("kit_first:tags.0", "kit_second:tags.0",
                        "kit_first:tags.1", "kit_second:tags.1"), log,
                "the calls of two rules over two paths");

        List<String> castLog = new ArrayList<>();
        Validator typed = make(factory, pathsInput(),
                rules(fresh(LIST_FIELD + ".*"), new ValidatorRules.Casting(castLog),
                        new ValidatorRules.Counting(false, castLog)));
        typed.fails();
        ValidatorEquality.assertSame(list("kit_cast:tags.0", "kit_count:tags.0",
                        "kit_cast:tags.1", "kit_count:tags.1"), castLog,
                "the calls of a type rule and a rule over two paths");
    }

    private static Map<String, Object> pathsInput() {
        return data(fresh(LIST_FIELD), list(fresh("1"), fresh("2")));
    }

    private static void indexPlainDigitsOnly(Supplier<? extends Factory> factory) {
        checkPlainIndexesRun(factory);
        checkShortListHasNoItem(factory);
        checkNoItemIndexes(factory);
    }

    private static void checkPlainIndexesRun(Supplier<? extends Factory> factory) {
        List<Object> fieldRules = new ArrayList<>();
        List<ValidatorRules.Counting> counters = new ArrayList<>();
        for (String index : PLAIN_INDEXES) {
            ValidatorRules.Counting counter = new ValidatorRules.Counting();
            fieldRules.add(fresh(tagAt(index)));
            fieldRules.add(counter);
            counters.add(counter);
        }
        Validator validator = make(factory, tagsInput(PATH_LIST_SIZE), rules(fieldRules.toArray()));
        validator.fails();
        for (int i = 0; i < PLAIN_INDEXES.length; i++) {
            expectCalls("the rule on " + tagAt(PLAIN_INDEXES[i]), counters.get(i), 1);
        }
    }

    private static void checkShortListHasNoItem(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting counter = new ValidatorRules.Counting();
        Validator validator = make(factory, tagsInput(2),
                rules(fresh(tagAt(SHORT_LIST_INDEX)), counter));
        validator.fails();
        expectCalls("the rule on tags.10 over a two item list", counter, 0);
    }

    private static void checkNoItemIndexes(Supplier<? extends Factory> factory) {
        List<Object> fieldRules = new ArrayList<>();
        List<ValidatorRules.Counting> plain = new ArrayList<>();
        List<ValidatorRules.Counting> implicit = new ArrayList<>();
        for (String index : NO_ITEM_INDEXES) {
            ValidatorRules.Counting plainRule = new ValidatorRules.Counting();
            ValidatorRules.Counting implicitRule = new ValidatorRules.Counting(true, null);
            fieldRules.add(fresh(tagAt(index)));
            fieldRules.add(plainRule);
            fieldRules.add(implicitRule);
            plain.add(plainRule);
            implicit.add(implicitRule);
        }
        Validator validator = make(factory, tagsInput(PATH_LIST_SIZE), rules(fieldRules.toArray()));
        validator.fails();
        for (int i = 0; i < NO_ITEM_INDEXES.length; i++) {
            String attribute = tagAt(NO_ITEM_INDEXES[i]);
            expectCalls("the rule on " + attribute, plain.get(i), 0);
            ValidatorEquality.assertSame(list(attribute), implicit.get(i).attributes(),
                    "the attributes of the implicit rule on " + attribute);
            ValidatorEquality.assertSame(list((Object) null), implicit.get(i).values(),
                    "the values of the implicit rule on " + attribute);
        }
    }

    private static Map<String, Object> tagsInput(int size) {
        List<Object> items = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            items.add(fresh("item" + i));
        }
        return data(fresh(LIST_FIELD), items);
    }

    private static String tagAt(String index) {
        return LIST_FIELD + "." + index;
    }

    private static void concretePathPerItem(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting onList = new ValidatorRules.Counting();
        ValidatorRules.Counting onMap = new ValidatorRules.Counting();
        Map<String, Object> input = data(fresh(LIST_FIELD), list(fresh("a"), fresh("b")),
                fresh(MAP_FIELD), data(fresh("k1"), 1, fresh("k2"), 2));
        Validator validator = make(factory, input, rules(fresh(LIST_FIELD + ".*"), onList,
                fresh(MAP_FIELD + ".*"), onMap));
        validator.fails();
        ValidatorEquality.assertSame(list("tags.0", "tags.1"), onList.attributes(),
                "the attributes of the rule on tags.*");
        ValidatorEquality.assertSame(list("m.k1", "m.k2"), onMap.attributes(),
                "the attributes of the rule on m.*");
        checkMapKeysByConcretePath(factory, REGEX_MAP_KEYS);
    }

    private static void checkMapKeysByConcretePath(Supplier<? extends Factory> factory,
            String[] keys) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<Object> fieldRules = new ArrayList<>();
        List<ValidatorRules.Counting> concrete = new ArrayList<>();
        List<Object> expectedValues = new ArrayList<>();
        List<Object> expectedPaths = new ArrayList<>();
        ValidatorRules.Counting star = new ValidatorRules.Counting();
        for (String key : keys) {
            String value = fresh("value-of-" + key);
            values.put(fresh(key), value);
            expectedValues.add(value);
            expectedPaths.add(MAP_FIELD + "." + key);
            ValidatorRules.Counting counter = new ValidatorRules.Counting();
            fieldRules.add(fresh(MAP_FIELD + "." + key));
            fieldRules.add(counter);
            concrete.add(counter);
        }
        fieldRules.add(fresh(MAP_FIELD + ".*"));
        fieldRules.add(star);
        Validator validator = make(factory, data(fresh(MAP_FIELD), values),
                rules(fieldRules.toArray()));
        validator.fails();
        ValidatorEquality.assertSame(expectedPaths, new ArrayList<Object>(star.attributes()),
                "the attributes of the rule on m.*");
        ValidatorEquality.assertSame(expectedValues, star.values(),
                "the values of the rule on m.*");
        for (int i = 0; i < keys.length; i++) {
            String path = MAP_FIELD + "." + keys[i];
            ValidatorEquality.assertSame(list(path), concrete.get(i).attributes(),
                    "the attributes of the rule on " + path);
            ValidatorEquality.assertSame(list(expectedValues.get(i)), concrete.get(i).values(),
                    "the values of the rule on " + path);
        }
    }

    private static void emptyListRunsNothing(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting plain = new ValidatorRules.Counting();
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        ValidatorRules.Counting nested = new ValidatorRules.Counting();
        ValidatorRules.Counting nestedImplicit = new ValidatorRules.Counting(true, null);
        ValidatorRules.Counting control = new ValidatorRules.Counting();
        Map<String, Object> input = data(fresh(LIST_FIELD), list(), fresh("a"), list(),
                fresh("b"), list(fresh("item")));
        Validator validator = make(factory, input, rules(fresh(LIST_FIELD + ".*"), plain, implicit,
                fresh("a.*.x"), nested, nestedImplicit, fresh("b.*"), control));
        validator.fails();
        expectCalls("the rule on b.* over a list of one item", control, 1);
        expectCalls("the rule on tags.* over an empty list", plain, 0);
        expectCalls("the implicit rule on tags.* over an empty list", implicit, 0);
        expectCalls("the rule on a.*.x over an empty list", nested, 0);
        expectCalls("the implicit rule on a.*.x over an empty list", nestedImplicit, 0);
    }

    private static void mapValuesAndListOrder(Supplier<? extends Factory> factory) {
        List<Object> items = new ArrayList<>();
        List<Object> expectedListPaths = new ArrayList<>();
        for (int i = 0; i < LONG_LIST_SIZE; i++) {
            items.add(fresh("item" + i));
            expectedListPaths.add(LIST_FIELD + "." + i);
        }
        Map<String, Object> mapValues = data(fresh("10"), fresh("x"), fresh("2"), fresh("y"),
                fresh("01"), fresh("z"));
        Validator listRun = make(factory, data(fresh(LIST_FIELD), items),
                rules(fresh(LIST_FIELD + ".*"), new ValidatorRules.Failing(FAILING_NAME,
                        FAIL_TEXT)));
        expectOrder("the list", listRun, expectedListPaths);
        for (int i = 0; i < LONG_LIST_SIZE; i++) {
            ValidationError error = listRun.errors().field(LIST_FIELD + "." + i).first()
                    .orElse(null);
            Verify.isTrue(error != null && items.get(i).equals(error.input()),
                    "the error of tags." + i + " does not carry its list item as its input");
        }
        Validator mapRun = make(factory, data(fresh(MAP_FIELD), mapValues),
                rules(fresh(MAP_FIELD + ".*"), new ValidatorRules.Failing(FAILING_NAME,
                        FAIL_TEXT)));
        expectOrder("the map", mapRun, list("m.10", "m.2", "m.01"));
        checkMapKeysByConcretePath(factory, NUMERIC_MAP_KEYS);
    }

    private static void nonContainerItemIsMissing(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting plain = new ValidatorRules.Counting();
        ValidatorRules.Counting implicit = new ValidatorRules.Counting(true, null);
        ValidatorRules.Counting scalarPlain = new ValidatorRules.Counting();
        ValidatorRules.Counting scalarImplicit = new ValidatorRules.Counting(true, null);
        Map<String, Object> input = data(fresh("items"),
                list(1, null, data(fresh("x"), 5), fresh("s")), fresh("p"), fresh("scalar"));
        Validator validator = make(factory, input, rules(fresh("items.*.x"), plain, implicit,
                fresh("p.*.x"), scalarPlain, scalarImplicit));
        Throwable thrown = Verify.thrownBy(validator::fails);
        Verify.isTrue(thrown == null, "the run threw "
                + (thrown == null ? "nothing" : thrown.getClass().getName())
                + " over items that are not containers");
        ValidatorEquality.assertSame(list("items.2.x"), plain.attributes(),
                "the attributes of the rule on items.*.x");
        ValidatorEquality.assertSame(list("items.0.x", "items.1.x", "items.2.x", "items.3.x"),
                implicit.attributes(), "the attributes of the implicit rule on items.*.x");
        List<Object> values = implicit.values();
        for (int at : new int[] {0, 1, 3}) {
            Verify.isTrue(values.get(at) == null,
                    "the implicit rule on items.*.x did not see a missing input for items." + at
                            + ".x");
        }
        ValidatorEquality.assertSame(list(), scalarPlain.attributes(),
                "the attributes of the rule on p.*.x");
        ValidatorEquality.assertSame(list(), scalarImplicit.attributes(),
                "the attributes of the implicit rule on p.*.x");
    }

    private static void twoStarsCrossProduct(Supplier<? extends Factory> factory) {
        ValidatorRules.Counting rule = new ValidatorRules.Counting();
        Map<String, Object> input = data(fresh("people"), list(
                data(fresh("cars"), list(fresh("a"), fresh("b"))),
                data(fresh("cars"), list()),
                data(fresh("cars"), list(fresh("c")))));
        Validator validator = make(factory, input, rules(fresh("people.*.cars.*"), rule));
        validator.fails();
        ValidatorEquality.assertSame(
                list("people.0.cars.0", "people.0.cars.1", "people.2.cars.0"), rule.attributes(),
                "the attributes of the rule on people.*.cars.*");
    }

    private static void expectCalls(String what, ValidatorRules.Counting rule, int expected) {
        Verify.isTrue(rule.calls() == expected,
                what + " ran " + rule.calls() + " times, expected " + expected);
    }

    private static void expectOrder(String what, Validator validator, List<Object> paths) {
        ValidatorEquality.assertSame(paths, new ArrayList<Object>(validator.errors().fields()),
                "the fields of errors() for " + what);
        ValidatorEquality.assertSame(paths, new ArrayList<Object>(validator.failed().keySet()),
                "the keys of failed() for " + what);
        MessageBag bag = validator.getMessageBag();
        ValidatorEquality.assertSame(paths, new ArrayList<Object>(bag.keys()),
                "the keys of the message bag for " + what);
    }
}

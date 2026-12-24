// --- about start ---
// desc: The checks of which paths name a cast value: the path grammar, and the item each star
//   stands for.
// outline: ValidatorCastPathChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import static org.aristonis.diwan.contracts.testing.validation.ValidatorCastRules.expectRead;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.keyed;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorStopRules.expectCalls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The checks of which field a path of {@code hasCast} and {@code getCast} names: list indexes and
 * map keys of every form, and under a star the item of the current call, whatever its key.
 *
 * <p>Check names have the shape {@code validator.casts.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorCastPathChecks {

    private static final String ASKER = "asker";
    private static final String PLAIN_INPUT = "plain";
    private static final String ITEMS_FIELD = "items";
    private static final String END_PATH = "items.*.end";
    private static final String START_PATH = "items.*.start";

    private ValidatorCastPathChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.casts.pathGrammar",
                () -> pathGrammar(factory)));
        checks.add(new ContractCheck("validator.casts.starReadsTheSameItem",
                () -> starReadsTheSameItem(factory)));
        return checks;
    }

    private static void starReadsTheSameItem(Supplier<? extends Factory> factory) {
        castOfTheSameItem(factory);
        dottedAndEmptyKeys(factory);
        listAskedByTextKey(factory);
    }

    private static void castOfTheSameItem(Supplier<? extends Factory> factory) {
        ValidatorCastRules.BothKinds reading = new ValidatorCastRules.BothKinds(START_PATH);
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        make(factory,
                data(fresh(ITEMS_FIELD), list(data("start", "9"), data("start", "19"))),
                rules(END_PATH, reading, START_PATH, cast)).fails();
        expectFound(reading, "a sibling under a star, asked before its turn",
                true, "9", true, 9, true, "19", true, 19);
        expectCalls("the type rule of the items asked before their turn", cast.calls(), 2);
    }

    // The key "a.b" has a nested twin a -> b, which a path filled by text would read.
    private static void dottedAndEmptyKeys(Supplier<? extends Factory> factory) {
        ValidatorCastRules.BothKinds dotted = new ValidatorCastRules.BothKinds(START_PATH);
        make(factory,
                data(fresh(ITEMS_FIELD), data("a.b", data("start", "own"),
                        "a", data("b", data("start", "twin")))),
                rules(END_PATH, dotted)).fails();
        expectFound(dotted, "an item key with a dot beside a nested twin",
                true, "own", true, "own", false, null, false, null);
        ValidatorCastRules.BothKinds empty = new ValidatorCastRules.BothKinds(START_PATH);
        make(factory, data(fresh(ITEMS_FIELD), data("", data("start", "blank"))),
                rules(END_PATH, empty)).fails();
        expectFound(empty, "an empty item key", true, "blank", true, "blank");
        oneItemUnder(factory, Integer.valueOf(1), "an Integer item key");
        oneItemUnder(factory, null, "a null item key");
    }

    private static void oneItemUnder(
            Supplier<? extends Factory> factory, Object key, String what) {
        ValidatorCastRules.BothKinds reading = new ValidatorCastRules.BothKinds(START_PATH);
        make(factory, data(fresh(ITEMS_FIELD), keyed(key, data("start", "own"))),
                rules(END_PATH, reading)).fails();
        expectFound(reading, what, true, "own", true, "own");
    }

    // The rule key walks a map with the key "0" and the asked path walks a list.
    private static void listAskedByTextKey(Supplier<? extends Factory> factory) {
        ValidatorCastRules.BothKinds reading = new ValidatorCastRules.BothKinds("prices.*");
        ValidatorRules.Casting cast = new ValidatorRules.Casting();
        make(factory,
                data(fresh(ITEMS_FIELD), data(fresh("0"), fresh("x")),
                        fresh("prices"), list(fresh("25"))),
                rules(fresh("items.*"), reading, fresh("prices.*"), cast)).fails();
        expectFound(reading, "a list item asked under the map key \"0\"", true, "25", true, 25);
        expectCalls("the type rule of an item asked before its turn", cast.calls(), 1);
    }

    private static void expectFound(
            ValidatorCastRules.BothKinds rule, String what, Object... answers) {
        Verify.isTrue(Arrays.asList(answers).equals(rule.found()),
                what + ": the view did not read the item of the current call");
    }

    private static void pathGrammar(Supplier<? extends Factory> factory) {
        Object[][] cases = {
            {"a list index", "tags.1", true, "second"},
            {"a signed index", "tags.+1", false, null},
            {"a negative zero index", "tags.-0", false, null},
            {"a zero-padded index", "tags.01", false, null},
            {"a non-ASCII digit index", "tags.\u0661", false, null},
            {"a map key of one digit", "map.1", true, "one"},
            {"a zero-padded map key", "map.01", true, "zero-one"},
            {"a typed key with a plus sign", "a+b", true, 7},
            {"an untyped key beside it", "aab", true, "8"},
            {"a key with brackets", "x(1)", true, "ex"},
            {"a key with a dollar sign", "$1", true, "dollar"},
            {"a key with a backslash", "a\\b", true, "slash"},
            {"a plus sign under a wildcard", "m.a+b", true, 1},
            {"a plain key under a wildcard", "m.aab", true, 2},
            {"brackets under a wildcard", "m.x(1)", true, 3},
            {"a dollar sign under a wildcard", "m.$1", true, 4},
            {"a backslash under a wildcard", "m.a\\b", true, 5},
        };
        List<ValidatorStopRules.Asking> askers = new ArrayList<>();
        List<Object> fieldRules = list(fresh(ASKER));
        for (Object[] one : cases) {
            ValidatorStopRules.Asking asking = asking((String) one[1]);
            askers.add(asking);
            fieldRules.add(asking);
        }
        fieldRules.addAll(list(fresh("a+b"), new ValidatorRules.Casting(),
                fresh("m.*"), new ValidatorRules.Casting()));
        Validator validator = make(factory, grammarData(), rules(fieldRules.toArray()));
        Verify.isTrue(!validator.fails(), "a run that asks for paths of every form failed");
        for (int i = 0; i < cases.length; i++) {
            expectRead((String) cases[i][0], askers.get(i), cases[i][2], cases[i][3]);
        }
    }

    private static Map<String, Object> grammarData() {
        return data(fresh(ASKER), fresh(PLAIN_INPUT),
                fresh("tags"), list("first", "second"),
                fresh("map"), data(fresh("1"), "one", fresh("01"), "zero-one"),
                fresh("a+b"), fresh("7"),
                fresh("aab"), fresh("8"),
                fresh("x(1)"), "ex",
                fresh("$1"), "dollar",
                fresh("a\\b"), "slash",
                fresh("m"), data(fresh("a+b"), "1", fresh("aab"), "2", fresh("x(1)"), "3",
                        fresh("$1"), "4", fresh("a\\b"), "5"));
    }

    private static ValidatorStopRules.Asking asking(String path) {
        return new ValidatorStopRules.Asking(fresh(path));
    }
}

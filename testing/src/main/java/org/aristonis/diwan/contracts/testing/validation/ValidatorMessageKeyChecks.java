// --- about start ---
// desc: The checks of the message key, the parameters and the rule key an error carries.
// outline: ValidatorMessageKeyChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.data;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.fresh;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.list;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.make;
import static org.aristonis.diwan.contracts.testing.validation.ValidatorKit.rules;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.ReadOnlyProbe;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.testing.validation.ValidatorRules.Reporting;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.Failures;
import org.aristonis.diwan.contracts.validation.ValidationError;
import org.aristonis.diwan.contracts.validation.ValidationErrors;
import org.aristonis.diwan.contracts.validation.Validator;
import org.aristonis.diwan.contracts.validation.exception.DiwanContractsValidationFailedException;

/**
 * The checks of the message key, the parameters and the rule key of an error: what a rule gives
 * arrives, the parameters are a read-only copy in the rule's order, and the rule key is the key as
 * written only under the rule's own path.
 *
 * <p>Check names have the shape {@code validator.report.<rule>} and never change once shipped.
 * Every check builds its own validator from the factory, so no check depends on another. An error
 * is picked from {@code errors().all()} by its field, so no check depends on a lookup by name.
 *
 * <p>Thread safety: not thread-safe; the class holds no state and every check keeps its data in
 * local variables.
 */
final class ValidatorMessageKeyChecks {

    private static final String FIELD = "name";
    private static final String OTHER_FIELD = "x";
    private static final String FIRST = "first";
    private static final String SECOND = "second";
    private static final String THIRD = "third";
    private static final String LIST_FIELD = "tags";
    private static final String STAR_KEY = "tags.*";
    private static final String SECOND_ITEM = "tags.1";
    private static final String CHILD_PATH = "tags.0.label";
    private static final String KEY = "kit.keyed";
    private static final String TEXT = "the kit rule reported a keyed failure";
    private static final String ZETA = "zeta";
    private static final String ALPHA = "alpha";
    private static final String MID = "mid";

    private ValidatorMessageKeyChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory supplier; each check builds its own validator
     *     from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends Factory> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck("validator.report.messageKeyAndParametersArrive",
                () -> messageKeyAndParametersArrive(factory)));
        checks.add(new ContractCheck("validator.report.plainFailHasNoMessageKey",
                () -> plainFailHasNoMessageKey(factory)));
        checks.add(new ContractCheck("validator.report.parametersAreCopied",
                () -> parametersAreCopied(factory)));
        checks.add(new ContractCheck("validator.report.parametersAreReadOnly",
                () -> parametersAreReadOnly(factory)));
        checks.add(new ContractCheck("validator.report.parametersKeepOrder",
                () -> parametersKeepOrder(factory)));
        checks.add(new ContractCheck("validator.report.ruleKeyIsTheWrittenKey",
                () -> ruleKeyIsTheWrittenKey(factory)));
        checks.add(new ContractCheck("validator.report.ruleKeyOfAnotherFieldIsThatField",
                () -> ruleKeyOfAnotherFieldIsThatField(factory)));
        checks.add(new ContractCheck("validator.report.afterRuleKeyIsTheField",
                () -> afterRuleKeyIsTheField(factory)));
        checks.add(new ContractCheck("validator.report.heldCastFailureKeepsMessageKey",
                () -> heldCastFailureKeepsMessageKey(factory)));
        checks.add(new ContractCheck("validator.report.exceptionKeepsMessageKey",
                () -> exceptionKeepsMessageKey(factory)));
        return checks;
    }

    private static void messageKeyAndParametersArrive(Supplier<? extends Factory> factory) {
        ValidationError own = errorOfField(factory,
                fail -> fail.fail(TEXT, fresh(KEY), parameters()));
        requireKeyAndValues(own, "a failure under the rule's attribute");
        Validator other = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 1),
                rules(fresh(FIELD), new Reporting(fail -> fail.fail(
                        fresh(OTHER_FIELD), TEXT, fresh(KEY), parameters()))));
        requireKeyAndValues(only(other.errors(), OTHER_FIELD),
                "a failure under a given attribute");
    }

    private static void plainFailHasNoMessageKey(Supplier<? extends Factory> factory) {
        requireNoKey(errorOfField(factory, fail -> fail.fail(TEXT)));
        Validator other = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 1),
                rules(fresh(FIELD),
                        new Reporting(fail -> fail.fail(fresh(OTHER_FIELD), TEXT))));
        requireNoKey(only(other.errors(), OTHER_FIELD));
    }

    private static void parametersAreCopied(Supplier<? extends Factory> factory) {
        ValidationError changed = errorOfField(factory, fail -> {
            Map<String, String> given = parameters();
            fail.fail(TEXT, fresh(KEY), given);
            given.put(ZETA, "changed");
            given.remove(ALPHA);
        });
        Verify.isTrue(sorted(parameters()).equals(sorted(changed.parameters())),
                "parameters() follows a map the rule changed after the fail call");
        ValidationError once = errorOfField(factory,
                fail -> fail.fail(TEXT, fresh(KEY), readableOnce()));
        Verify.isTrue(sorted(Verify.entries(ZETA, "1")).equals(sorted(once.parameters())),
                "parameters() does not hold what the first read of the rule's map gave");
    }

    private static void parametersAreReadOnly(Supplier<? extends Factory> factory) {
        ValidationError keyed = errorOfField(factory,
                fail -> fail.fail(TEXT, fresh(KEY), parameters()));
        ReadOnlyProbe.assertReadOnly(keyed.parameters(), "parameters()");
        Map<String, String> none =
                errorOfField(factory, fail -> fail.fail(TEXT)).parameters();
        Verify.isTrue(Verify.thrownBy(() -> none.put(ZETA, "1"))
                        instanceof UnsupportedOperationException,
                "put on the empty parameters() of a plain fail was not refused");
    }

    // Two orders: a map ordered by hash can match one of them by chance, never both.
    private static void parametersKeepOrder(Supplier<? extends Factory> factory) {
        requireOrder(factory, parameters());
        requireOrder(factory, Verify.entries(ALPHA, "2", ZETA, "1", MID, "3"));
    }

    private static void requireOrder(Supplier<? extends Factory> factory,
            Map<String, String> given) {
        ValidationError error = errorOfField(factory,
                fail -> fail.fail(TEXT, fresh(KEY), given));
        Verify.isTrue(entriesOf(given).equals(entriesOf(error.parameters())),
                "parameters() is not in the order the rule gave");
    }

    private static void ruleKeyIsTheWrittenKey(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(LIST_FIELD), list(1, 1)),
                rules(fresh(STAR_KEY), new Reporting(fail -> fail.fail(TEXT))));
        Verify.isTrue(STAR_KEY.equals(only(validator.errors(), SECOND_ITEM).ruleKey()),
                "ruleKey() of a failure under the rule's own path is not the key as written");
    }

    private static void ruleKeyOfAnotherFieldIsThatField(Supplier<? extends Factory> factory) {
        Validator other = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 1),
                rules(fresh(FIELD),
                        new Reporting(fail -> fail.fail(fresh(OTHER_FIELD), TEXT))));
        Verify.isTrue(OTHER_FIELD.equals(only(other.errors(), OTHER_FIELD).ruleKey()),
                "ruleKey() of a failure under another field is not that field");
        Validator child = make(factory, data(fresh(LIST_FIELD), list(1)),
                rules(fresh(STAR_KEY),
                        new Reporting(fail -> fail.fail(fresh(CHILD_PATH), TEXT))));
        Verify.isTrue(CHILD_PATH.equals(only(child.errors(), CHILD_PATH).ruleKey()),
                "ruleKey() of a failure under a child path is not that path");
    }

    private static void afterRuleKeyIsTheField(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(FIELD), 1, fresh(OTHER_FIELD), 1),
                rules(fresh(FIELD), new ValidatorRules.Counting()));
        validator.after(new Reporting(fail -> fail.fail(fresh(OTHER_FIELD), TEXT)));
        Verify.isTrue(OTHER_FIELD.equals(only(validator.errors(), OTHER_FIELD).ruleKey()),
                "ruleKey() of a failure of an after rule is not the reported field");
    }

    private static void heldCastFailureKeepsMessageKey(Supplier<? extends Factory> factory) {
        ValidatorRules.ReportingCast cast = new ValidatorRules.ReportingCast(fail -> {
            Map<String, String> given = parameters();
            fail.fail(fresh(THIRD), TEXT, fresh(KEY), given);
            given.put(ZETA, "changed");
            given.clear();
        });
        Validator validator = make(factory,
                data(fresh(FIRST), 1, fresh(SECOND), 1, fresh(THIRD), 1),
                rules(fresh(FIRST), new ValidatorRules.Asking(fresh(SECOND)),
                        fresh(SECOND), cast));
        ValidationError held = only(validator.errors(), THIRD);
        Verify.isTrue(Optional.of(KEY).equals(held.messageKey()),
                "a failure of a cast asked for early lost its message key");
        Verify.isTrue(entriesOf(parameters()).equals(entriesOf(held.parameters())),
                "a failure of a cast asked for early does not hold the given parameters in order");
        Verify.isTrue(THIRD.equals(held.ruleKey()),
                "ruleKey() of a cast failure under another field is not that field");
    }

    private static void exceptionKeepsMessageKey(Supplier<? extends Factory> factory) {
        Validator validator = make(factory, data(fresh(LIST_FIELD), list(1, 1)),
                rules(fresh(STAR_KEY),
                        new Reporting(fail -> fail.fail(TEXT, fresh(KEY), parameters()))));
        Throwable thrown = Verify.thrownBy(validator::validated);
        Verify.isTrue(thrown instanceof DiwanContractsValidationFailedException,
                "validated() did not throw the failed exception");
        ValidationError error = only(
                ((DiwanContractsValidationFailedException) thrown).errors(), SECOND_ITEM);
        requireKeyAndValues(error, "an error of the failed exception");
        Verify.isTrue(STAR_KEY.equals(error.ruleKey()),
                "an error of the failed exception lost its rule key");
    }

    private static ValidationError errorOfField(Supplier<? extends Factory> factory,
            Consumer<Failures> report) {
        Validator validator = make(factory, data(fresh(FIELD), 1),
                rules(fresh(FIELD), new Reporting(report)));
        return only(validator.errors(), FIELD);
    }

    private static ValidationError only(ValidationErrors errors, String field) {
        List<ValidationError> found = new ArrayList<>();
        for (ValidationError error : errors.all()) {
            if (field.equals(error.field())) {
                found.add(error);
            }
        }
        Verify.isTrue(found.size() == 1,
                "one report gave " + found.size() + " errors under its field, expected 1");
        return found.get(0);
    }

    private static void requireKeyAndValues(ValidationError error, String what) {
        Verify.isTrue(Optional.of(KEY).equals(error.messageKey()),
                what + " does not hold the given message key");
        Verify.isTrue(sorted(parameters()).equals(sorted(error.parameters())),
                what + " does not hold the given parameters");
    }

    private static void requireNoKey(ValidationError error) {
        Verify.isTrue(Optional.empty().equals(error.messageKey()),
                "a plain fail gave an error with a message key");
        Verify.isTrue(error.parameters() != null && error.parameters().isEmpty(),
                "a plain fail gave an error without an empty parameters()");
    }

    // Neither a HashMap nor a TreeMap gives the three names in this order.
    private static Map<String, String> parameters() {
        return Verify.entries(MID, "3", ALPHA, "2", ZETA, "1");
    }

    private static List<Map.Entry<String, String>> entriesOf(Map<String, String> map) {
        return new ArrayList<>(map.entrySet());
    }

    private static List<Map.Entry<String, String>> sorted(Map<String, String> map) {
        List<Map.Entry<String, String>> entries = entriesOf(map);
        entries.sort(Map.Entry.comparingByKey());
        return entries;
    }

    /** A map of one entry whose value is null from the second read on. */
    private static Map<String, String> readableOnce() {
        Map.Entry<String, String> entry = new AbstractMap.SimpleEntry<String, String>(ZETA, "1") {
            private static final long serialVersionUID = 1L;
            private boolean isRead;

            @Override
            public String getValue() {
                String value = isRead ? null : super.getValue();
                isRead = true;
                return value;
            }
        };
        return new AbstractMap<String, String>() {
            @Override
            public Set<Map.Entry<String, String>> entrySet() {
                return Collections.singleton(entry);
            }
        };
    }
}

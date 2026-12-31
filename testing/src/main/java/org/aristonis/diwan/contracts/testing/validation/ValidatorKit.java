// --- about start ---
// desc: Shared constants and builders of the validator check groups.
// outline: ValidatorKit, data, keyed, list, rules, make, fresh, firstCall
// --- about end ---
package org.aristonis.diwan.contracts.testing.validation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.testing.internal.Verify;
import org.aristonis.diwan.contracts.validation.DiwanContractsValidationException;
import org.aristonis.diwan.contracts.validation.Factory;
import org.aristonis.diwan.contracts.validation.ValidationRule;
import org.aristonis.diwan.contracts.validation.Validator;

/**
 * The constants and builders that the validator check groups share, kept in one place so no group
 * repeats them.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class ValidatorKit {

    /** An input text that no failure text, error text or {@code toString} may print. */
    static final String MARKER = "kit-input-marker-93";

    /** The name of the thing under test, used in failure texts. */
    static final String FACTORY = "validator factory";

    private ValidatorKit() {}

    /**
     * Builds an ordered data map from alternating keys and values.
     *
     * @param keyValues the keys and values in turn, each key a {@link String}
     * @return a new {@link LinkedHashMap} in the given order; never null
     * @throws IllegalArgumentException if the count is odd or a key is not a {@link String}
     */
    static Map<String, Object> data(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("data needs key and value pairs");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (!(keyValues[i] instanceof String)) {
                throw new IllegalArgumentException("a data key must be a String");
            }
            result.put((String) keyValues[i], keyValues[i + 1]);
        }
        return result;
    }

    /**
     * Builds an ordered map from alternating keys and values, for an inner map whose keys are
     * not all texts.
     *
     * @param keyValues the keys and values in turn; a key may be null
     * @return a new {@link LinkedHashMap} in the given order; never null
     * @throws IllegalArgumentException if the count is odd
     */
    static Map<Object, Object> keyed(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("keyed needs key and value pairs");
        }
        Map<Object, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            result.put(keyValues[i], keyValues[i + 1]);
        }
        return result;
    }

    /**
     * Builds a plain mutable list, so it compares equal to the list a validator returns.
     *
     * @param values the elements, in order
     * @return a new {@link ArrayList} of the elements; never null
     */
    static List<Object> list(Object... values) {
        List<Object> result = new ArrayList<>();
        for (Object value : values) {
            result.add(value);
        }
        return result;
    }

    /**
     * Builds an ordered rule map: each {@link String} starts a field and the rules after it belong
     * to that field.
     *
     * @param fieldAndRules a field key followed by its rules, repeated for each field
     * @return a new {@link LinkedHashMap} from field key to a new {@link ArrayList} of rules;
     *     never null
     * @throws IllegalArgumentException if a rule comes before the first field or an element is
     *     neither a {@link String} nor a {@link ValidationRule}
     */
    static Map<String, List<ValidationRule>> rules(Object... fieldAndRules) {
        Map<String, List<ValidationRule>> result = new LinkedHashMap<>();
        List<ValidationRule> current = null;
        for (Object item : fieldAndRules) {
            if (item instanceof String) {
                current = result.computeIfAbsent((String) item, key -> new ArrayList<>());
            } else if (item instanceof ValidationRule && current != null) {
                current.add((ValidationRule) item);
            } else {
                throw new IllegalArgumentException("rules needs a field before each rule");
            }
        }
        return result;
    }

    /**
     * Builds one validator from the factory of the implementation under test and rejects a null
     * result.
     *
     * @param factory the implementation's factory supplier; not null
     * @param data the input data; passed on as given
     * @param rules the rules per field; passed on as given
     * @return the new validator; never null
     * @throws NullPointerException if {@code factory} is {@code null}
     * @throws AssertionError if the factory or its {@code make} returns {@code null}, or if
     *     {@code make} throws an {@link Error} other than a {@link VirtualMachineError}
     */
    static Validator make(
            Supplier<? extends Factory> factory,
            Map<String, Object> data,
            Map<String, List<ValidationRule>> rules) {
        Factory built = Verify.built(factory, FACTORY);
        Validator validator;
        try {
            validator = built.make(data, rules);
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Error thrown) {
            // An Error out of make would escape ContractCheck and stop verifyAll; it fails
            // this check instead, named by its class only.
            throw new AssertionError("the " + FACTORY + "'s make threw "
                    + thrown.getClass().getName());
        }
        if (validator == null) {
            Verify.fail("the " + FACTORY + " returned null instead of a validator");
        }
        return validator;
    }

    /**
     * Builds a text at run time, so it is equal to {@code text} but never the same object.
     *
     * <p>A validator that compares texts with {@code ==} or keeps an identity map then fails.
     *
     * @param text the text to copy; not null
     * @return a new {@link String} with the same characters; never null
     * @throws NullPointerException if {@code text} is {@code null}
     */
    static String fresh(String text) {
        return new String(Objects.requireNonNull(text, "text").toCharArray());
    }

    /**
     * Makes {@code call} the first result call of {@code validator}, allowing the
     * {@code VALIDATION_FAILED} throw that {@code validate} and {@code validated} give on a
     * validator whose rules failed.
     *
     * @param call the result call to make first; not null
     * @param validator the validator to call; not null
     * @throws DiwanContractsValidationException if the call throws one that is not that
     *     allowed failure
     */
    static void firstCall(ResultCall call, Validator validator) {
        try {
            call.call(validator);
        } catch (DiwanContractsValidationException failed) {
            boolean isResultCall = call == ResultCall.VALIDATE || call == ResultCall.VALIDATED;
            if (!isResultCall || failed.errorCode() != DiwanContractsErrorCode.VALIDATION_FAILED) {
                throw failed;
            }
        }
    }
}

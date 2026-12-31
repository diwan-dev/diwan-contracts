// --- about start ---
// desc: The checks that no failure of a JSON encoder carries a value of the data, with the deep
// sample sized to the limit the encoder reports.
// outline: of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;

/**
 * The checks that a failure of a JSON encoder never carries a value of the data: for an unsupported
 * type, a key that is not a string, a number that is not finite, a value nested too deep and a
 * string with a lone surrogate, the message, the cause chain, the suppressed exceptions and every
 * context value must not hold the marker text that the data carries.
 *
 * <p>An encoder that wraps a library exception and copies its message fails these checks. Failure
 * texts name the check and what was searched, never the marker.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderSafetyChecks {

    private static final String GROUP = "safety";

    private EncoderSafetyChecks() {}

    /**
     * Builds the safety checks of an encoder.
     *
     * @param factory the supplier of the encoder under test, called once per check
     * @return the checks, in a fixed order, as an unmodifiable list
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("unsupportedTypeNoValue", () -> unsupportedTypeNoValue(factory)));
        checks.add(check("keyNotStringNoValue", () -> keyNotStringNoValue(factory)));
        checks.add(check("notFiniteNoValue", () -> notFiniteNoValue(factory)));
        checks.add(check("tooDeepNoValue", () -> tooDeepNoValue(factory)));
        checks.add(check("loneSurrogateNoValue", () -> loneSurrogateNoValue(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderKit.name(GROUP, rule), body);
    }

    private static void noValue(Supplier<? extends JsonEncoder> factory, String rule,
            ErrorCode code) {
        int limit = code == DiwanContractsErrorCode.JSON_TOO_DEEP
                ? EncoderKit.readLimit(EncoderKit.encoder(factory)) : 1;
        EncoderKit.expectNoValueEverywhere(factory, EncoderKit.name(GROUP, rule),
                EncoderSamples.failureSample(code, limit), code);
    }

    private static void unsupportedTypeNoValue(Supplier<? extends JsonEncoder> factory) {
        noValue(factory, "unsupportedTypeNoValue", DiwanContractsErrorCode.JSON_UNSUPPORTED_TYPE);
    }

    private static void keyNotStringNoValue(Supplier<? extends JsonEncoder> factory) {
        noValue(factory, "keyNotStringNoValue", DiwanContractsErrorCode.JSON_KEY_NOT_STRING);
    }

    private static void notFiniteNoValue(Supplier<? extends JsonEncoder> factory) {
        noValue(factory, "notFiniteNoValue", DiwanContractsErrorCode.JSON_NOT_FINITE);
    }

    private static void tooDeepNoValue(Supplier<? extends JsonEncoder> factory) {
        noValue(factory, "tooDeepNoValue", DiwanContractsErrorCode.JSON_TOO_DEEP);
    }

    private static void loneSurrogateNoValue(Supplier<? extends JsonEncoder> factory) {
        noValue(factory, "loneSurrogateNoValue", DiwanContractsErrorCode.JSON_INVALID_TEXT);
    }
}

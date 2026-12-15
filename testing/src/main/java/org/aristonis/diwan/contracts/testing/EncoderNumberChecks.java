// --- about start ---
// desc: The checks of the numbers a JSON encoder writes: a short float, the long extremes, values
// past double precision, a BigDecimal with an exponent, negative zero and big integers.
// outline: EncoderNumberChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.JsonEncoder;

/**
 * The checks of the numbers a JSON encoder writes: a float that keeps its short decimal, the
 * extremes of a long, an integer just past double precision, a decimal with an exponent,
 * negative zero, an integer beyond a long, numbers that stay unquoted and doubles from tiny to
 * huge.
 *
 * <p>Every check builds a fresh encoder from the factory, reads the written text back with the
 * strict kit reader and compares the parsed value with {@code compareTo}, never the text, so the
 * spelling of a number may differ per encoder. Failure texts name the check and a path or a
 * kind, never a data value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderNumberChecks {

    private static final String GROUP = "number";
    private static final String SHORT_FLOAT_TEXT = "0.1";
    private static final float SHORT_FLOAT = 0.1f;
    private static final float HALF_FLOAT = 1.5f;
    private static final float QUARTER_FLOAT = 0.25f;
    private static final String HALF_TEXT = "1.5";
    private static final String QUARTER_TEXT = "0.25";
    private static final long FIRST_PAST_PRECISION = (1L << 53) + 1L;
    private static final String EXPONENT_TEXT = "1E+3";
    /** A decimal with 29 significant digits; a double keeps only about 17 of them. */
    private static final String PRECISE_DECIMAL_TEXT = "12345678901234567890.123456789";
    private static final long EXPONENT_VALUE = 1000L;
    private static final int POWER_BEYOND_LONG = 30;
    private static final long SAMPLE_LONG = 12_345_678_901L;
    private static final String SAMPLE_DECIMAL = "2.5";
    private static final int SAMPLE_INT = 7;
    private static final String DOUBLE_TENTH_TEXT = "0.1";
    private static final String DOUBLE_BIG_TEXT = "1.0E10";
    private static final String DOUBLE_SMALL_TEXT = "1.0E-5";
    private static final String DOUBLE_MAX_TEXT = "1.7976931348623157E308";
    private static final String DOUBLE_MIN_TEXT = "4.9E-324";
    private static final double DOUBLE_TENTH = 0.1;
    private static final double DOUBLE_BIG = 1.0E10;
    private static final double DOUBLE_SMALL = 1.0E-5;

    private EncoderNumberChecks() {}

    /**
     * Lists the number checks of the encoder contract.
     *
     * @param factory the implementation's factory of an encoder
     * @return an unmodifiable list of the eight number checks, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("floatKeepsShortDecimal", () -> floatShortDecimal(factory)));
        checks.add(check("longExtremes", () -> longExtremes(factory)));
        checks.add(check("beyondDoublePrecision", () -> beyondDoublePrecision(factory)));
        checks.add(check("bigDecimalExponent", () -> bigDecimalExponent(factory)));
        checks.add(check("negativeZero", () -> negativeZero(factory)));
        checks.add(check("bigIntegerBeyondLong", () -> bigIntegerBeyondLong(factory)));
        checks.add(check("numbersAreUnquoted", () -> numbersAreUnquoted(factory)));
        checks.add(check("doublesKeepTheirValue", () -> doublesKeepTheirValue(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderChecks.name(GROUP, rule), body);
    }

    private static void floatShortDecimal(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "floatKeepsShortDecimal");
        EncoderChecks.sameEverywhere(factory, name + " 0.1", Float.valueOf(SHORT_FLOAT),
                new BigDecimal(SHORT_FLOAT_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " 1.5", Float.valueOf(HALF_FLOAT),
                new BigDecimal(HALF_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " 0.25", Float.valueOf(QUARTER_FLOAT),
                new BigDecimal(QUARTER_TEXT));
    }

    private static void longExtremes(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "longExtremes");
        EncoderChecks.sameEverywhere(factory, name + " max", Long.valueOf(Long.MAX_VALUE),
                Long.valueOf(Long.MAX_VALUE));
        EncoderChecks.sameEverywhere(factory, name + " min", Long.valueOf(Long.MIN_VALUE),
                Long.valueOf(Long.MIN_VALUE));
    }

    private static void beyondDoublePrecision(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "beyondDoublePrecision");
        EncoderChecks.sameEverywhere(factory, name + " positive",
                Long.valueOf(FIRST_PAST_PRECISION), Long.valueOf(FIRST_PAST_PRECISION));
        EncoderChecks.sameEverywhere(factory, name + " negative",
                Long.valueOf(-FIRST_PAST_PRECISION), Long.valueOf(-FIRST_PAST_PRECISION));
        EncoderChecks.sameEverywhere(factory, name + " decimal",
                new BigDecimal(PRECISE_DECIMAL_TEXT), new BigDecimal(PRECISE_DECIMAL_TEXT));
    }

    private static void bigDecimalExponent(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "bigDecimalExponent");
        EncoderChecks.sameEverywhere(factory, name, new BigDecimal(EXPONENT_TEXT),
                BigDecimal.valueOf(EXPONENT_VALUE));
    }

    private static void negativeZero(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "negativeZero");
        EncoderChecks.sameEverywhere(factory, name + " double", Double.valueOf(-0.0),
                Integer.valueOf(0));
        EncoderChecks.sameEverywhere(factory, name + " float", Float.valueOf(-0.0f),
                Integer.valueOf(0));
    }

    private static void bigIntegerBeyondLong(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "bigIntegerBeyondLong");
        BigInteger aboveMax = BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE);
        BigInteger belowMin = BigInteger.valueOf(Long.MIN_VALUE).subtract(BigInteger.ONE);
        BigInteger large = BigInteger.TEN.pow(POWER_BEYOND_LONG);
        EncoderChecks.sameEverywhere(factory, name + " above max", aboveMax, aboveMax);
        EncoderChecks.sameEverywhere(factory, name + " below min", belowMin, belowMin);
        EncoderChecks.sameEverywhere(factory, name + " large", large, large);
    }

    private static void numbersAreUnquoted(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "numbersAreUnquoted");
        List<Object> numbers = new ArrayList<>();
        numbers.add(Integer.valueOf(SAMPLE_INT));
        numbers.add(Long.valueOf(SAMPLE_LONG));
        numbers.add(Double.valueOf(HALF_FLOAT));
        numbers.add(Double.valueOf(QUARTER_FLOAT));
        numbers.add(new BigDecimal(SAMPLE_DECIMAL));
        numbers.add(BigInteger.valueOf(SAMPLE_LONG));
        EncoderChecks.sameEverywhere(factory, name, numbers, new ArrayList<>(numbers));
    }

    private static void doublesKeepTheirValue(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderChecks.name(GROUP, "doublesKeepTheirValue");
        EncoderChecks.sameEverywhere(factory, name + " tenth", Double.valueOf(DOUBLE_TENTH),
                new BigDecimal(DOUBLE_TENTH_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " big", Double.valueOf(DOUBLE_BIG),
                new BigDecimal(DOUBLE_BIG_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " small", Double.valueOf(DOUBLE_SMALL),
                new BigDecimal(DOUBLE_SMALL_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " max", Double.valueOf(Double.MAX_VALUE),
                new BigDecimal(DOUBLE_MAX_TEXT));
        EncoderChecks.sameEverywhere(factory, name + " min", Double.valueOf(Double.MIN_VALUE),
                new BigDecimal(DOUBLE_MIN_TEXT));
    }
}

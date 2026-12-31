// --- about start ---
// desc: Parses one RFC 8259 number at an offset into an exact BigDecimal, with size limits.
// outline: JsonNumbers, Parsed, parse
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.math.BigDecimal;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The number part of the strict kit reader: it parses one RFC 8259 number at an offset and keeps
 * the exact decimal value, never a {@code double}.
 *
 * <p>The grammar is an optional minus, then {@code 0} or a digit 1 to 9 followed by digits, then
 * an optional fraction of one or more digits, then an optional exponent. A leading plus, a leading
 * zero, a missing integer or fraction digit and the words {@code NaN} and {@code Infinity} are
 * rejected. A number longer than {@code MAX_NUMBER_CHARS} or with an exponent beyond
 * {@code MAX_EXPONENT} fails before any {@link BigDecimal} is built, so a huge exponent cannot
 * hang the reader. A failure names the offset and the rule only and never prints the text.
 *
 * <p>Thread safety: stateless, safe to call from any thread.
 */
final class JsonNumbers {

    /** The largest exponent magnitude a number may carry. */
    static final int MAX_EXPONENT = 10_000;

    /** The most characters one number may span. */
    static final int MAX_NUMBER_CHARS = 20_000;

    private static final int RADIX = 10;

    private JsonNumbers() {}

    /**
     * One parsed number: its exact value and the offset just after its last character.
     *
     * <p>Thread safety: instances are immutable and safe to share between threads.
     */
    static final class Parsed {

        private final BigDecimal value;
        private final int end;

        private Parsed(BigDecimal value, int end) {
            this.value = value;
            this.end = end;
        }

        /**
         * Returns the exact value of the number.
         *
         * @return the value; never null
         */
        BigDecimal value() {
            return value;
        }

        /**
         * Returns the offset just after the last character of the number.
         *
         * @return the end offset, so the caller continues reading there
         */
        int end() {
            return end;
        }
    }

    /**
     * Parses the number that starts at an offset.
     *
     * @param text the whole JSON text; not null
     * @param offset the offset of the first character of the number
     * @return the exact value and the end offset; never null
     * @throws AssertionError if the characters at {@code offset} are not a valid number or exceed
     *     the limits; the message holds the offset and the rule name only
     */
    static Parsed parse(String text, int offset) {
        int length = text.length();
        int pos = offset;
        if (pos < length && text.charAt(pos) == '-') {
            pos++;
        }
        if (pos >= length || !isDigit(text.charAt(pos))) {
            throw reject(pos, "digit-expected");
        }
        if (text.charAt(pos) == '0') {
            pos++;
            if (pos < length && isDigit(text.charAt(pos))) {
                throw reject(pos, "leading-zero");
            }
        } else {
            pos = skipDigits(text, pos, offset);
        }
        if (pos < length && text.charAt(pos) == '.') {
            int fractionStart = pos + 1;
            pos = skipDigits(text, fractionStart, offset);
            if (pos == fractionStart) {
                throw reject(pos, "fraction-digit-expected");
            }
        }
        if (pos < length && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
            pos = skipExponent(text, pos + 1, offset);
        }
        checkLength(pos, offset);
        return new Parsed(new BigDecimal(text.substring(offset, pos)), pos);
    }

    private static int skipExponent(String text, int from, int numberStart) {
        int length = text.length();
        int pos = from;
        if (pos < length && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
            pos++;
        }
        int digitsStart = pos;
        long magnitude = 0;
        while (pos < length && isDigit(text.charAt(pos))) {
            magnitude = magnitude * RADIX + (text.charAt(pos) - '0');
            if (magnitude > MAX_EXPONENT) {
                throw reject(pos, "exponent-too-large");
            }
            pos++;
            checkLength(pos, numberStart);
        }
        if (pos == digitsStart) {
            throw reject(pos, "exponent-digit-expected");
        }
        return pos;
    }

    private static int skipDigits(String text, int from, int numberStart) {
        int length = text.length();
        int pos = from;
        while (pos < length && isDigit(text.charAt(pos))) {
            pos++;
            checkLength(pos, numberStart);
        }
        return pos;
    }

    private static void checkLength(int pos, int numberStart) {
        if (pos - numberStart > MAX_NUMBER_CHARS) {
            throw reject(pos, "number-too-long");
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static AssertionError reject(int offset, String rule) {
        return Verify.failure("invalid JSON number at offset " + offset + ": " + rule);
    }
}

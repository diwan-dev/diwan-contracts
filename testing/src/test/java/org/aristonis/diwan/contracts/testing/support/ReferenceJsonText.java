// --- about start ---
// desc: Test helper that writes a String as a JSON string with the escaping the reference
// encoder needs; a lone or reversed surrogate raises the invalid-text error.
// outline: ReferenceJsonText, write, checkSurrogates, appendUnit, appendEscape
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonInvalidTextException;

/**
 * Writes a {@link String} as one JSON string for the reference encoder of the tests.
 *
 * <p>The quote, the backslash and every character below U+0020 are always escaped. The slash
 * and every non-ASCII character are escaped only when the caller asks. A valid surrogate pair
 * is kept as it is, or written as two {@code \}{@code u} escapes when non-ASCII escaping is on.
 * A lone or reversed surrogate ends in {@link DiwanContractsJsonInvalidTextException}, and nothing
 * is substituted. The class makes no locale-dependent call.
 *
 * <p>Thread safety: stateless, safe to call from many threads.
 */
public final class ReferenceJsonText {

    private static final char QUOTE = '"';
    private static final char BACKSLASH = '\\';
    private static final char SLASH = '/';
    private static final char FIRST_PRINTABLE = 0x20;
    private static final char LAST_ASCII = 0x7F;
    private static final String HEX_DIGITS = "0123456789abcdef";
    private static final int HEX_DIGIT_COUNT = 4;
    private static final int BITS_PER_HEX_DIGIT = 4;
    private static final int HEX_DIGIT_MASK = 0xF;

    private ReferenceJsonText() {}

    /**
     * Writes a text as a quoted JSON string.
     *
     * @param text the text to write; never null
     * @param escapeSlash whether the slash is written as a backslash and a slash
     * @param escapeNonAscii whether every character above U+007F is written as a {@code \}{@code u}
     *     escape
     * @return the quoted JSON string
     * @throws DiwanContractsJsonInvalidTextException if the text holds a lone or reversed
     *     surrogate
     */
    public static String write(String text, boolean escapeSlash, boolean escapeNonAscii) {
        StringBuilder out = new StringBuilder(text.length() + 2);
        write(out, text, escapeSlash, escapeNonAscii);
        return out.toString();
    }

    /**
     * Appends a text as a quoted JSON string.
     *
     * @param out the builder that receives the quoted string
     * @param text the text to write; never null
     * @param escapeSlash whether the slash is written as a backslash and a slash
     * @param escapeNonAscii whether every character above U+007F is written as a {@code \}{@code u}
     *     escape
     * @throws DiwanContractsJsonInvalidTextException if the text holds a lone or reversed
     *     surrogate
     */
    public static void write(
            StringBuilder out, String text, boolean escapeSlash, boolean escapeNonAscii) {
        // Check the whole text first so a failing call leaves the builder untouched.
        checkSurrogates(text);
        out.append(QUOTE);
        for (int i = 0; i < text.length(); i++) {
            appendUnit(out, text.charAt(i), escapeSlash, escapeNonAscii);
        }
        out.append(QUOTE);
    }

    private static void checkSurrogates(String text) {
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char unit = text.charAt(i);
            if (Character.isHighSurrogate(unit)) {
                boolean hasLow = i + 1 < length && Character.isLowSurrogate(text.charAt(i + 1));
                if (!hasLow) {
                    throw new DiwanContractsJsonInvalidTextException();
                }
                i++;
            } else if (Character.isLowSurrogate(unit)) {
                throw new DiwanContractsJsonInvalidTextException();
            }
        }
    }

    private static void appendUnit(
            StringBuilder out, char unit, boolean escapeSlash, boolean escapeNonAscii) {
        if (unit == QUOTE || unit == BACKSLASH) {
            out.append(BACKSLASH).append(unit);
        } else if (unit == SLASH && escapeSlash) {
            out.append(BACKSLASH).append(unit);
        } else if (unit < FIRST_PRINTABLE || (escapeNonAscii && unit > LAST_ASCII)) {
            appendEscape(out, unit);
        } else {
            out.append(unit);
        }
    }

    private static void appendEscape(StringBuilder out, char unit) {
        out.append(BACKSLASH).append('u');
        for (int shift = (HEX_DIGIT_COUNT - 1) * BITS_PER_HEX_DIGIT;
                shift >= 0;
                shift -= BITS_PER_HEX_DIGIT) {
            out.append(HEX_DIGITS.charAt((unit >> shift) & HEX_DIGIT_MASK));
        }
    }
}

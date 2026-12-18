// --- about start ---
// desc: Parses one RFC 8259 string at an offset, decoding escapes and rejecting lone surrogates.
// outline: JsonText, Parsed, parse
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The string part of the strict kit reader: it parses one RFC 8259 string at an offset and decodes
 * its escapes.
 *
 * <p>A raw character below U+0020 inside the string is rejected, and so is an escape other than
 * the eight short ones or a {@code u} escape without four hex digits. A {@code u} escape is
 * decoded. A high surrogate must be followed at once by a low surrogate, and a low surrogate must
 * follow a high one; a lone high, a lone low or a reversed pair fails, whether the surrogate is
 * written as an escape or as a raw character. A valid pair is kept as one code point, however
 * each half is written. A single-quoted string is not a string here: the caller rejects it. A
 * failure names the offset and the rule only and never prints the text.
 *
 * <p>Thread safety: stateless, safe to call from any thread.
 */
final class JsonText {

    private static final char QUOTE = '"';
    private static final char BACKSLASH = '\\';
    private static final int FIRST_PRINTABLE = 0x20;
    private static final int UNICODE_DIGITS = 4;
    private static final int HEX_RADIX = 16;
    private static final int HEX_LETTER_BASE = 10;
    private static final int NONE = -1;

    private JsonText() {
    }

    /** One parsed string: its decoded value and the offset just after its closing quote. */
    static final class Parsed {

        private final String value;
        private final int end;

        Parsed(String value, int end) {
            this.value = value;
            this.end = end;
        }

        /**
         * Returns the decoded value of the string.
         *
         * @return the value, without quotes and with every escape decoded; never null
         */
        String value() {
            return value;
        }

        /**
         * Returns the offset just after the closing quote.
         *
         * @return the end offset, so the caller continues reading there
         */
        int end() {
            return end;
        }
    }

    /**
     * Parses the string that starts at an offset.
     *
     * @param text the whole JSON text; not null
     * @param offset the offset of the opening double quote
     * @return the decoded value and the end offset; never null
     * @throws AssertionError if the characters at {@code offset} are not a valid string; the
     *     message holds the offset and the rule name only
     */
    static Parsed parse(String text, int offset) {
        int length = text.length();
        if (offset >= length || text.charAt(offset) != QUOTE) {
            throw reject(offset, "quote-expected");
        }
        StringBuilder out = new StringBuilder();
        int highAt = NONE;
        int pos = offset + 1;
        while (pos < length) {
            char c = text.charAt(pos);
            if (c == QUOTE) {
                checkNoOpenHigh(highAt);
                return new Parsed(out.toString(), pos + 1);
            }
            if (c < FIRST_PRINTABLE) {
                throw reject(pos, "control-character");
            }
            int start = pos;
            if (c == BACKSLASH) {
                c = readEscape(text, pos);
                pos += escapeLength(text, pos);
            } else {
                pos++;
            }
            highAt = place(out, c, highAt, start);
        }
        throw reject(length, "unterminated-string");
    }

    private static int escapeLength(String text, int pos) {
        return text.charAt(pos + 1) == 'u' ? 2 + UNICODE_DIGITS : 2;
    }

    private static char readEscape(String text, int pos) {
        int next = pos + 1;
        if (next >= text.length()) {
            throw reject(text.length(), "unterminated-string");
        }
        char e = text.charAt(next);
        switch (e) {
            case QUOTE:
            case BACKSLASH:
            case '/':
                return e;
            case 'b':
                return '\b';
            case 'f':
                return '\f';
            case 'n':
                return '\n';
            case 'r':
                return '\r';
            case 't':
                return '\t';
            case 'u':
                return readUnicode(text, pos);
            default:
                throw reject(next, "unknown-escape");
        }
    }

    private static char readUnicode(String text, int pos) {
        int value = 0;
        int digitsStart = pos + 2;
        for (int i = 0; i < UNICODE_DIGITS; i++) {
            int at = digitsStart + i;
            int digit = at < text.length() ? hexValue(text.charAt(at)) : NONE;
            if (digit == NONE) {
                throw reject(at, "bad-unicode-escape");
            }
            value = value * HEX_RADIX + digit;
        }
        return (char) value;
    }

    private static int hexValue(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'a' && c <= 'f') {
            return HEX_LETTER_BASE + c - 'a';
        }
        if (c >= 'A' && c <= 'F') {
            return HEX_LETTER_BASE + c - 'A';
        }
        return NONE;
    }

    /** Appends one decoded char; returns the offset of a high surrogate left open, or NONE. */
    private static int place(StringBuilder out, char c, int highAt, int start) {
        if (highAt != NONE) {
            if (!Character.isLowSurrogate(c)) {
                throw reject(highAt, "lone-high-surrogate");
            }
            out.append(c);
            return NONE;
        }
        if (Character.isLowSurrogate(c)) {
            throw reject(start, "lone-low-surrogate");
        }
        out.append(c);
        return Character.isHighSurrogate(c) ? start : NONE;
    }

    private static void checkNoOpenHigh(int highAt) {
        if (highAt != NONE) {
            throw reject(highAt, "lone-high-surrogate");
        }
    }

    private static AssertionError reject(int offset, String rule) {
        return Verify.failure("invalid JSON string at offset " + offset + ": " + rule);
    }
}

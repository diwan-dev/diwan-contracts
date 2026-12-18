// --- about start ---
// desc: Reads one strict RFC 8259 JSON text into plain Java values with a nesting bound.
// outline: JsonReader, read
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The entry point of the strict kit reader: it reads one RFC 8259 JSON text and returns plain Java
 * values.
 *
 * <p>The value model is {@code null} for the JSON {@code null}, {@link String}, {@link Boolean},
 * {@link java.math.BigDecimal} for every number, {@link LinkedHashMap} for an object and
 * {@link ArrayList} for an array. Whitespace is only a space, a tab, a line feed or a carriage
 * return, and it is allowed around any value; nothing else is trimmed. A single quote, a comment,
 * a trailing comma, an empty text and any text after the value are rejected. Numbers and strings
 * are read by {@code JsonNumbers} and {@code JsonText}.
 *
 * <p>A duplicate object key is accepted and the last value wins; the key keeps the position of
 * its first appearance. Containers may nest at most {@code MAX_NESTING} levels deep; a deeper text
 * fails at the first container past the bound, before the stack can overflow. A text longer than
 * {@code MAX_TEXT_CHARS} chars is rejected before it is read. Every failure is an
 * {@link AssertionError} that names the offset and the rule only and never prints the text.
 *
 * <p>Thread safety: {@code read} is stateless, since every call uses its own reader state, and it
 * is safe to call from any thread.
 */
final class JsonReader {

    /** The deepest container nesting the reader accepts. */
    static final int MAX_NESTING = 1024;

    /** The longest text, in chars, that the reader accepts. */
    static final int MAX_TEXT_CHARS = 16 * 1024 * 1024;

    private static final char SPACE = ' ';
    private static final char TAB = '\t';
    private static final char LINE_FEED = '\n';
    private static final char CARRIAGE_RETURN = '\r';
    private static final char QUOTE = '"';
    private static final char SINGLE_QUOTE = '\'';
    private static final char COMMA = ',';
    private static final char COLON = ':';
    private static final char ARRAY_START = '[';
    private static final char ARRAY_END = ']';
    private static final char OBJECT_START = '{';
    private static final char OBJECT_END = '}';
    private static final char MINUS = '-';
    private static final String TRUE_WORD = "true";
    private static final String FALSE_WORD = "false";
    private static final String NULL_WORD = "null";

    private final String text;
    private int pos;
    private boolean hasWhitespace;

    private JsonReader(String text) {
        this.text = text;
    }

    /**
     * Reads one JSON text.
     *
     * @param text the whole JSON text; not null
     * @return the parsed value and whether whitespace sat outside strings; never null
     * @throws AssertionError if the text is not exactly one RFC 8259 value; the message holds the
     *     offset and the rule name only
     */
    static JsonRead read(String text) {
        if (text.length() > MAX_TEXT_CHARS) {
            throw reject(0, "text-too-long");
        }
        JsonReader reader = new JsonReader(text);
        reader.skipWhitespace();
        Object value = reader.readValue(0);
        reader.skipWhitespace();
        if (reader.pos < text.length()) {
            throw reject(reader.pos, "trailing-text");
        }
        return new JsonRead(value, reader.hasWhitespace);
    }

    /** Reads the value at the current offset; {@code depth} counts the open containers. */
    private Object readValue(int depth) {
        if (pos >= text.length()) {
            throw reject(pos, "value-expected");
        }
        char c = text.charAt(pos);
        switch (c) {
            case OBJECT_START:
                return readObject(depth + 1);
            case ARRAY_START:
                return readArray(depth + 1);
            case QUOTE:
                return readString();
            case SINGLE_QUOTE:
                throw reject(pos, "single-quote");
            default:
                return readScalar(c);
        }
    }

    private Object readScalar(char c) {
        if (c == MINUS || (c >= '0' && c <= '9')) {
            JsonNumbers.Parsed number = JsonNumbers.parse(text, pos);
            pos = number.end();
            return number.value();
        }
        if (text.startsWith(TRUE_WORD, pos)) {
            pos += TRUE_WORD.length();
            return Boolean.TRUE;
        }
        if (text.startsWith(FALSE_WORD, pos)) {
            pos += FALSE_WORD.length();
            return Boolean.FALSE;
        }
        if (text.startsWith(NULL_WORD, pos)) {
            pos += NULL_WORD.length();
            return null;
        }
        throw reject(pos, "value-expected");
    }

    private String readString() {
        JsonText.Parsed string = JsonText.parse(text, pos);
        pos = string.end();
        return string.value();
    }

    private ArrayList<Object> readArray(int depth) {
        checkDepth(depth);
        ArrayList<Object> items = new ArrayList<Object>();
        pos++;
        skipWhitespace();
        if (peek() == ARRAY_END) {
            pos++;
            return items;
        }
        while (true) {
            items.add(readValue(depth));
            skipWhitespace();
            if (!nextIsSeparator(ARRAY_END)) {
                return items;
            }
        }
    }

    private Map<String, Object> readObject(int depth) {
        checkDepth(depth);
        Map<String, Object> members = new LinkedHashMap<String, Object>();
        pos++;
        skipWhitespace();
        if (peek() == OBJECT_END) {
            pos++;
            return members;
        }
        while (true) {
            readMember(members, depth);
            skipWhitespace();
            if (!nextIsSeparator(OBJECT_END)) {
                return members;
            }
        }
    }

    private void readMember(Map<String, Object> members, int depth) {
        char c = peek();
        if (c == SINGLE_QUOTE) {
            throw reject(pos, "single-quote");
        }
        if (c != QUOTE) {
            throw reject(pos, "key-expected");
        }
        String key = readString();
        skipWhitespace();
        if (peek() != COLON) {
            throw reject(pos, "colon-expected");
        }
        pos++;
        skipWhitespace();
        members.put(key, readValue(depth));
    }

    /**
     * Consumes a comma or the closing character after an element.
     *
     * @return true after a comma, when another element must follow; false after the closer
     */
    private boolean nextIsSeparator(char closer) {
        char c = peek();
        if (c == closer) {
            pos++;
            return false;
        }
        if (c != COMMA) {
            throw reject(pos, "comma-or-end-expected");
        }
        pos++;
        skipWhitespace();
        if (peek() == closer) {
            throw reject(pos, "trailing-comma");
        }
        return true;
    }

    private void checkDepth(int depth) {
        if (depth > MAX_NESTING) {
            throw reject(pos, "nesting-too-deep");
        }
    }

    /** Returns the character at the offset, or a NUL when the text has ended. */
    private char peek() {
        return pos < text.length() ? text.charAt(pos) : '\0';
    }

    private void skipWhitespace() {
        int length = text.length();
        while (pos < length && isWhitespace(text.charAt(pos))) {
            hasWhitespace = true;
            pos++;
        }
    }

    private static boolean isWhitespace(char c) {
        return c == SPACE || c == TAB || c == LINE_FEED || c == CARRIAGE_RETURN;
    }

    private static AssertionError reject(int offset, String rule) {
        return Verify.failure("invalid JSON at offset " + offset + ": " + rule);
    }
}

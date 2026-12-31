// --- about start ---
// desc: One numbered line of a pin file and the grammar it must follow.
// outline: PinLine, number, text, tokens, keys, problem, isWritableToken, shown
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.aristonis.diwan.contracts.error.ErrorKind;

/**
 * One data line of a pin file: its 1-based number in the whole file and its text.
 *
 * <p>The text is kept exactly as read, so a tab, a lone carriage return, a byte order mark or a
 * non-ASCII character is still there for {@link #problem(int)} to find. A value is immutable.
 */
final class PinLine {

    /** The printable ASCII range a pin line may use: space up to tilde. */
    private static final char FIRST_PRINTABLE = 0x20;

    private static final char LAST_PRINTABLE = 0x7E;
    private static final char SEPARATOR = ' ';

    /** The first character of a comment line; a code may not start with it. */
    static final char COMMENT_MARK = '#';

    /** The keys token of a constant with no context keys. */
    static final String NO_KEYS = "-";

    /** The separator between the names in a keys token. */
    static final char KEY_SEPARATOR = ',';

    /** The number of columns every line has: code, kind and keys. */
    static final int FIXED_COLUMNS = 3;

    /** The index of the kind token. */
    static final int KIND_INDEX = 1;

    /** The index of the keys token. */
    static final int KEYS_INDEX = 2;

    private static final char SHOWN_REPLACEMENT = '?';

    /** The exact names of {@link ErrorKind}, built once; compared without case folding. */
    private static final Set<String> KIND_NAMES = kindNames();

    private final int number;
    private final String text;

    /**
     * Builds a line.
     *
     * @param number the 1-based line number in the file, comments and empty lines counted
     * @param text the line text without its line end; not null
     */
    PinLine(int number, String text) {
        this.number = number;
        this.text = text;
    }

    private static Set<String> kindNames() {
        Set<String> names = new HashSet<>();
        for (ErrorKind kind : ErrorKind.values()) {
            names.add(kind.name());
        }
        return Collections.unmodifiableSet(names);
    }

    /**
     * Returns the line number.
     *
     * @return the 1-based number in the whole file
     */
    int number() {
        return number;
    }

    /**
     * Returns the line text.
     *
     * @return the text exactly as read, without the line end; never null
     */
    String text() {
        return text;
    }

    /**
     * Splits the text on single spaces.
     *
     * <p>Empty tokens are kept, so a double space shows up as an empty token. The list is
     * unmodifiable and holds at least one token.
     *
     * @return the tokens in order; never null or empty
     */
    List<String> tokens() {
        List<String> tokens = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == SEPARATOR) {
                tokens.add(text.substring(start, i));
                start = i + 1;
            }
        }
        tokens.add(text.substring(start));
        return Collections.unmodifiableList(tokens);
    }

    /**
     * Finds the first grammar rule the line breaks.
     *
     * <p>The rules run in this order: a character outside printable ASCII, a leading, trailing or
     * double space, a column count other than three plus the extra columns, a kind token that is
     * not exactly an {@link ErrorKind} name, and a keys token that is neither {@code -} nor
     * comma-separated names without an empty item.
     *
     * @param extraColumns the number of extra columns after the three fixed ones; not negative
     * @return the reason, as a phrase that fits after {@code line <n>:}, or null when the line
     *     follows the grammar
     */
    String problem(int extraColumns) {
        if (hasNonPrintable()) {
            return "a character that is not printable ASCII";
        }
        if (hasBadSpacing()) {
            return "a leading, trailing or double space";
        }
        List<String> tokens = tokens();
        int expected = FIXED_COLUMNS + extraColumns;
        if (tokens.size() != expected) {
            return "expected " + expected + " columns, found " + tokens.size();
        }
        if (!KIND_NAMES.contains(tokens.get(KIND_INDEX))) {
            return "the kind is not an ErrorKind name";
        }
        if (!isKeysToken(tokens.get(KEYS_INDEX))) {
            return "the keys are not - or comma-separated names";
        }
        return null;
    }

    /**
     * Reads the keys token.
     *
     * <p>The line must have at least {@link #KEYS_INDEX} plus one tokens, which a line that
     * passes {@link #problem(int)} always has. A line with no keys gives an empty list.
     *
     * @return the key names in the order written; unmodifiable, never null
     */
    List<String> keys() {
        return splitKeys(tokens().get(KEYS_INDEX));
    }

    /**
     * Tells whether a text can be written as one token of a pin line.
     *
     * <p>A token is writable when it is not null, not empty and holds only printable ASCII
     * without a space, so a line split on spaces gives it back unchanged.
     *
     * @param token the text to test; may be null
     * @return true when the text can be written as one token
     */
    static boolean isWritableToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c <= FIRST_PRINTABLE || c > LAST_PRINTABLE) {
                return false;
            }
        }
        return true;
    }

    private boolean hasNonPrintable() {
        for (int i = 0; i < text.length(); i++) {
            if (!isPrintable(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasBadSpacing() {
        return text.startsWith(" ") || text.endsWith(" ") || text.contains("  ");
    }

    private static boolean isKeysToken(String token) {
        return !splitKeys(token).contains("");
    }

    private static List<String> splitKeys(String token) {
        List<String> keys = new ArrayList<>();
        if (token.equals(NO_KEYS)) {
            return Collections.unmodifiableList(keys);
        }
        int start = 0;
        for (int i = 0; i < token.length(); i++) {
            if (token.charAt(i) == KEY_SEPARATOR) {
                keys.add(token.substring(start, i));
                start = i + 1;
            }
        }
        keys.add(token.substring(start));
        return Collections.unmodifiableList(keys);
    }

    private static boolean isPrintable(char c) {
        return c >= FIRST_PRINTABLE && c <= LAST_PRINTABLE;
    }

    /**
     * Makes any text safe to put in a failure message.
     *
     * <p>Every character outside printable ASCII becomes {@code ?}, so a hostile line cannot add
     * a line end or a control character to a test report.
     *
     * @param text the text to show; not null
     * @return the same text with each unprintable character replaced; never null
     */
    static String shown(String text) {
        StringBuilder shown = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            shown.append(isPrintable(c) ? c : SHOWN_REPLACEMENT);
        }
        return shown.toString();
    }
}

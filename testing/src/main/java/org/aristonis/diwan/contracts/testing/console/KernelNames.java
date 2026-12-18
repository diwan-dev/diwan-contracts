// --- about start ---
// desc: Builds at run time every command name, alias, hazard name and marker token that the
// console kernel checks use, so no name is a literal shared with the kernel under test.
// outline: KernelNames, fresh, exactName, aliasName, missingName, namesGroup, prefixAsks,
// caseAndFoldAsks, paddedAsks, patternRegistered, patternAsks, secretMarker
// --- about end ---
package org.aristonis.diwan.contracts.testing.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The name builder of the kernel kit: it builds every command name, alias, hazard name and marker
 * token with a {@link StringBuilder} on each call.
 *
 * <p>A kernel that finds names by {@code ==}, by prefix, by case folding or by pattern fails the
 * checks that these names feed. Each name equals the readable text it stands for but is never the
 * same object as any literal in kernel code, and no two calls return the same object.
 *
 * <p>Thread safety: this class holds no state and is safe to use from any thread.
 */
final class KernelNames {

    private static final char DOTTED_CAPITAL_I = '\u0130';
    private static final char DOTLESS_SMALL_I = '\u0131';
    private static final char KELVIN_SIGN = '\u212A';
    private static final char SPACE = ' ';
    private static final char NEWLINE = '\n';
    private static final String CRLF = "\r\n";
    private static final char NEXT_LINE = '\u0085';

    private KernelNames() {}

    /**
     * Copies a text into a new object that is equal to it but never the same object.
     *
     * @param text the text to copy; not null
     * @return a new {@link String} with the same characters; never null
     * @throws NullPointerException if {@code text} is {@code null}
     */
    static String fresh(String text) {
        Objects.requireNonNull(text, "text");
        return new StringBuilder().append(text).toString();
    }

    /**
     * Builds the name that a check registers as a plain command.
     *
     * @return the registered command name; never null
     */
    static String exactName() {
        return text("kit.", "exact");
    }

    /**
     * Builds the alias that a check registers for the exact command name.
     *
     * @return the alias name; never null
     */
    static String aliasName() {
        return text("kit.", "short");
    }

    /**
     * Builds a name that no check registers.
     *
     * @return the unknown command name; never null
     */
    static String missingName() {
        return text("kit.", "missing");
    }

    /**
     * Builds the names of the names group, in the order a check registers them.
     *
     * @return an unmodifiable list of the four names; never null
     */
    static List<String> namesGroup() {
        return listOf(text("kit.", "10"), text("kit.", "2"), text("Kit.", "a"), text("kit.", "a"));
    }

    /**
     * Builds the names that are a prefix of the registered exact name.
     *
     * @return an unmodifiable list of the prefixes; never null
     */
    static List<String> prefixAsks() {
        return listOf(text("kit."), text("kit.exa"));
    }

    /**
     * Builds the names that differ from the registered exact name only by letter case, by a
     * dotted or dotless i, or by the Kelvin sign.
     *
     * @return an unmodifiable list of the case and fold names; never null
     */
    static List<String> caseAndFoldAsks() {
        return listOf(
                text("KIT.", "EXACT"),
                text("Kit.", "Exact"),
                withChar("k", DOTTED_CAPITAL_I, "t.exact"),
                withChar("k", DOTLESS_SMALL_I, "t.exact"),
                withChar(String.valueOf(KELVIN_SIGN), 'i', "t.exact"));
    }

    /**
     * Builds the exact name with a leading space, a trailing space, a trailing newline, a trailing
     * carriage return with newline and a trailing next-line character (U+0085).
     *
     * @return an unmodifiable list of the padded names; never null
     */
    static List<String> paddedAsks() {
        return listOf(
                withChar(String.valueOf(SPACE), 'k', "it.exact"),
                text("kit.exact", String.valueOf(SPACE)),
                text("kit.exact", String.valueOf(NEWLINE)),
                text("kit.exact", CRLF),
                text("kit.exact", String.valueOf(NEXT_LINE)));
    }

    /**
     * Builds the plain names that a pattern check registers next to the pattern names.
     *
     * @return an unmodifiable list of the registered plain names; never null
     */
    static List<String> patternRegistered() {
        return listOf(text("abc"), text("aaa"), text("ab"), text("x1"));
    }

    /**
     * Builds the pattern-looking names that a pattern check asks for.
     *
     * @return an unmodifiable list of the pattern names; never null
     */
    static List<String> patternAsks() {
        return listOf(text("a.c"), text("a*"), text("a+b"), text("x(1)"), text("$1"), text("\\"));
    }

    /**
     * Builds the marker token that a privacy check puts into an argument and must never see
     * printed.
     *
     * @return the marker token; never null
     */
    static String secretMarker() {
        return text("secret-value-", "42");
    }

    private static String text(String... parts) {
        StringBuilder built = new StringBuilder();
        for (String part : parts) {
            built.append(part);
        }
        return built.toString();
    }

    private static String withChar(String head, char middle, String tail) {
        return new StringBuilder(head).append(middle).append(tail).toString();
    }

    private static List<String> listOf(String... values) {
        List<String> list = new ArrayList<>(values.length);
        for (String value : values) {
            list.add(value);
        }
        return Collections.unmodifiableList(list);
    }
}

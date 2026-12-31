// --- about start ---
// desc: The checks of the text a JSON encoder writes: special characters, escapes, line
// separators, surrogate pairs and the empty key, in values and in keys.
// outline: EncoderTextChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the text a JSON encoder writes: characters that look special to a replacement
 * or a pattern engine, the escapes of control characters, the quote and the backslash, the line
 * and paragraph separators, a valid surrogate pair and the empty key.
 *
 * <p>Every check builds a fresh encoder from the factory, reads the written text back with the
 * strict kit reader and compares the parsed value, never the text. Each text is built at run
 * time from character codes. Failure texts name the check and a path or a kind, never a data
 * value.
 *
 * <p>Thread safety: this class holds no mutable state and is safe to use from any thread.
 */
final class EncoderTextChecks {

    private static final String GROUP = "text";
    private static final char BACKSLASH = (char) 0x5C;
    private static final char QUOTE = (char) 0x22;
    private static final char NEWLINE = (char) 0x0A;
    private static final char START_OF_HEADING = (char) 0x01;
    private static final char LINE_SEPARATOR = (char) 0x2028;
    private static final char PARAGRAPH_SEPARATOR = (char) 0x2029;
    private static final char FIRST_PRINTABLE = (char) 0x20;
    private static final int EMOJI_CODE_POINT = 0x1F600;
    private static final String REPLACEMENT_LIKE = "$1";
    private static final String REGEX_LIKE = "(a+)+";
    private static final String PLACEHOLDER_LIKE = ":attribute";
    private static final String MARKUP_LIKE = "</script><!--&'";
    private static final String PLAIN = "plain";
    private static final String EMPTY_KEY = "";

    private EncoderTextChecks() {}

    /**
     * Lists the text checks of the encoder contract.
     *
     * @param factory the implementation's factory of an encoder
     * @return an unmodifiable list of the five text checks, in a fixed order; never null
     */
    static List<ContractCheck> of(Supplier<? extends JsonEncoder> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("specialTextInValueAndKey", () -> specialText(factory)));
        checks.add(check("controlQuoteBackslashEscaped", () -> escapedOutput(factory)));
        checks.add(check("lineSeparatorsReadBack", () -> lineSeparators(factory)));
        checks.add(check("surrogatePairKept", () -> surrogatePair(factory)));
        checks.add(check("emptyKeyKept", () -> emptyKey(factory)));
        return Collections.unmodifiableList(checks);
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(EncoderKit.name(GROUP, rule), body);
    }

    private static void specialText(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "specialTextInValueAndKey");
        String special = specialSample();
        EncoderKit.sameEverywhere(factory, name + " value", special, special);
        Map<String, Object> keyed = new LinkedHashMap<>();
        keyed.put(special, special);
        keyed.put(PLAIN, Integer.valueOf(1));
        EncoderKit.sameEverywhere(factory, name + " key", keyed, keyed);
    }

    private static void escapedOutput(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "controlQuoteBackslashEscaped");
        String tricky = controlSample();
        Map<String, Object> keyed = new LinkedHashMap<>();
        keyed.put(tricky, tricky);
        requireEscaped(factory, name + " value", tricky);
        requireEscaped(factory, name + " key", keyed);
        EncoderKit.sameEverywhere(factory, name + " value", tricky, tricky);
        EncoderKit.sameEverywhere(factory, name + " key", keyed, keyed);
    }

    private static void requireEscaped(Supplier<? extends JsonEncoder> factory, String label,
            Object value) {
        String text = EncoderKit.encode(factory, value);
        for (int i = 0; i < text.length(); i++) {
            Verify.isTrue(text.charAt(i) >= FIRST_PRINTABLE,
                    label + ": at $: raw output holds a character below the space");
        }
        Verify.isTrue(text.indexOf(BACKSLASH) >= 0,
                label + ": at $: quote and backslash are not escaped");
    }

    private static void lineSeparators(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "lineSeparatorsReadBack");
        String separators = "a" + LINE_SEPARATOR + "b" + PARAGRAPH_SEPARATOR + "c";
        EncoderKit.sameEverywhere(factory, name + " value", separators, separators);
        Map<String, Object> keyed = new LinkedHashMap<>();
        keyed.put(separators, Integer.valueOf(1));
        EncoderKit.sameEverywhere(factory, name + " key", keyed, keyed);
    }

    private static void surrogatePair(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "surrogatePairKept");
        String pair = new String(Character.toChars(EMOJI_CODE_POINT));
        EncoderKit.sameEverywhere(factory, name + " value", pair, pair);
        Map<String, Object> keyed = new LinkedHashMap<>();
        keyed.put(pair, pair);
        EncoderKit.sameEverywhere(factory, name + " key", keyed, keyed);
    }

    private static void emptyKey(Supplier<? extends JsonEncoder> factory) {
        String name = EncoderKit.name(GROUP, "emptyKeyKept");
        Map<String, Object> alone = new LinkedHashMap<>();
        alone.put(EMPTY_KEY, Integer.valueOf(1));
        EncoderKit.sameEverywhere(factory, name + " alone", alone, alone);
        Map<String, Object> mixed = new LinkedHashMap<>();
        mixed.put(PLAIN, Boolean.TRUE);
        mixed.put(EMPTY_KEY, PLAIN);
        EncoderKit.sameEverywhere(factory, name + " mixed", mixed, mixed);
    }

    private static String specialSample() {
        return REPLACEMENT_LIKE + BACKSLASH + REGEX_LIKE + PLACEHOLDER_LIKE + QUOTE + NEWLINE
                + START_OF_HEADING + MARKUP_LIKE;
    }

    private static String controlSample() {
        return "a" + QUOTE + "b" + BACKSLASH + "c" + NEWLINE + START_OF_HEADING + BACKSLASH;
    }
}

// --- about start ---
// desc: The checks of the Jsonable contract: content first, then non-null, compact, no
// leading or trailing text, and the same value on a repeated call.
// outline: JsonableChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.support.DiwanContractsJsonEncodingException;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.testing.ContractCheck;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The checks of the {@code Jsonable} contract: the text of {@code toJson} is one valid JSON value
 * equal to the expected value, compact, free of leading and trailing text, and the same on a
 * repeated call.
 *
 * <p>Every check begins with the same step: build the fixture, call {@code toJson}, read the text
 * with the strict reader and compare the value to the expected value, ignoring the key order of
 * objects. Then the check applies its own rule. A stub that does not return one valid value equal
 * to the expected value therefore fails every check. A fixture that throws
 * {@code DiwanContractsJsonEncodingException} fails with a text that names a failure of the data,
 * not of the contract.
 *
 * <p>Check names have the shape {@code jsonable.<group>.<rule>} and never change once shipped. A
 * failure text holds the check name, the path and the kind of the difference, and never the text
 * or a value of the fixture. The path of a difference holds map keys of the expected value, and
 * in the repeat check map keys of the first value read, never a value.
 *
 * <p>Thread safety: this class is stateless and safe to use from any thread.
 */
final class JsonableChecks {

    /** The name of the thing under test, used in failure texts. */
    private static final String FIXTURE = "Jsonable";

    private static final String NOT_NULL = "jsonable.content.notNull";
    private static final String MATCHES = "jsonable.content.matchesExpected";
    private static final String COMPACT = "jsonable.text.compact";
    private static final String NO_OUTER_TEXT = "jsonable.text.noLeadingOrTrailingText";
    private static final String REPEAT = "jsonable.repeat.sameValueEachCall";

    private static final char SPACE = ' ';
    private static final char TAB = '\t';
    private static final char LINE_FEED = '\n';
    private static final char CARRIAGE_RETURN = '\r';

    private JsonableChecks() {}

    /**
     * Builds the checks of the Jsonable contract.
     *
     * @param factory the implementation's factory of a fresh fixture; each check builds its own
     *     instance from it
     * @param expected the value the text of every fixture parses to: {@code null}, a
     *     {@code String}, a {@code Boolean}, a number, a {@code Map} with {@code String} keys or a
     *     {@code List}, nested as needed
     * @return the five checks, in a fixed order; never null
     * @throws NullPointerException if {@code factory} is {@code null}
     * @throws IllegalArgumentException if {@code expected} holds a value of a type that the kit
     *     does not compare
     */
    static List<ContractCheck> of(Supplier<? extends Jsonable> factory, Object expected) {
        Object normalized = JsonValues.normalize(expected);
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(new ContractCheck(NOT_NULL, () -> readOnce(factory, normalized, NOT_NULL)));
        checks.add(new ContractCheck(MATCHES, () -> readOnce(factory, normalized, MATCHES)));
        checks.add(new ContractCheck(COMPACT, () -> compact(factory, normalized)));
        checks.add(new ContractCheck(NO_OUTER_TEXT, () -> noOuterText(factory, normalized)));
        checks.add(new ContractCheck(REPEAT, () -> repeat(factory, normalized)));
        return Collections.unmodifiableList(checks);
    }

    /**
     * Builds one fixture, calls {@code toJson}, reads the text and compares it to the expected
     * value. Every check starts here.
     */
    private static JsonRead readOnce(
            Supplier<? extends Jsonable> factory, Object expected, String name) {
        Jsonable fixture = Verify.built(factory, FIXTURE);
        return readFrom(fixture, expected, name).read;
    }

    /** The text of one call and its read result. */
    private static final class Called {
        private final String text;
        private final JsonRead read;

        private Called(String text, JsonRead read) {
            this.text = text;
            this.read = read;
        }
    }

    /** Calls {@code toJson} on a fixture, reads the text and compares it to the expected value. */
    private static Called readFrom(Jsonable fixture, Object expected, String name) {
        Called called = readUnchecked(fixture, name);
        requireMatches(expected, called, name);
        return called;
    }

    /** Calls {@code toJson} on a fixture and reads the text, without comparing the value. */
    private static Called readUnchecked(Jsonable fixture, String name) {
        String text = callToJson(fixture, name);
        return new Called(text, readText(text, name));
    }

    private static void requireMatches(Object expected, Called called, String name) {
        String difference = JsonValues.firstDifference(expected, called.read.value(), false);
        if (difference != null) {
            Verify.fail(name + ": the value differs from the expected value " + difference);
        }
    }

    private static String callToJson(Jsonable fixture, String name) {
        String text;
        try {
            text = fixture.toJson();
        } catch (DiwanContractsJsonEncodingException e) {
            throw Verify.failure(name + ": the fixture's data cannot be written as JSON; this is a"
                    + " failure of the data, not of the contract");
        }
        Verify.isTrue(text != null, name + ": toJson returned null instead of a JSON text");
        return text;
    }

    private static JsonRead readText(String text, String name) {
        try {
            return JsonReader.read(text);
        } catch (AssertionError e) {
            throw Verify.failure(
                    name + ": the text is not one valid JSON value (" + e.getMessage() + ")");
        }
    }

    private static void compact(Supplier<? extends Jsonable> factory, Object expected) {
        JsonRead read = readOnce(factory, expected, COMPACT);
        Verify.isTrue(!read.hasWhitespaceOutsideStrings(),
                COMPACT + ": the text holds whitespace outside its strings");
    }

    private static void noOuterText(Supplier<? extends Jsonable> factory, Object expected) {
        Jsonable fixture = Verify.built(factory, FIXTURE);
        String text = readFrom(fixture, expected, NO_OUTER_TEXT).text;
        Verify.isTrue(!isOuterWhitespace(text.charAt(0)),
                NO_OUTER_TEXT + ": the text starts with whitespace");
        Verify.isTrue(!isOuterWhitespace(text.charAt(text.length() - 1)),
                NO_OUTER_TEXT + ": the text ends with whitespace");
        Verify.isTrue(text.indexOf(LINE_FEED) < 0 && text.indexOf(CARRIAGE_RETURN) < 0,
                NO_OUTER_TEXT + ": the text holds a line end");
    }

    private static boolean isOuterWhitespace(char c) {
        return c == SPACE || c == TAB || c == LINE_FEED || c == CARRIAGE_RETURN;
    }

    private static void repeat(Supplier<? extends Jsonable> factory, Object expected) {
        Jsonable fixture = Verify.built(factory, FIXTURE);
        Called first = readUnchecked(fixture, REPEAT);
        Called second = readUnchecked(fixture, REPEAT);
        String difference =
                JsonValues.firstDifference(first.read.value(), second.read.value(), false);
        if (difference != null) {
            Verify.fail(REPEAT + ": the second call gives another value " + difference);
        }
        requireMatches(expected, first, REPEAT);
        requireMatches(expected, second, REPEAT);
    }
}

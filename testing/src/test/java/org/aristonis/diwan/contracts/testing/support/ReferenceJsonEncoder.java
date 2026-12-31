// --- about start ---
// desc: Test reference JsonEncoder: a small strict writer with escaping options and
// protected steps that broken variants override.
// outline: ReferenceJsonEncoder, encode, encodePretty, writeValue, writeNumber, writeString,
// writeKey, writeMap, writeList, depthEnter, depthLeave, maxDepth
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.aristonis.diwan.contracts.support.Arrayable;
import org.aristonis.diwan.contracts.support.JsonEncoder;
import org.aristonis.diwan.contracts.support.Jsonable;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonKeyNotStringException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonNotFiniteException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonTooDeepException;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsJsonUnsupportedTypeException;

/**
 * A minimal strict {@link JsonEncoder} for the tests; the kit checks run against it, and
 * broken variants subclass it and override one protected step.
 *
 * <p>Three options change only the characters of the output, never its meaning: whether the
 * slash is escaped, whether non-ASCII characters are escaped, and whether a
 * {@link BigDecimal} is written in plain notation (a test-only option: the plain form is
 * unbounded in length for a huge scale). Two encoders with different options read
 * back as equal values.
 *
 * <p>Each {@link List}, {@link Map} and {@link Arrayable} level counts one toward
 * {@link #maxDepth()}; a {@link Jsonable} adds none. The count lives in a
 * thread-local owned by the instance and continues across re-entrant calls made from a
 * {@link Jsonable#toJson(JsonEncoder)}. An exception thrown by a user {@code toJson} or
 * {@code toMap} passes through unchanged and the depth count is restored.
 *
 * <p>Thread safety: safe for concurrent use; the only state is the per-thread depth count.
 */
public class ReferenceJsonEncoder implements JsonEncoder {

    private static final int COMPACT = -1;
    private static final int INDENT_STEP = 2;
    private static final char INDENT_CHAR = ' ';
    private static final String NULL_TEXT = "null";
    private static final String TRUE_TEXT = "true";
    private static final String FALSE_TEXT = "false";

    private final boolean escapeSlash;
    private final boolean escapeNonAscii;
    private final boolean plainBigDecimal;
    private final int maxDepth;
    private final ThreadLocal<Integer> depth = ThreadLocal.withInitial(() -> 0);

    /**
     * Creates an encoder that keeps the slash and non-ASCII characters as they are and writes
     * a {@link BigDecimal} with its own text form.
     */
    public ReferenceJsonEncoder() {
        this(false, false, false);
    }

    /**
     * Creates an encoder with the default output and the given nesting limit.
     *
     * @param maxDepth the nesting limit in levels, at least 1
     * @throws IllegalArgumentException if {@code maxDepth} is below 1
     */
    public ReferenceJsonEncoder(int maxDepth) {
        this(false, false, false, maxDepth);
    }

    /**
     * Creates an encoder with the given output options.
     *
     * @param escapeSlash whether the slash is written as a backslash and a slash
     * @param escapeNonAscii whether every non-ASCII character is written as an escape
     * @param plainBigDecimal whether a {@link BigDecimal} is written without an exponent
     */
    public ReferenceJsonEncoder(
            boolean escapeSlash, boolean escapeNonAscii, boolean plainBigDecimal) {
        this(escapeSlash, escapeNonAscii, plainBigDecimal, DEFAULT_MAX_DEPTH);
    }

    private ReferenceJsonEncoder(
            boolean escapeSlash, boolean escapeNonAscii, boolean plainBigDecimal, int maxDepth) {
        if (maxDepth < 1) {
            throw new IllegalArgumentException("maxDepth must be at least 1: " + maxDepth);
        }
        this.maxDepth = maxDepth;
        this.escapeSlash = escapeSlash;
        this.escapeNonAscii = escapeNonAscii;
        this.plainBigDecimal = plainBigDecimal;
    }

    @Override
    public int maxDepth() {
        return maxDepth;
    }

    @Override
    public String encode(Object value) {
        StringBuilder out = new StringBuilder();
        writeValue(out, value, COMPACT);
        return out.toString();
    }

    @Override
    public String encodePretty(Object value) {
        StringBuilder out = new StringBuilder();
        writeValue(out, value, 0);
        return out.toString();
    }

    /**
     * Writes one value of any supported type. The type order is fixed: {@link Jsonable},
     * {@link Arrayable}, {@link Map}, {@link List}, then null, {@link String}, {@link Boolean}
     * and {@link Number}. A {@link Jsonable} is written from
     * {@link Jsonable#toJson(JsonEncoder)} called with this encoder, and its text is placed
     * as it is.
     *
     * @param out the buffer that receives the text
     * @param value the value to write
     * @param indent the indent of the current line, or a negative number for compact output
     */
    protected void writeValue(StringBuilder out, Object value, int indent) {
        if (value instanceof Jsonable) {
            writeJsonable(out, (Jsonable) value);
        } else if (value instanceof Arrayable || value instanceof Map
                || value instanceof List) {
            writeContainer(out, value, indent);
        } else if (value == null) {
            out.append(NULL_TEXT);
        } else if (value instanceof String) {
            writeString(out, (String) value);
        } else if (value instanceof Boolean) {
            out.append(((Boolean) value).booleanValue() ? TRUE_TEXT : FALSE_TEXT);
        } else if (value instanceof Number) {
            writeNumber(out, (Number) value);
        } else {
            throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
        }
    }

    private void writeJsonable(StringBuilder out, Jsonable jsonable) {
        String text = jsonable.toJson(this);
        if (text == null) {
            throw new DiwanContractsJsonUnsupportedTypeException(jsonable.getClass());
        }
        out.append(text);
    }

    private void writeContainer(StringBuilder out, Object value, int indent) {
        depthEnter();
        try {
            if (value instanceof Arrayable) {
                writeArrayable(out, (Arrayable<?, ?>) value, indent);
            } else if (value instanceof Map) {
                writeMap(out, (Map<?, ?>) value, indent);
            } else {
                writeList(out, (List<?>) value, indent);
            }
        } finally {
            depthLeave();
        }
    }

    private void writeArrayable(StringBuilder out, Arrayable<?, ?> value, int indent) {
        Map<?, ?> map = value.toMap();
        if (map == null) {
            throw new DiwanContractsJsonUnsupportedTypeException(value.getClass());
        }
        writeMap(out, map, indent);
    }

    /**
     * Writes a number; a non-finite {@link Float} or {@link Double} is refused and a
     * {@link Float} is written through {@link Float#toString(float)}.
     *
     * @param out the buffer that receives the text
     * @param number the number to write
     */
    protected void writeNumber(StringBuilder out, Number number) {
        if (number instanceof Float) {
            float f = number.floatValue();
            requireFinite(Float.isNaN(f) || Float.isInfinite(f));
            out.append(Float.toString(f));
        } else if (number instanceof Double) {
            double d = number.doubleValue();
            requireFinite(Double.isNaN(d) || Double.isInfinite(d));
            out.append(Double.toString(d));
        } else if (number instanceof BigDecimal) {
            BigDecimal decimal = (BigDecimal) number;
            out.append(plainBigDecimal ? decimal.toPlainString() : decimal.toString());
        } else if (isWholeNumber(number)) {
            out.append(number.toString());
        } else {
            throw new DiwanContractsJsonUnsupportedTypeException(number.getClass());
        }
    }

    private static boolean isWholeNumber(Number number) {
        return number instanceof Integer || number instanceof Long
                || number instanceof Short || number instanceof Byte
                || number instanceof BigInteger;
    }

    private static void requireFinite(boolean isNotFinite) {
        if (isNotFinite) {
            throw new DiwanContractsJsonNotFiniteException();
        }
    }

    /**
     * Writes a string as a quoted JSON string.
     *
     * @param out the buffer that receives the text
     * @param text the string to write
     */
    protected void writeString(StringBuilder out, String text) {
        ReferenceJsonText.write(out, text, escapeSlash, escapeNonAscii);
    }

    /**
     * Writes a map key as a quoted JSON string; any key that is not a {@link String} is
     * refused.
     *
     * @param out the buffer that receives the text
     * @param key the key to write
     */
    protected void writeKey(StringBuilder out, Object key) {
        if (key == null) {
            throw new DiwanContractsJsonKeyNotStringException();
        }
        if (!(key instanceof String)) {
            throw new DiwanContractsJsonKeyNotStringException(key.getClass());
        }
        writeString(out, (String) key);
    }

    /**
     * Writes a map in its own iteration order; an empty map is written as an empty object.
     *
     * @param out the buffer that receives the text
     * @param map the map to write
     * @param indent the indent of the current line, or a negative number for compact output
     */
    protected void writeMap(StringBuilder out, Map<?, ?> map, int indent) {
        out.append('{');
        boolean isFirst = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            separate(out, isFirst, indent);
            isFirst = false;
            writeKey(out, entry.getKey());
            out.append(':');
            if (indent >= 0) {
                out.append(INDENT_CHAR);
            }
            writeValue(out, entry.getValue(), nextIndent(indent));
        }
        close(out, isFirst, indent, '}');
    }

    /**
     * Writes a list in order; an empty list is written as an empty array.
     *
     * @param out the buffer that receives the text
     * @param list the list to write
     * @param indent the indent of the current line, or a negative number for compact output
     */
    protected void writeList(StringBuilder out, List<?> list, int indent) {
        out.append('[');
        boolean isFirst = true;
        for (Object item : list) {
            separate(out, isFirst, indent);
            isFirst = false;
            writeValue(out, item, nextIndent(indent));
        }
        close(out, isFirst, indent, ']');
    }

    /**
     * Enters one container level; throws when the level is above the limit, with the number
     * of the first refused level (at least {@code maxDepth() + 1}). A level that is refused
     * is not counted, so the caller needs no {@link #depthLeave()} for it.
     */
    protected void depthEnter() {
        int next = depth.get() + 1;
        if (next > maxDepth()) {
            throw new DiwanContractsJsonTooDeepException(maxDepth(), next);
        }
        depth.set(next);
    }

    /**
     * Leaves one container level that {@link #depthEnter()} accepted.
     */
    protected void depthLeave() {
        int previous = depth.get() - 1;
        if (previous <= 0) {
            depth.remove();
        } else {
            depth.set(previous);
        }
    }

    private static int nextIndent(int indent) {
        return indent < 0 ? COMPACT : indent + INDENT_STEP;
    }

    private static void separate(StringBuilder out, boolean isFirst, int indent) {
        if (!isFirst) {
            out.append(',');
        }
        newline(out, nextIndent(indent));
    }

    private static void close(StringBuilder out, boolean isEmpty, int indent, char closer) {
        if (!isEmpty) {
            newline(out, indent);
        }
        out.append(closer);
    }

    private static void newline(StringBuilder out, int indent) {
        if (indent < 0) {
            return;
        }
        out.append('\n');
        for (int i = 0; i < indent; i++) {
            out.append(INDENT_CHAR);
        }
    }
}

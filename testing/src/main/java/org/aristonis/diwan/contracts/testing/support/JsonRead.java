// --- about start ---
// desc: The result of one strict JSON read: the parsed value and whether whitespace sat
// outside strings.
// outline: JsonRead
// --- about end ---
package org.aristonis.diwan.contracts.testing.support;

/**
 * The result of one strict JSON read: the parsed value and whether the text held whitespace
 * outside its strings.
 *
 * <p>Thread safety: instances are immutable and safe to share between threads.
 */
final class JsonRead {

    private final Object value;
    private final boolean hasWhitespaceOutsideStrings;

    /**
     * Creates a read result.
     *
     * @param value the parsed value, which may be {@code null} for the JSON {@code null}
     * @param hasWhitespaceOutsideStrings whether whitespace occurred outside any string
     */
    JsonRead(Object value, boolean hasWhitespaceOutsideStrings) {
        this.value = value;
        this.hasWhitespaceOutsideStrings = hasWhitespaceOutsideStrings;
    }

    /**
     * Returns the parsed value.
     *
     * @return the parsed value, or {@code null} for the JSON {@code null}
     */
    Object value() {
        return value;
    }

    /**
     * Tells whether whitespace occurred outside any string of the text.
     *
     * @return {@code true} when the text held whitespace outside its strings
     */
    boolean hasWhitespaceOutsideStrings() {
        return hasWhitespaceOutsideStrings;
    }
}

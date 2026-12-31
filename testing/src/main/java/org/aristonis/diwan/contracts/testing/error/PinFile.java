// --- about start ---
// desc: Reads one pin file strictly into numbered lines, or into a value-free named failure.
// outline: PinFile, read, failIfUnavailable, linesOrFail
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.aristonis.diwan.contracts.testing.internal.Verify;

/**
 * The result of reading one pin file: the data lines, or the reason the file could not be read.
 *
 * <p>The reader never trims. It decodes strict UTF-8, so a byte that is not UTF-8 fails the read
 * instead of turning into a replacement character. It keeps a lone carriage return, a tab, a byte
 * order mark and every non-ASCII character in the text, so {@link PinLine#problem(int)} can see
 * them, and it drops exactly one carriage return before a line feed so a CRLF file reads like an
 * LF file; a carriage return with no line feed after it, as the last byte of the file, stays in
 * the text. A failure names the resource and never a path, and its cause is a value-free
 * placeholder. Only {@link IOException} and {@link RuntimeException} become a failure; an
 * {@link Error} escapes {@link #read}.
 */
final class PinFile {

    private static final int BUFFER_CHARS = 4096;
    private static final char LINE_END = '\n';
    private static final char CARRIAGE_RETURN = '\r';

    private final List<PinLine> lines;
    private final String detail;
    private final Throwable cause;

    private PinFile(List<PinLine> lines, String detail, Throwable cause) {
        this.lines = lines;
        this.detail = detail;
        this.cause = cause;
    }

    /**
     * Reads the pin file of a spec.
     *
     * <p>The supplier is called here, once, and the stream it gives is closed on every path. A
     * null stream is a missing resource; a supplier or stream that throws, a malformed byte
     * sequence or a failing close is a read failure.
     *
     * @param spec the input of the kit; not null
     * @return the lines, or the failure; never null
     */
    static PinFile read(PinSpec spec) {
        String name = PinLine.shown(spec.resourceName());
        try (InputStream in = spec.pin().get()) {
            if (in == null) {
                return new PinFile(null, "missing resource " + name, null);
            }
            return new PinFile(split(readAll(in)), null, null);
        } catch (IOException | RuntimeException failure) {
            return new PinFile(null, "cannot read " + name, Verify.valueFree(failure));
        }
    }

    private static String readAll(InputStream in) throws IOException {
        Reader reader =
                new InputStreamReader(
                        in,
                        StandardCharsets.UTF_8
                                .newDecoder()
                                .onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT));
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[BUFFER_CHARS];
        int count = reader.read(buffer);
        while (count != -1) {
            text.append(buffer, 0, count);
            count = reader.read(buffer);
        }
        return text.toString();
    }

    private static List<PinLine> split(String text) {
        List<PinLine> lines = new ArrayList<>();
        int number = 0;
        int start = 0;
        while (start <= text.length()) {
            int end = text.indexOf(LINE_END, start);
            if (end < 0) {
                end = text.length();
            }
            number++;
            boolean hasLineEnd = end < text.length();
            String segment = text.substring(start, end);
            if (hasLineEnd) {
                segment = withoutOneCarriageReturn(segment);
            }
            if (!segment.isEmpty() && segment.charAt(0) != PinLine.COMMENT_MARK) {
                lines.add(new PinLine(number, segment));
            }
            start = end + 1;
        }
        return Collections.unmodifiableList(lines);
    }

    private static String withoutOneCarriageReturn(String segment) {
        int length = segment.length();
        if (length > 0 && segment.charAt(length - 1) == CARRIAGE_RETURN) {
            return segment.substring(0, length - 1);
        }
        return segment;
    }

    /**
     * Fails with the real reason when the file could not be read.
     *
     * <p>Only the presence check uses this, so it alone carries the reason; every other check
     * fails through {@link #linesOrFail()} without it.
     *
     * @throws AssertionError if the resource is missing or cannot be read
     */
    void failIfUnavailable() {
        if (lines != null) {
            return;
        }
        if (cause == null) {
            Verify.fail(detail);
        }
        Verify.fail(detail, cause);
    }

    /**
     * Returns the data lines, failing when the file is unavailable.
     *
     * @return the lines in file order, comments and empty lines left out; never null
     * @throws AssertionError if the resource is missing or cannot be read
     */
    List<PinLine> linesOrFail() {
        Verify.isTrue(lines != null, "pin file unavailable");
        return lines;
    }
}

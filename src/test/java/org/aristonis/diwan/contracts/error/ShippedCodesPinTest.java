// --- about start ---
// desc: Tests that the core and contracts error codes match the shipped code file, in order.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShippedCodesPinTest {

    private static final String RESOURCE = "/org/aristonis/diwan/contracts/error/shipped-codes.txt";
    private static final String COMMENT_PREFIX = "#";
    private static final String NO_KEYS = "-";

    @Test
    void enumsMatchTheShippedFileInOrder() throws IOException {
        // Arrange
        List<String> shipped = readShipped();
        List<String> actual = new ArrayList<>();

        // Act
        for (DiwanCoreErrorCode code : DiwanCoreErrorCode.values()) {
            actual.add(line(code));
        }
        for (DiwanContractsErrorCode code : DiwanContractsErrorCode.values()) {
            actual.add(line(code));
        }

        // Assert
        assertEquals(shipped, actual);
    }

    @Test
    void noTwoShippedLinesShareACode() throws IOException {
        // Arrange
        List<String> shipped = readShipped();
        Set<String> codes = new HashSet<>();

        // Act
        for (String shippedLine : shipped) {
            codes.add(shippedLine.split(" ", 2)[0]);
        }

        // Assert
        assertEquals(shipped.size(), codes.size());
    }

    @Test
    void shippedFileIsNotEmpty() throws IOException {
        // Arrange & Act
        List<String> shipped = readShipped();

        // Assert
        assertFalse(shipped.isEmpty(), "the shipped file holds no codes");
    }

    private static String line(ErrorCode code) {
        String keys = code.contextKeys().isEmpty() ? NO_KEYS : String.join(",", code.contextKeys());
        return code.code() + " " + code.kind().name() + " " + keys;
    }

    private static List<String> readShipped() throws IOException {
        List<String> lines = new ArrayList<>();
        try (InputStream in = ShippedCodesPinTest.class.getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "missing resource " + RESOURCE);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith(COMMENT_PREFIX)) {
                        lines.add(trimmed);
                    }
                }
            }
        }
        return lines;
    }
}

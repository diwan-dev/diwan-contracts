// --- about start ---
// desc: Tests the core codes and pins the shipped codes against the resource list.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DiwanCoreErrorCodeTest {

    private static final String PINNED_CODES_RESOURCE = "/org/aristonis/diwan/contracts/error/shipped-codes.txt";
    private static final String COMMENT_PREFIX = "#";

    @Test
    void unknownCodeHasCoreNamespaceAndInternalKind() {
        // Arrange
        DiwanCoreErrorCode code = DiwanCoreErrorCode.UNKNOWN;

        // Act
        String value = code.code();
        ErrorKind kind = code.kind();
        String namespace = code.namespace();

        // Assert
        assertEquals("diwan.core.UNKNOWN", value);
        assertEquals(ErrorKind.INTERNAL, kind);
        assertEquals("diwan.core", namespace);
    }

    @Test
    void unknownCodeDeclaresOnlyCauseTypeContextKey() {
        // Arrange
        DiwanCoreErrorCode code = DiwanCoreErrorCode.UNKNOWN;

        // Act
        Set<String> keys = code.contextKeys();

        // Assert
        assertEquals(Collections.singleton("causeType"), keys);
    }

    @Test
    void contextKeysCannotBeModified() {
        // Arrange
        Set<String> keys = DiwanCoreErrorCode.UNKNOWN.contextKeys();

        // Act & Assert
        assertThrows(UnsupportedOperationException.class, () -> keys.add("extra"));
    }

    @Test
    void shippedCodesMatchPinnedResource() throws IOException {
        // Arrange
        Set<String> pinned = readPinnedCodes();
        Set<String> shipped = Arrays.stream(DiwanCoreErrorCode.values())
                .map(ErrorCode::code)
                .collect(Collectors.toSet());

        // Act
        Set<String> difference = new HashSet<>(shipped);
        difference.removeAll(pinned);

        // Assert
        assertEquals(pinned, shipped, "codes differing from the pinned set: " + difference);
    }

    @Test
    void noTwoConstantsShareACode() {
        // Arrange
        List<String> codes = Arrays.stream(DiwanCoreErrorCode.values())
                .map(ErrorCode::code)
                .collect(Collectors.toList());

        // Act
        Set<String> distinct = new HashSet<>(codes);

        // Assert
        assertEquals(codes.size(), distinct.size());
    }

    private static Set<String> readPinnedCodes() throws IOException {
        try (InputStream in = DiwanCoreErrorCodeTest.class.getResourceAsStream(PINNED_CODES_RESOURCE)) {
            assertNotNull(in, "missing resource " + PINNED_CODES_RESOURCE);
            return readCodeLines(in);
        }
    }

    private static Set<String> readCodeLines(InputStream in) throws IOException {
        Set<String> codes = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith(COMMENT_PREFIX)) {
                    codes.add(trimmed);
                }
            }
        }
        return codes;
    }
}

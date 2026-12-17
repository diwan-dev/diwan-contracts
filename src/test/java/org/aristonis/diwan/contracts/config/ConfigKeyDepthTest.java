// --- about start ---
// desc: Tests the key depth limit on the two reference implementations at four limits.
// outline: ConfigKeyDepthTest, sourceReadsAtTheLimitWork, sourceReadsOneSegmentPastTheLimitFail,
// repositoryKeyAtTheLimitWorks, repositoryReadsAndWritesPastTheLimitFail,
// aMalformedKeyThatIsAlsoTooDeepIsReportedAsMalformed, aFailedSetAllLeavesTheStateUnchanged,
// aListAtTheLimitIsRefusedAndOneLevelAboveIsAccepted, prependAndPushAtTheLimitAreRefused,
// typedReadsAndListsAtTheLimitWorkOnBothReferences,
// typedReadsOneSegmentPastTheLimitReportTheLimitInForce
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigKeyDepthTest {

    private static final String VALUE = "v";

    /** Builds a key of {@code segments} segments: a.a.a... */
    private static String key(int segments) {
        return IntStream.range(0, segments).mapToObj(i -> "a").collect(Collectors.joining("."));
    }

    private static void assertTooDeep(Executable call, int depth, int limit) {
        DiwanContractsConfigKeyTooDeepException error =
                assertThrows(DiwanContractsConfigKeyTooDeepException.class, call);
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, error.errorCode());
        assertEquals(depth, error.context().get("depth"));
        assertEquals(limit, error.context().get("limit"));
    }

    private static Map<String, Object> deepCopy(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), deepCopyValue(entry.getValue()));
        }
        return copy;
    }

    private static Object deepCopyValue(Object value) {
        if (value instanceof Map) {
            return deepCopy((Map<?, ?>) value);
        }
        if (value instanceof List) {
            List<Object> copy = new ArrayList<>();
            for (Object element : (List<?>) value) {
                copy.add(deepCopyValue(element));
            }
            return copy;
        }
        return value;
    }

    private static InMemoryConfigSource source(int limit) {
        return new InMemoryConfigSource(Map.of(key(limit), VALUE), limit);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void sourceReadsAtTheLimitWork(int limit) {
        // Arrange
        InMemoryConfigSource source = source(limit);
        // Act and assert
        assertEquals(limit, source.maxKeyDepth());
        assertEquals(VALUE, source.get(key(limit)).orElseThrow());
        assertEquals(Set.of("a"), source.keys(key(limit - 1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void sourceReadsOneSegmentPastTheLimitFail(int limit) {
        // Arrange
        InMemoryConfigSource source = source(limit);
        String deep = key(limit + 1);
        // Act and assert
        assertTooDeep(() -> source.get(deep), limit + 1, limit);
        assertTooDeep(() -> source.keys(deep), limit + 1, limit);
        assertTooDeep(() -> source.require(deep), limit + 1, limit);
        assertTooDeep(() -> source.getInt(deep), limit + 1, limit);
        assertTooDeep(() -> source.getStringList(deep), limit + 1, limit);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void repositoryKeyAtTheLimitWorks(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        // Act
        repository.set(key(limit), VALUE);
        // Assert
        assertEquals(limit, repository.maxKeyDepth());
        assertEquals(VALUE, repository.get(key(limit)).orElseThrow());
        assertTrue(repository.has(key(limit)));
        assertEquals(Set.of("a"), repository.keys(key(limit - 1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void repositoryReadsAndWritesPastTheLimitFail(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        String deep = key(limit + 1);
        int depth = limit + 1;
        // Act and assert
        assertTooDeep(() -> repository.get(deep), depth, limit);
        assertTooDeep(() -> repository.keys(deep), depth, limit);
        assertTooDeep(() -> repository.has(deep), depth, limit);
        assertTooDeep(() -> repository.require(deep), depth, limit);
        assertTooDeep(() -> repository.getInt(deep), depth, limit);
        assertTooDeep(() -> repository.getStringList(deep), depth, limit);
        assertTooDeep(() -> repository.set(deep, VALUE), depth, limit);
        assertTooDeep(() -> repository.setAll(Map.of(deep, VALUE)), depth, limit);
        assertTooDeep(() -> repository.prepend(deep, VALUE), depth, limit);
        assertTooDeep(() -> repository.push(deep, VALUE), depth, limit);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void aMalformedKeyThatIsAlsoTooDeepIsReportedAsMalformed(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        String both = key(limit + 1) + "..a";
        // Act
        DiwanContractsConfigKeyMalformedException error =
                assertThrows(DiwanContractsConfigKeyMalformedException.class,
                        () -> repository.get(both));
        // Assert
        assertSame(DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, error.errorCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void aFailedSetAllLeavesTheStateUnchanged(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        repository.set("x.y", VALUE);
        Map<String, Object> before = deepCopy(repository.toMap());
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("ok.one", "1");
        batch.put(key(limit + 1), "2");
        // Act
        assertTooDeep(() -> repository.setAll(batch), limit + 1, limit);
        // Assert
        assertEquals(before, repository.toMap());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void aListAtTheLimitIsRefusedAndOneLevelAboveIsAccepted(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        List<String> elements = new ArrayList<>(List.of("p", "q"));
        // Act and assert
        assertTooDeep(() -> repository.set(key(limit), elements), limit + 1, limit);
        assertTooDeep(
                () -> repository.setAll(Map.of(key(limit), elements)), limit + 1, limit);
        assertFalse(repository.has(key(limit)));
        assertDoesNotThrow(() -> repository.set(key(limit - 1), elements));
        assertEquals("p", repository.get(key(limit - 1) + ".0").orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64})
    void prependAndPushAtTheLimitAreRefused(int limit) {
        // Arrange
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        // Act and assert
        assertTooDeep(() -> repository.prepend(key(limit), VALUE), limit + 1, limit);
        assertTooDeep(() -> repository.push(key(limit), VALUE), limit + 1, limit);
        assertDoesNotThrow(() -> repository.push(key(limit - 1), VALUE));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64, 1024})
    void typedReadsAndListsAtTheLimitWorkOnBothReferences(int limit) {
        // Arrange
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(key(limit), "7");
        entries.put(key(limit - 2) + ".b.0", "p");
        InMemoryConfigSource source = new InMemoryConfigSource(entries, limit);
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        repository.set(key(limit), "7");
        repository.set(key(limit - 2) + ".b", List.of("p"));

        // Act and assert
        assertEquals(7, source.getInt(key(limit)).orElseThrow());
        assertEquals(List.of("p"), source.getStringList(key(limit - 2) + ".b"));
        assertEquals(7, repository.getInt(key(limit)).orElseThrow());
        assertEquals(List.of("p"), repository.getStringList(key(limit - 2) + ".b"));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 32, 64, 1024})
    void typedReadsOneSegmentPastTheLimitReportTheLimitInForce(int limit) {
        // Arrange
        InMemoryConfigSource source = source(limit);
        InMemoryConfigRepository repository = new InMemoryConfigRepository(limit);
        String deep = key(limit + 1);

        // Act and assert
        assertTooDeep(() -> source.getInt(deep), limit + 1, limit);
        assertTooDeep(() -> source.getString(deep), limit + 1, limit);
        assertTooDeep(() -> source.getStringList(deep), limit + 1, limit);
        assertTooDeep(() -> repository.getInt(deep), limit + 1, limit);
        assertTooDeep(() -> repository.getStringList(deep), limit + 1, limit);
    }
}

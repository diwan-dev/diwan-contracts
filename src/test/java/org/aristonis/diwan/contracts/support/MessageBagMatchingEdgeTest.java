// --- about start ---
// desc: Tests edge cases of the star matcher behind InMemoryMessageBag.matching().
// outline: MessageBagMatchingEdgeTest, manyStarsPattern, repeat, bagWithKeys
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MessageBagMatchingEdgeTest {

    private static final String MESSAGE = "v";
    private static final int STAR_COUNT = 50;
    private static final char SEPARATOR = 'a';
    private static final int LONG_KEY_LENGTH = 10_000;

    @Test
    void multiStarPatternMatchesKeyWithSegmentsBetweenStars() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.x.b");

        // Act
        Map<String, List<String>> result = bag.matching("*.*.b");

        // Assert
        assertEquals(Collections.singleton("a.x.b"), result.keySet());
    }

    @Test
    void multiStarPatternMatchesLongerKeyWithSeveralSegments() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("x.y.z.b");

        // Act
        Map<String, List<String>> result = bag.matching("*.*.b");

        // Assert
        assertEquals(Collections.singleton("x.y.z.b"), result.keySet());
    }

    @Test
    void multiStarPatternRejectsKeyWithTooFewSeparators() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.b");

        // Act
        Map<String, List<String>> result = bag.matching("*.*.b");

        // Assert
        assertEquals(Collections.emptySet(), result.keySet());
    }

    @Test
    void regexPlusAndStarPatternTreatsCharactersAsLiteralText() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.+xyz", "abxyz");

        // Act
        Map<String, List<String>> result = bag.matching("a.+*");

        // Assert
        assertEquals(Collections.singleton("a.+xyz"), result.keySet());
    }

    @Test
    void regexGroupPatternTreatsParenthesesAsLiteralText() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("(abc)", "abc");

        // Act
        Map<String, List<String>> result = bag.matching("(*)");

        // Assert
        assertEquals(Collections.singleton("(abc)"), result.keySet());
    }

    @Test
    void regexClassPatternTreatsBracketsAsLiteralText() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("[x]y", "x");

        // Act
        Map<String, List<String>> result = bag.matching("[x]*");

        // Assert
        assertEquals(Collections.singleton("[x]y"), result.keySet());
    }

    @Test
    void emptyPatternMatchesOnlyTheEmptyKey() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("", "a");

        // Act
        Map<String, List<String>> result = bag.matching("");

        // Assert
        assertEquals(Collections.singleton(""), result.keySet());
    }

    @Test
    void patternWithoutStarReturnsOnlyTheEqualKey() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.b", "a.bc");

        // Act
        Map<String, List<String>> result = bag.matching("a.b");

        // Assert
        assertEquals(Collections.singleton("a.b"), result.keySet());
    }

    @Test
    void keyEqualToThePatternIsMatchedByThePatternLikeAnyKey() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.*.b", "a.x.b", "a.y.b");

        // Act
        Map<String, List<String>> result = bag.matching("a.*.b");

        // Assert
        assertEquals(List.of("a.*.b", "a.x.b", "a.y.b"), List.copyOf(result.keySet()));
    }

    @Test
    void loneStarKeyIsMatchedTogetherWithTheOtherKeys() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("*", "abc");

        // Act
        Map<String, List<String>> result = bag.matching("*");

        // Assert
        assertEquals(List.of("*", "abc"), List.copyOf(result.keySet()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r", "\u2028", "\u0085"})
    void starMatchesALineTerminatorInsideAKey(String terminator) {
        // Arrange
        String key = "a" + terminator + "b";
        InMemoryMessageBag bag = bagWithKeys(key);

        // Act
        Map<String, List<String>> result = bag.matching("a*b");

        // Assert
        assertEquals(Collections.singleton(key), result.keySet());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r", "\u2028", "\u0085"})
    void loneStarMatchesAKeyThatIsOnlyALineTerminator(String terminator) {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys(terminator);

        // Act
        Map<String, List<String>> result = bag.matching("*");

        // Assert
        assertEquals(Collections.singleton(terminator), result.keySet());
    }

    @Test
    void trailingLineFeedAfterALiteralIsPartOfTheKeyAndDoesNotMatch() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.b\n");

        // Act
        Map<String, List<String>> result = bag.matching("a.b");

        // Assert
        assertEquals(Collections.emptySet(), result.keySet());
    }

    @Test
    void trailingLineFeedAfterALiteralDoesNotMatchAStarPatternEither() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("a.1.b\n");

        // Act
        Map<String, List<String>> result = bag.matching("a.*.b");

        // Assert
        assertEquals(Collections.emptySet(), result.keySet());
    }

    @Test
    void emptyKeyIsStoredAndMatchedByALoneStar() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("");

        // Act
        Map<String, List<String>> result = bag.matching("*");

        // Assert
        assertEquals(Collections.singleton(""), result.keySet());
    }

    @Test
    void keysStartingOrEndingWithADotAreMatchedAsPlainText() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys(".a", "a.", "a");

        // Act
        Map<String, List<String>> result = bag.matching("*.");

        // Assert
        assertEquals(Collections.singleton("a."), result.keySet());
    }

    @Test
    void patternWithLeadingDotMatchesOnlyKeysWithThatDot() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys(".a", "x.a", "a");

        // Act
        Map<String, List<String>> result = bag.matching(".*");

        // Assert
        assertEquals(Collections.singleton(".a"), result.keySet());
    }

    @Test
    void doubleStarPatternMatchesEveryKeyLikeSingleStar() {
        // Arrange
        InMemoryMessageBag bag = bagWithKeys("", "abc", "x.y");

        // Act
        Map<String, List<String>> result = bag.matching("**");

        // Assert
        assertEquals(bag.keys(), result.keySet());
    }

    @Test
    void manyStarsOnALongKeyMatchesWhenEverySegmentIsPresent() {
        // Arrange
        String pattern = manyStarsPattern();
        InMemoryMessageBag bag = bagWithKeys(repeat(SEPARATOR, LONG_KEY_LENGTH));

        // Act
        Map<String, List<String>> result = bag.matching(pattern);

        // Assert
        assertEquals(bag.keys(), result.keySet());
    }

    @Test
    void manyStarsOnALongKeyRejectsKeyMissingASegment() {
        // Arrange
        String pattern = manyStarsPattern();
        InMemoryMessageBag bag = bagWithKeys(repeat('b', LONG_KEY_LENGTH));

        // Act
        Map<String, List<String>> result = bag.matching(pattern);

        // Assert
        assertEquals(Collections.emptySet(), result.keySet());
    }

    private static String manyStarsPattern() {
        StringBuilder pattern = new StringBuilder();
        for (int i = 0; i < STAR_COUNT; i++) {
            pattern.append('*');
            if (i < STAR_COUNT - 1) {
                pattern.append(SEPARATOR);
            }
        }
        return pattern.toString();
    }

    private static String repeat(char value, int count) {
        StringBuilder text = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            text.append(value);
        }
        return text.toString();
    }

    private static InMemoryMessageBag bagWithKeys(String... keys) {
        InMemoryMessageBag bag = new InMemoryMessageBag();
        for (String key : keys) {
            bag.add(key, MESSAGE);
        }
        return bag;
    }
}

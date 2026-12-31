// --- about start ---
// desc: Tests that a MessageProvider hands out its bag, live or as a copy, and never null.
// --- about end ---
package org.aristonis.diwan.contracts.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class MessageProviderTest {

    private static final String KEY = "name";
    private static final String MESSAGE = "is required";

    @Test
    void liveProviderReturnsTheSameBag() {
        // Arrange
        MessageBag bag = new InMemoryMessageBag().add(KEY, MESSAGE);
        MessageProvider provider = () -> bag;

        // Act
        MessageBag result = provider.getMessageBag();

        // Assert
        assertSame(bag, result);
    }

    @Test
    void providerNeverReturnsNullForAnEmptyBag() {
        // Arrange
        MessageProvider provider = InMemoryMessageBag::new;

        // Act
        MessageBag result = provider.getMessageBag();

        // Assert
        assertNotNull(result);
        assertEquals(0, result.count());
    }

    @Test
    void copyingProviderListsTheSameMessages() {
        // Arrange
        MessageBag bag = new InMemoryMessageBag().add(KEY, MESSAGE);
        MessageProvider provider = () -> new InMemoryMessageBag().merge(bag.toMap());

        // Act
        MessageBag result = provider.getMessageBag();

        // Assert
        assertNotSame(bag, result);
        assertEquals(bag.toMap(), result.toMap());
    }

    @Test
    void changeToCopyDoesNotReachTheOriginalBag() {
        // Arrange
        MessageBag bag = new InMemoryMessageBag().add(KEY, MESSAGE);
        MessageProvider provider = () -> new InMemoryMessageBag().merge(bag.toMap());

        // Act
        provider.getMessageBag().add("other", "extra");

        // Assert
        assertEquals(1, bag.count());
    }

    @Test
    void mergeFromProviderAddsItsMessages() {
        // Arrange
        MessageBag source = new InMemoryMessageBag().add(KEY, MESSAGE);
        MessageProvider provider = () -> source;

        // Act
        MessageBag target = new InMemoryMessageBag().merge(provider);

        // Assert
        assertEquals(source.toMap(), target.toMap());
    }
}

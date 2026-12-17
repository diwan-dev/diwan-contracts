// --- about start ---
// desc: A map-backed MessageBag for tests that follows every rule; other test bags extend it.
// outline: InMemoryMessageBag, add, merge, matching, matchesPattern, toString
// --- about end ---
package org.aristonis.diwan.contracts.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.aristonis.diwan.contracts.support.exception.DiwanContractsMessageEmptyException;

/**
 * A test bag that keeps messages in a {@link LinkedHashMap} and follows every rule of
 * {@link MessageBag}.
 *
 * <p>The class is public and not final: a test bag that breaks one rule extends it and overrides
 * the one method that carries that rule. The star matcher is hand-written, with no regular
 * expression, and runs greedy segment matching without backtracking.
 *
 * <p>Thread safety: not thread-safe, as the {@link MessageBag} contract says.
 */
public class InMemoryMessageBag implements MessageBag {

    private static final char STAR = '*';

    private final Map<String, List<String>> messages = new LinkedHashMap<>();

    /**
     * Creates an empty bag.
     */
    public InMemoryMessageBag() {
    }

    @Override
    public Set<String> keys() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(messages.keySet()));
    }

    @Override
    public MessageBag add(String key, String message) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(message, "message");
        if (message.isEmpty()) {
            throw new DiwanContractsMessageEmptyException(key);
        }
        List<String> list = messages.computeIfAbsent(key, k -> new ArrayList<>());
        if (!list.contains(message)) {
            list.add(message);
        }
        return this;
    }

    @Override
    public MessageBag merge(MessageProvider provider) {
        Objects.requireNonNull(provider, "provider");
        MessageBag source = Objects.requireNonNull(provider.getMessageBag(), "messageBag");
        return merge(source.toMap());
    }

    @Override
    public MessageBag merge(Map<String, List<String>> source) {
        Objects.requireNonNull(source, "messages");
        Map<String, List<String>> snapshot = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : source.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "key");
            List<String> list = Objects.requireNonNull(entry.getValue(), "messages");
            List<String> copy = new ArrayList<>(list.size());
            for (String message : list) {
                Objects.requireNonNull(message, "message");
                if (message.isEmpty()) {
                    throw new DiwanContractsMessageEmptyException(entry.getKey());
                }
                copy.add(message);
            }
            snapshot.put(entry.getKey(), copy);
        }
        for (Map.Entry<String, List<String>> entry : snapshot.entrySet()) {
            for (String message : entry.getValue()) {
                add(entry.getKey(), message);
            }
        }
        return this;
    }

    @Override
    public boolean has(String key) {
        Objects.requireNonNull(key, "key");
        return messages.containsKey(key);
    }

    @Override
    public boolean has(Collection<String> keys) {
        Objects.requireNonNull(keys, "keys");
        for (String key : keys) {
            if (!has(key)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Optional<String> first() {
        for (List<String> list : messages.values()) {
            return Optional.of(list.get(0));
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> first(String key) {
        Objects.requireNonNull(key, "key");
        List<String> list = messages.get(key);
        return list == null ? Optional.empty() : Optional.of(list.get(0));
    }

    @Override
    public List<String> get(String key) {
        Objects.requireNonNull(key, "key");
        List<String> list = messages.get(key);
        if (list == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(list));
    }

    @Override
    public Map<String, List<String>> matching(String pattern) {
        Objects.requireNonNull(pattern, "pattern");
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String key : messages.keySet()) {
            if (matchesPattern(pattern, key)) {
                result.put(key, get(key));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Tells whether a key matches a pattern where only {@code *} is a wildcard.
     *
     * <p>The pattern is split on {@code *}; the first segment must be a prefix, the last a
     * suffix, and each middle segment is searched with {@code indexOf} from the end of the
     * previous one, so the cost is linear in the key length per literal segment.
     *
     * @param pattern the pattern, not null
     * @param key the key, not null
     * @return {@code true} when the whole key matches
     */
    protected static boolean matchesPattern(String pattern, String key) {
        int firstStar = pattern.indexOf(STAR);
        if (firstStar < 0) {
            return pattern.equals(key);
        }
        int lastStar = pattern.lastIndexOf(STAR);
        String prefix = pattern.substring(0, firstStar);
        String suffix = pattern.substring(lastStar + 1);
        if (key.length() < prefix.length() + suffix.length()
                || !key.startsWith(prefix) || !key.endsWith(suffix)) {
            return false;
        }
        int position = prefix.length();
        int limit = key.length() - suffix.length();
        int segmentStart = firstStar + 1;
        while (segmentStart < lastStar) {
            int segmentEnd = pattern.indexOf(STAR, segmentStart);
            String segment = pattern.substring(segmentStart, segmentEnd);
            if (!segment.isEmpty()) {
                int found = key.indexOf(segment, position);
                if (found < 0 || found + segment.length() > limit) {
                    return false;
                }
                position = found + segment.length();
            }
            segmentStart = segmentEnd + 1;
        }
        return true;
    }

    @Override
    public List<String> all() {
        List<String> result = new ArrayList<>();
        for (List<String> list : messages.values()) {
            result.addAll(list);
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public MessageBag forget(String key) {
        Objects.requireNonNull(key, "key");
        messages.remove(key);
        return this;
    }

    @Override
    public int count() {
        int total = 0;
        for (List<String> list : messages.values()) {
            total += list.size();
        }
        return total;
    }

    @Override
    public boolean isEmpty() {
        return count() == 0;
    }

    @Override
    public boolean isNotEmpty() {
        return count() > 0;
    }

    @Override
    public Map<String, List<String>> toMap() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : messages.entrySet()) {
            result.put(entry.getKey(), get(entry.getKey()));
        }
        return Collections.unmodifiableMap(result);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[keys=" + messages.size() + ", messages=" + count()
                + "]";
    }
}

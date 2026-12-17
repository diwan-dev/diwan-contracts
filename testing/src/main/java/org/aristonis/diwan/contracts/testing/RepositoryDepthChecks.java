// --- about start ---
// desc: The depth checks of the repository contract: a key of exactly the limit is written and
// one more segment is refused in every write and in has, a list write one level below works, and
// a refused write changes nothing.
// outline: RepositoryDepthChecks, of
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import org.aristonis.diwan.contracts.config.ConfigRepository;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The checks of the depth rule of a repository: {@code maxKeyDepth()} is in range, a key of
 * exactly that many segments is written, and one more segment is refused in every write and in
 * {@code has}.
 *
 * <p>Check names have the shape {@code repository.depth.<rule>} and never change once shipped. A
 * list index counts as a segment, so a list stored at a key of exactly the limit is refused, and
 * so is {@code prepend} or {@code push} at such a key, because the element key would be one
 * segment deeper. The limit is read once per check from a fresh repository; a limit outside 3 to
 * 1024 fails every check of the group with a fixed message, and no huge key is built then. Keys
 * have odd characters in their first segments ({@code a+b}, {@code x(1)}, {@code $1}), so a
 * repository that splits on more than the dot is caught. Every refusal rule first proves that the
 * write at the limit works, and the rules for a refused write also compare {@code toMap()} with a
 * deep copy taken before the call. Prepend and push first prove that a key one segment below
 * the limit works and reads back through {@code getStringList}.
 */
final class RepositoryDepthChecks {

    private static final String GROUP = "repository.depth.";
    private static final int EXTRA_SEGMENTS = 5;
    private static final int MALFORMED_POSITION = 2;
    private static final String TEXT = "deep-text";
    private static final String ELEMENT = "x";
    private static final String OTHER_LEAF = "other";
    private static final String WRITE_MESSAGE =
            "a write at a key of exactly maxKeyDepth() segments is refused";
    private static final String LIST_WRITE_MESSAGE =
            "prepend or push at maxKeyDepth() minus one segment is refused";
    private static final String CHANGED_MESSAGE = "a refused write changed the stored content";

    private RepositoryDepthChecks() {}

    /**
     * Builds the checks of this group.
     *
     * @param factory the implementation's factory of a new, empty repository; each check builds
     *     its own instance from it
     * @return the checks of this group; never null
     */
    static List<ContractCheck> of(Supplier<? extends ConfigRepository> factory) {
        List<ContractCheck> checks = new ArrayList<>();
        checks.add(check("atLimitWritable", () -> atLimitWritable(factory)));
        checks.add(check("limitInRange", () -> readLimit(factory)));
        checks.add(check("setOverLimitRefused",
                () -> overLimit(factory, (repository, key) -> repository.set(key, TEXT))));
        checks.add(check("setAllOverLimitRefused", () -> setAllOverLimitRefused(factory)));
        checks.add(check("prependOverLimitRefused", () -> listWriteAtLimit(factory,
                (repository, key) -> repository.prepend(key, ELEMENT))));
        checks.add(check("pushOverLimitRefused", () -> listWriteAtLimit(factory,
                (repository, key) -> repository.push(key, ELEMENT))));
        checks.add(check("hasOverLimitRefused",
                () -> overLimit(factory, (repository, key) -> repository.has(key))));
        checks.add(check("listAtLimitRefused", () -> listAtLimitRefused(factory)));
        checks.add(check("listBelowLimitReadable", () -> listBelowLimitReadable(factory)));
        checks.add(check("malformedBeforeDepth", () -> malformedBeforeDepth(factory)));
        return checks;
    }

    private static ContractCheck check(String rule, Runnable body) {
        return new ContractCheck(GROUP + rule, body);
    }

    private static int readLimit(Supplier<? extends ConfigRepository> factory) {
        int limit = Verify.built(factory, "repository").maxKeyDepth();
        return DepthKeys.requireLimitInRange(limit);
    }

    /** A key of exactly the limit whose last segment differs from {@code DepthKeys.key(limit)}. */
    private static String otherLimitKey(int limit) {
        return DepthKeys.key(limit - 1) + "." + OTHER_LEAF;
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map) {
            return deepCopyMap((Map<?, ?>) value);
        }
        if (value instanceof List) {
            List<Object> copy = new ArrayList<>();
            for (Object element : (List<?>) value) {
                copy.add(deepCopy(element));
            }
            return copy;
        }
        return value;
    }

    private static Map<String, Object> deepCopyMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
        }
        return copy;
    }

    private static Map<String, Object> snapshot(ConfigRepository repository) {
        Map<String, Object> map = repository.toMap();
        Verify.isTrue(map != null, "toMap() returned null");
        return deepCopyMap(map);
    }

    private static void write(Runnable action, String message) {
        try {
            action.run();
        } catch (RuntimeException error) {
            Verify.fail(message, Verify.valueFree(error));
        }
    }

    private static void holdsInToMap(ConfigRepository repository, int limit) {
        Object node = repository.toMap();
        for (int position = 1; position <= limit; position++) {
            Verify.isTrue(node instanceof Map,
                    "toMap() does not nest a key of exactly maxKeyDepth() segments");
            node = ((Map<?, ?>) node).get(DepthKeys.segment(position));
        }
        Verify.isTrue(TEXT.equals(node),
                "toMap() does not hold the text stored at a key of exactly maxKeyDepth()");
    }

    private static void proveAtLimit(ConfigRepository repository, int limit) {
        String key = DepthKeys.key(limit);
        write(() -> repository.set(key, TEXT), WRITE_MESSAGE);
        Verify.isTrue(repository.get(key).isPresent() && TEXT.equals(repository.get(key).get()),
                "get of a key of exactly maxKeyDepth() segments does not return its text");
        Verify.isTrue(repository.has(key),
                "has of a key of exactly maxKeyDepth() segments is false after a write");
        holdsInToMap(repository, limit);
    }

    private static void atLimitWritable(Supplier<? extends ConfigRepository> factory) {
        int limit = readLimit(factory);
        proveAtLimit(Verify.built(factory, "repository"), limit);
    }

    private static ConfigRepository provenRepository(
            Supplier<? extends ConfigRepository> factory, int limit) {
        ConfigRepository repository = Verify.built(factory, "repository");
        proveAtLimit(repository, limit);
        return repository;
    }

    private static void overLimit(Supplier<? extends ConfigRepository> factory,
            BiConsumer<ConfigRepository, String> action) {
        int limit = readLimit(factory);
        ConfigRepository repository = provenRepository(factory, limit);
        Map<String, Object> before = snapshot(repository);
        ConfigVerify.expectTooDeep(
                () -> action.accept(repository, DepthKeys.key(limit + 1)), limit + 1, limit);
        Verify.isTrue(before.equals(repository.toMap()), CHANGED_MESSAGE);
    }

    private static void listWriteAtLimit(Supplier<? extends ConfigRepository> factory,
            BiConsumer<ConfigRepository, String> action) {
        int limit = readLimit(factory);
        ConfigRepository repository = provenRepository(factory, limit);
        String below = DepthKeys.key(limit - 2) + "." + OTHER_LEAF;
        write(() -> action.accept(repository, below), LIST_WRITE_MESSAGE);
        List<String> stored = readList(repository, below);
        Verify.isTrue(stored.size() == 1 && ELEMENT.equals(stored.get(0)),
                "a list written at maxKeyDepth() minus one segment does not read back");
        Map<String, Object> before = snapshot(repository);
        String key = otherLimitKey(limit);
        ConfigVerify.expectTooDeep(() -> action.accept(repository, key), limit + 1, limit);
        Verify.isTrue(before.equals(repository.toMap()), CHANGED_MESSAGE);
    }

    private static List<String> readList(ConfigRepository repository, String key) {
        try {
            return repository.getStringList(key);
        } catch (RuntimeException error) {
            Verify.fail("a list at maxKeyDepth() minus one segment is not readable",
                    Verify.valueFree(error));
            return new ArrayList<>();
        }
    }

    private static void setAllOverLimitRefused(Supplier<? extends ConfigRepository> factory) {
        int limit = readLimit(factory);
        ConfigRepository repository = provenRepository(factory, limit);
        Map<String, Object> before = snapshot(repository);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("first", "one");
        values.put(DepthKeys.key(limit + 1), TEXT);
        values.put("second.leaf", "two");
        ConfigVerify.expectTooDeep(() -> repository.setAll(values), limit + 1, limit);
        Verify.isTrue(before.equals(repository.toMap()),
                "a refused setAll changed the stored content");
        Verify.isTrue(!repository.has("first") && !repository.has("second.leaf"),
                "a refused setAll stored a valid entry");
    }

    private static void listAtLimitRefused(Supplier<? extends ConfigRepository> factory) {
        int limit = readLimit(factory);
        ConfigRepository repository = provenRepository(factory, limit);
        Map<String, Object> before = snapshot(repository);
        String key = otherLimitKey(limit);
        List<Object> list = new ArrayList<>();
        list.add(ELEMENT);
        ConfigVerify.expectTooDeep(() -> repository.set(key, list), limit + 1, limit);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(key, list);
        ConfigVerify.expectTooDeep(() -> repository.setAll(values), limit + 1, limit);
        Verify.isTrue(before.equals(repository.toMap()) && !repository.has(key),
                "a refused list write changed the stored content");
    }

    private static void listBelowLimitReadable(Supplier<? extends ConfigRepository> factory) {
        int limit = readLimit(factory);
        ConfigRepository repository = Verify.built(factory, "repository");
        String key = DepthKeys.key(limit - 1);
        List<Object> list = new ArrayList<>();
        list.add(ELEMENT);
        write(() -> repository.set(key, list),
                "a list at a key of maxKeyDepth() minus one segment is refused");
        Verify.isTrue(repository.get(key + ".0").isPresent()
                        && ELEMENT.equals(repository.get(key + ".0").get()),
                "the first element of a list at maxKeyDepth() minus one segment is not readable");
    }

    private static void malformedBeforeDepth(Supplier<? extends ConfigRepository> factory) {
        int limit = readLimit(factory);
        ConfigRepository repository = provenRepository(factory, limit);
        String bad = DepthKeys.key(limit + EXTRA_SEGMENTS, MALFORMED_POSITION);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(bad, TEXT);
        expectMalformed(() -> repository.set(bad, TEXT));
        expectMalformed(() -> repository.setAll(values));
        expectMalformed(() -> repository.prepend(bad, ELEMENT));
        expectMalformed(() -> repository.push(bad, ELEMENT));
        expectMalformed(() -> repository.has(bad));
    }

    private static void expectMalformed(Runnable action) {
        ConfigVerify.expectConfig(DiwanContractsConfigKeyMalformedException.class,
                DiwanContractsErrorCode.CONFIG_KEY_MALFORMED, action);
    }
}

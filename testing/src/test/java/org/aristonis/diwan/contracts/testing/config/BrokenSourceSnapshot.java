// --- about start ---
// desc: Test-only broken sources that break the snapshot rules of a source, with the snapshot
// checks each one must fail.
// outline: BrokenSourceSnapshot, cases, AlwaysEmpty, RelativeKeyInErrors, PrefixLeftEmpty,
// SiblingLeak
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigKeys;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken variants of the in-memory source that break the snapshot rules: a snapshot that is always
 * empty, errors and depth that count only the relative key, a snapshot whose {@code prefix()} is
 * left empty, and a branch that reads a sibling whose name starts with the same letters.
 *
 * <p>The holder lists 4 rows; the runner pins that count. Every row is judged against the checks
 * whose name starts with {@code source.snapshot.}.
 *
 * <p>Thread safety: the holder has no state; every variant is a fresh, unshared object.
 */
final class BrokenSourceSnapshot {

    private static final String SCOPE = "source.snapshot.";

    private BrokenSourceSnapshot() {}

    /**
     * Builds the variants of this holder with the checks each one must fail.
     *
     * @return a new list of cases in table order, never {@code null}
     */
    static List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ? extends ConfigSource>>> cases =
                new ArrayList<>();
        cases.add(new BrokenCase<>("AlwaysEmpty", SCOPE, AlwaysEmpty::new,
                SCOPE + "readsEqualParent", SCOPE + "errorsNameFullKey",
                SCOPE + "prefixAndNesting", SCOPE + "depthFollowsParent",
                SCOPE + "emptyPrefixIsWhole", SCOPE + "badPrefixRefused",
                SCOPE + "emptyBranches", SCOPE + "listOrder", SCOPE + "falsyChildren",
                SCOPE + "siblingPrefix", SCOPE + "specialNames", SCOPE + "keysUnmodifiable",
                SCOPE + "toStringHidesValues"));
        cases.add(new BrokenCase<>("RelativeKeyInErrors", SCOPE, RelativeKeyInErrors::new,
                SCOPE + "errorsNameFullKey", SCOPE + "depthFollowsParent"));
        cases.add(new BrokenCase<>("PrefixLeftEmpty", SCOPE, PrefixLeftEmpty::new,
                SCOPE + "errorsNameFullKey", SCOPE + "prefixAndNesting",
                SCOPE + "emptyPrefixIsWhole", SCOPE + "emptyBranches",
                SCOPE + "specialNames"));
        cases.add(new BrokenCase<>("SiblingLeak", SCOPE, SiblingLeak::new,
                SCOPE + "siblingPrefix"));
        return cases;
    }

    /** A source whose snapshot is an empty source with the right prefix and no prefix check. */
    private static final class AlwaysEmpty extends InMemoryConfigSource {
        AlwaysEmpty(Map<String, String> entries) {
            this(entries, DEFAULT_MAX_KEY_DEPTH, "");
        }

        private AlwaysEmpty(Map<String, String> entries, int maxKeyDepth, String prefix) {
            super(entries, maxKeyDepth, prefix);
        }

        @Override
        public ConfigSource snapshot(String prefix) {
            String full = ConfigKeys.joinPrefix(prefix(), prefix);
            return new AlwaysEmpty(Map.of(), maxKeyDepth(), full);
        }
    }

    /**
     * A source whose snapshot keeps a correct prefix but whose reads, depth checks and errors
     * work on the relative key, as if the branch were a root source.
     */
    private static final class RelativeKeyInErrors extends InMemoryConfigSource {
        private final Map<String, String> all;
        private final InMemoryConfigSource relative;

        RelativeKeyInErrors(Map<String, String> entries) {
            this(entries, DEFAULT_MAX_KEY_DEPTH, "");
        }

        private RelativeKeyInErrors(Map<String, String> entries, int maxKeyDepth, String prefix) {
            super(entries, maxKeyDepth, prefix);
            this.all = new HashMap<>(entries);
            this.relative = new InMemoryConfigSource(below(all, prefix), maxKeyDepth);
        }

        private static Map<String, String> below(Map<String, String> entries, String prefix) {
            if (prefix.isEmpty()) {
                return entries;
            }
            Map<String, String> below = new HashMap<>();
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                if (entry.getKey().startsWith(prefix + ".")) {
                    below.put(entry.getKey().substring(prefix.length() + 1), entry.getValue());
                }
            }
            return below;
        }

        @Override
        public Optional<String> get(String key) {
            return relative.get(key);
        }

        @Override
        public Set<String> keys(String prefix) {
            return relative.keys(prefix);
        }

        @Override
        public String require(String key) {
            return relative.require(key);
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            return relative.get(key, type);
        }

        @Override
        public List<String> getStringList(String key) {
            return relative.getStringList(key);
        }

        @Override
        public ConfigSource snapshot(String prefix) {
            String full = ConfigKeys.joinPrefix(prefix(), prefix);
            ConfigKeys.requirePrefix(full, maxKeyDepth());
            return new RelativeKeyInErrors(all, maxKeyDepth(), full);
        }
    }

    /** A source whose reads and checks use the full key but whose prefix() is always empty. */
    private static final class PrefixLeftEmpty extends InMemoryConfigSource {
        private final Map<String, String> all;
        private final String fullPrefix;

        PrefixLeftEmpty(Map<String, String> entries) {
            this(entries, DEFAULT_MAX_KEY_DEPTH, "");
        }

        private PrefixLeftEmpty(Map<String, String> entries, int maxKeyDepth, String prefix) {
            super(entries, maxKeyDepth, prefix);
            this.all = new HashMap<>(entries);
            this.fullPrefix = prefix;
        }

        @Override
        public String prefix() {
            return "";
        }

        @Override
        public ConfigSource snapshot(String prefix) {
            String full = ConfigKeys.joinPrefix(fullPrefix, prefix);
            ConfigKeys.requirePrefix(full, maxKeyDepth());
            return new PrefixLeftEmpty(all, maxKeyDepth(), full);
        }
    }

    /** A source whose keys match a prefix by plain text, so a.bc is read as below a.b. */
    private static final class SiblingLeak extends InMemoryConfigSource {
        private final Map<String, String> all;
        private final String fullPrefix;

        SiblingLeak(Map<String, String> entries) {
            this(entries, DEFAULT_MAX_KEY_DEPTH, "");
        }

        private SiblingLeak(Map<String, String> entries, int maxKeyDepth, String prefix) {
            super(entries, maxKeyDepth, prefix);
            this.all = new HashMap<>(entries);
            this.fullPrefix = prefix;
        }

        @Override
        public Set<String> keys(String prefix) {
            String full = ConfigKeys.joinPrefix(fullPrefix, prefix);
            ConfigKeys.requirePrefix(full, maxKeyDepth());
            Set<String> names = new TreeSet<>();
            for (String key : all.keySet()) {
                if (key.startsWith(full) && key.length() > full.length()) {
                    String rest = key.substring(full.length());
                    boolean hasDot = !full.isEmpty() && rest.startsWith(".");
                    String trimmed = hasDot ? rest.substring(1) : rest;
                    int dot = trimmed.indexOf('.');
                    names.add(dot < 0 ? trimmed : trimmed.substring(0, dot));
                }
            }
            return Collections.unmodifiableSet(names);
        }

        @Override
        public ConfigSource snapshot(String prefix) {
            String full = ConfigKeys.joinPrefix(fullPrefix, prefix);
            ConfigKeys.requirePrefix(full, maxKeyDepth());
            return new SiblingLeak(all, maxKeyDepth(), full);
        }
    }
}

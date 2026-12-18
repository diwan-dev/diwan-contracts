// --- about start ---
// desc: Test-only broken config sources that break the read rules, with the check each must fail.
// outline: BrokenSourceRead, cases, NullForMissing, EmptyAsMissing, Trimmed, ModifiableKeys,
// ReversedKeys, EmptyPrefixEmpty, RequireEmptyString, NoKeyValidation, NoPrefixValidation,
// NullKeyIsEmpty, ThrowsOnNullKey
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.InMemoryConfigSource;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyMalformedException;
import org.aristonis.diwan.contracts.testing.internal.BrokenCase;

/**
 * Broken config sources whose defect is in a single read: a missing key answered with null, an
 * empty text read as missing, trimmed text, keys that can be modified or come in the wrong
 * order, an empty prefix that lists nothing, a required read that answers an empty text,
 * malformed keys and prefixes that are accepted, and a null key that is answered instead of
 * refused.
 *
 * <p>Each variant is a nested subclass of {@link InMemoryConfigSource} that overrides one read.
 * The holder has eleven rows; the runner pins that count. The last class throws a message holding
 * a secret value so a test can check the failure trace.
 *
 * <p>Thread safety: stateless; the nested sources are not thread safe, like their parent.
 */
final class BrokenSourceRead {

    /** Prefix of the check names of the read rules. */
    static final String READ_PREFIX = "source.read.";

    /** Text the null-key variant puts in its exception message. */
    static final String SECRET = "secret-value-42";

    private BrokenSourceRead() {}

    /**
     * Builds the cases of this holder.
     *
     * @return a new list of cases in table order
     */
    static List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases() {
        List<BrokenCase<Function<Map<String, String>, ConfigSource>>> cases = new ArrayList<>();
        cases.add(new BrokenCase<>("nullForMissing", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) NullForMissing::new,
                READ_PREFIX + "missingIsEmpty",
                READ_PREFIX + "dotKeysWalkSegments",
                READ_PREFIX + "requireMissing",
                READ_PREFIX + "neverNull"));
        cases.add(new BrokenCase<>("emptyAsMissing", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) EmptyAsMissing::new,
                READ_PREFIX + "emptyStringIsValue"));
        cases.add(new BrokenCase<>("trimmed", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) Trimmed::new,
                READ_PREFIX + "textUnchanged"));
        cases.add(new BrokenCase<>("modifiableKeys", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) ModifiableKeys::new,
                READ_PREFIX + "keysUnmodifiable"));
        cases.add(new BrokenCase<>("reversedKeys", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) ReversedKeys::new,
                READ_PREFIX + "keysOneLevelInOrder",
                READ_PREFIX + "keysEmptyPrefix"));
        cases.add(new BrokenCase<>("emptyPrefixEmpty", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) EmptyPrefixEmpty::new,
                READ_PREFIX + "keysEmptyPrefix"));
        cases.add(new BrokenCase<>("requireEmptyString", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) RequireEmptyString::new,
                READ_PREFIX + "requireMissing"));
        cases.add(new BrokenCase<>("noKeyValidation", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) NoKeyValidation::new,
                READ_PREFIX + "malformedKeys"));
        cases.add(new BrokenCase<>("noPrefixValidation", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) NoPrefixValidation::new,
                READ_PREFIX + "keysMalformedPrefix"));
        cases.add(new BrokenCase<>("nullKeyIsEmpty", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) NullKeyIsEmpty::new,
                READ_PREFIX + "nullKey"));
        cases.add(new BrokenCase<>("throwsOnNullKey", READ_PREFIX,
                (Function<Map<String, String>, ConfigSource>) ThrowsOnNullKey::new,
                READ_PREFIX + "nullKey"));
        return cases;
    }

    static final class NullForMissing extends InMemoryConfigSource {
        NullForMissing(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            Optional<String> value = super.get(key);
            return value.isPresent() ? value : null;
        }
    }

    static final class EmptyAsMissing extends InMemoryConfigSource {
        EmptyAsMissing(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return super.get(key).filter(text -> !text.isEmpty());
        }
    }

    static final class Trimmed extends InMemoryConfigSource {
        Trimmed(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return super.get(key).map(String::trim);
        }
    }

    static final class ModifiableKeys extends InMemoryConfigSource {
        ModifiableKeys(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            return new TreeSet<>(super.keys(prefix));
        }
    }

    static final class ReversedKeys extends InMemoryConfigSource {
        ReversedKeys(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> reversed = new TreeSet<>(Collections.reverseOrder());
            reversed.addAll(super.keys(prefix));
            return Collections.unmodifiableSet(reversed);
        }
    }

    static final class EmptyPrefixEmpty extends InMemoryConfigSource {
        EmptyPrefixEmpty(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            Set<String> names = super.keys(prefix);
            return prefix.isEmpty() ? Collections.<String>emptySet() : names;
        }
    }

    static final class RequireEmptyString extends InMemoryConfigSource {
        RequireEmptyString(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public String require(String key) {
            return get(key).orElse("");
        }
    }

    static final class NoKeyValidation extends InMemoryConfigSource {
        NoKeyValidation(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            try {
                return super.get(key);
            } catch (DiwanContractsConfigKeyMalformedException malformed) {
                return Optional.empty();
            }
        }
    }

    static final class NoPrefixValidation extends InMemoryConfigSource {
        NoPrefixValidation(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Set<String> keys(String prefix) {
            try {
                return super.keys(prefix);
            } catch (DiwanContractsConfigKeyMalformedException malformed) {
                return Collections.emptySet();
            }
        }
    }

    static final class NullKeyIsEmpty extends InMemoryConfigSource {
        NullKeyIsEmpty(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            return key == null ? Optional.empty() : super.get(key);
        }
    }

    /** Throws a message holding a secret value when the key is null. */
    static final class ThrowsOnNullKey extends InMemoryConfigSource {
        ThrowsOnNullKey(Map<String, String> entries) {
            super(entries);
        }

        @Override
        public Optional<String> get(String key) {
            if (key == null) {
                throw new IllegalStateException(SECRET);
            }
            return super.get(key);
        }
    }
}

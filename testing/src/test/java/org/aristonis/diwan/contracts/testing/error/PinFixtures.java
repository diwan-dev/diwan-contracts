// --- about start ---
// desc: Test fixtures: small error-code enums that the pin tests use as good and broken input.
// outline: Shape, GoodCode, KotlinStyleCode, TwinCode, MovedKindCode, WiderKeysCode,
// ReorderedKeysCode, BadKeysCode, BadCodeCode, ColumnCode, SecondCode, CountingKeysCode,
// BodyCode, NullCode, CrossDuplicateCode
// --- about end ---
package org.aristonis.diwan.contracts.testing.error;

import java.util.LinkedHashSet;
import java.util.Set;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;

/** Holds the fixture enums of the pin tests; each one implements {@link ErrorCode}. */
final class PinFixtures {

    private static final String NAMESPACE = "pin";

    private PinFixtures() {
    }

    private static Set<String> keySet(String... keys) {
        Set<String> set = new LinkedHashSet<>();
        for (String key : keys) {
            set.add(key);
        }
        return set;
    }

    /** The namespace, case name, kind and keys that every fixture enum answers with. */
    static final class Shape {

        private final String caseName;
        private final ErrorKind kind;
        private final Set<String> keys;

        Shape(ErrorKind kind, String... keys) {
            this(null, kind, keys);
        }

        Shape(String caseName, ErrorKind kind, String... keys) {
            this.caseName = caseName;
            this.kind = kind;
            this.keys = keySet(keys);
        }

        String namespace() {
            return NAMESPACE;
        }

        String caseName(String constantName) {
            return caseName == null ? constantName : caseName;
        }

        ErrorKind kind() {
            return kind;
        }

        Set<String> keys() {
            return keys;
        }
    }

    /** Three codes, one per shape: one key, two keys, no keys; matches the first pin file. */
    enum GoodCode implements ErrorCode {

        ALPHA("pin.alpha", ErrorKind.CONFIG, "key"),
        BETA("pin.beta", ErrorKind.USAGE, "key", "type"),
        GAMMA("pin.gamma", ErrorKind.INTERNAL);

        private final String code;
        private final Shape shape;

        GoodCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** A code whose case name differs from the constant name, as a Kotlin enum would give. */
    enum KotlinStyleCode implements ErrorCode {

        A("pin.alpha", ErrorKind.CONFIG, "key"),
        B("pin.beta", ErrorKind.USAGE, "key", "type");

        private final String code;
        private final Shape shape;

        KotlinStyleCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return this == A ? "ALPHA" : "BETA";
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** Two constants that share one code. */
    enum TwinCode implements ErrorCode {

        FIRST("pin.twin", ErrorKind.CONFIG, "key"),
        SECOND("pin.twin", ErrorKind.CONFIG, "key");

        private final String code;
        private final Shape shape;

        TwinCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** The first good code with another kind. */
    enum MovedKindCode implements ErrorCode {

        ALPHA("pin.alpha", ErrorKind.USAGE, "key");

        private final String code;
        private final Shape shape;

        MovedKindCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** The first good code with one more context key. */
    enum WiderKeysCode implements ErrorCode {

        ALPHA("pin.alpha", ErrorKind.CONFIG, "key", "extra");

        private final String code;
        private final Shape shape;

        WiderKeysCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** The second good code with its two keys in the other order. */
    enum ReorderedKeysCode implements ErrorCode {

        BETA("pin.beta", ErrorKind.USAGE, "type", "key");

        private final String code;
        private final Shape shape;

        ReorderedKeysCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** One code per bad context key, and one that holds a secret in a legal key position. */
    enum BadKeysCode implements ErrorCode {

        EMPTY("pin.empty", ErrorKind.CONFIG, ""),
        BLANK("pin.blank", ErrorKind.CONFIG, "  "),
        NULL_KEY("pin.nullkey", ErrorKind.CONFIG, (String) null),
        SPACE("pin.space", ErrorKind.CONFIG, "a b"),
        COMMA("pin.comma", ErrorKind.CONFIG, "a,b"),
        DASH("pin.dash", ErrorKind.CONFIG, "-"),
        NON_ASCII("pin.nonascii", ErrorKind.CONFIG, "caf\u00e9"),
        SECRET("pin.secret", ErrorKind.CONFIG, "SECRET-123");

        private final String code;
        private final Shape shape;

        BadKeysCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** One code per bad full-code text. */
    enum BadCodeCode implements ErrorCode {

        HASH("#x", ErrorKind.CONFIG),
        EMPTY("", ErrorKind.CONFIG),
        SPACE("a b", ErrorKind.CONFIG),
        NON_ASCII("pin.caf\u00e9", ErrorKind.CONFIG);

        private final String code;
        private final Shape shape;

        BadCodeCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** One code per shape of the keys column: none, one key, two keys. */
    enum ColumnCode implements ErrorCode {

        NONE("pin.none", ErrorKind.DATA),
        ONE("pin.one", ErrorKind.DATA, "key"),
        TWO("pin.two", ErrorKind.DATA, "key", "type");

        private final String code;
        private final Shape shape;

        ColumnCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** A second, separate set of codes for tests with two enums or two pin files. */
    enum SecondCode implements ErrorCode {

        ONE("pin.second.one", ErrorKind.DATA, "table"),
        TWO("pin.second.two", ErrorKind.TRANSIENT);

        private final String code;
        private final Shape shape;

        SecondCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** One code whose {@code contextKeys()} builds a new set on each call and counts the calls. */
    enum CountingKeysCode implements ErrorCode {

        ONLY;

        private static int keyReads;

        /** Sets the number of {@code contextKeys()} calls back to zero. */
        public static void resetKeyReads() {
            keyReads = 0;
        }

        /**
         * Returns how many times {@code contextKeys()} ran since the last reset.
         *
         * @return the call count
         */
        public static int keyReads() {
            return keyReads;
        }

        @Override
        public String namespace() {
            return NAMESPACE;
        }

        @Override
        public String caseName() {
            return name();
        }

        @Override
        public ErrorKind kind() {
            return ErrorKind.CONFIG;
        }

        @Override
        public Set<String> contextKeys() {
            keyReads++;
            return keySet("key");
        }

        @Override
        public String code() {
            return "pin.only";
        }
    }

    /** Constants that have bodies, so each constant is an anonymous subclass of the enum. */
    enum BodyCode implements ErrorCode {

        LEFT("pin.left") {
            @Override
            public ErrorKind kind() {
                return ErrorKind.CONFIG;
            }
        },
        RIGHT("pin.right") {
            @Override
            public ErrorKind kind() {
                return ErrorKind.USAGE;
            }
        };

        private final String code;
        private final Shape shape;

        BodyCode(String code) {
            this.code = code;
            this.shape = new Shape(ErrorKind.INTERNAL);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** One good code and one whose {@code code()} returns null. */
    enum NullCode implements ErrorCode {

        PRESENT("pin.present", ErrorKind.CONFIG),
        MISSING(null, ErrorKind.CONFIG);

        private final String code;
        private final Shape shape;

        NullCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }

    /** A code that another enum class, {@link GoodCode}, already returns. */
    enum CrossDuplicateCode implements ErrorCode {

        REPEAT("pin.alpha", ErrorKind.CONFIG, "key");

        private final String code;
        private final Shape shape;

        CrossDuplicateCode(String code, ErrorKind kind, String... keys) {
            this.code = code;
            this.shape = new Shape(kind, keys);
        }

        @Override
        public String namespace() {
            return shape.namespace();
        }

        @Override
        public String caseName() {
            return shape.caseName(name());
        }

        @Override
        public ErrorKind kind() {
            return shape.kind();
        }

        @Override
        public Set<String> contextKeys() {
            return shape.keys();
        }

        @Override
        public String code() {
            return code;
        }
    }
}

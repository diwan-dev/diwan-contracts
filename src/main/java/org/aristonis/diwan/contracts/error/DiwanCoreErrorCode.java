// --- about start ---
// desc: The diwan.core error codes shared by every Diwan package.
// outline: UNKNOWN
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The error codes shared by every Diwan package, in the {@code diwan.core} namespace.
 *
 * <p>A package adds its own codes in its own namespace; this enum holds only the codes that are
 * meaningful in all of them.
 */
public enum DiwanCoreErrorCode implements ErrorCode {

    /**
     * An outside failure the package has no code for.
     *
     * <p>It is thrown only where outside failures come in, such as driver calls, user callbacks and
     * I/O, and only when the package has no code for what it caught. The cause is always kept. The
     * context key {@code causeType} holds the class name of the cause only, never its message.
     * Each {@code UNKNOWN} seen later gets its own code.
     */
    UNKNOWN(ErrorKind.INTERNAL, "causeType");

    private static final String NAMESPACE = "diwan.core";

    private final ErrorKind kind;
    private final Set<String> contextKeys;

    DiwanCoreErrorCode(ErrorKind kind, String... contextKeys) {
        this.kind = kind;
        this.contextKeys = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(contextKeys)));
    }

    @Override
    public String namespace() {
        return NAMESPACE;
    }

    /**
     * Returns the constant name of this code.
     *
     * @return the constant name; never null
     */
    @Override
    public String caseName() {
        return name();
    }

    @Override
    public ErrorKind kind() {
        return kind;
    }

    @Override
    public Set<String> contextKeys() {
        return contextKeys;
    }
}

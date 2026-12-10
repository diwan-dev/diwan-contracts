// --- about start ---
// desc: Test fixture: a package error-code enum with and without context keys.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

enum TestErrorCode implements ErrorCode {

    PLAIN(ErrorKind.USAGE),
    WITH_KEYS(ErrorKind.DATA, "table", "column");

    private static final String NAMESPACE = "diwan.test";

    private final ErrorKind kind;
    private final Set<String> contextKeys;

    TestErrorCode(ErrorKind kind, String... contextKeys) {
        this.kind = kind;
        this.contextKeys = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(contextKeys)));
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
        return kind;
    }

    @Override
    public Set<String> contextKeys() {
        return contextKeys;
    }
}

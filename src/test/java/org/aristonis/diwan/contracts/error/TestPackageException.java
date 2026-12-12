// --- about start ---
// desc: Test fixture: a package exception that extends DiwanException.
// --- about end ---
package org.aristonis.diwan.contracts.error;

import java.util.Map;

public final class TestPackageException extends DiwanException {

    private static final long serialVersionUID = 1L;

    public TestPackageException(ErrorCode code, String message, Map<String, Object> context) {
        super(code, message, context);
    }

    public TestPackageException(ErrorCode code, String message, Map<String, Object> context, Throwable cause) {
        super(code, message, context, cause);
    }
}

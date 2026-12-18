// --- about start ---
// desc: Shared asserts of the config unit tests: the error code and kind of a config exception,
// and an insertion-ordered map built from key and value pairs.
// outline: ConfigAssertions
// --- about end ---
package org.aristonis.diwan.contracts.config;

import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.LinkedHashMap;
import java.util.Map;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorKind;

/** Asserts and builders shared by the config unit tests. */
final class ConfigAssertions {

    private ConfigAssertions() {}

    static void assertCode(
            DiwanContractsErrorCode code, ErrorKind kind, DiwanContractsConfigException e) {
        assertSame(code, e.errorCode());
        assertSame(kind, e.errorCode().kind());
    }

    static Map<String, Object> ordered(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}

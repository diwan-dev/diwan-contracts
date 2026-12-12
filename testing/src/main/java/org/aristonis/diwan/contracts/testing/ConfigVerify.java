// --- about start ---
// desc: Config-specific assertion helpers of the config kit: error code check, leak check, source
// build.
// outline: expectConfig, neverContains, source
// --- about end ---
package org.aristonis.diwan.contracts.testing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigException;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.error.ErrorCode;

/**
 * The assertion helpers of the config kit that know a config type: plain methods that throw {@link
 * AssertionError}, so the kit needs no test framework.
 *
 * <p>The generic helpers live in {@link Verify}. A helper message names the thing checked and never
 * repeats the message of an unexpected exception, because that message can quote a configuration
 * value. An unexpected exception is replaced by a placeholder with its class name and its stack
 * trace.
 */
final class ConfigVerify {

    private ConfigVerify() {}

    /**
     * Runs an action that must throw a {@link ConfigException} with the given code.
     *
     * @param code the error code the exception must carry, with its kind
     * @param action the action expected to throw
     * @return the exception thrown, so the caller can check it further
     * @throws AssertionError if the action does not throw, throws another exception, or throws a
     *     {@code ConfigException} with another code or kind
     */
    static ConfigException expectConfig(ErrorCode code, Runnable action) {
        Objects.requireNonNull(code, "code");
        try {
            action.run();
        } catch (ConfigException error) {
            Verify.isTrue(code.equals(error.errorCode()),
                    "expected error code " + code.caseName() + " but was "
                            + error.errorCode().caseName());
            Verify.isTrue(code.kind() == error.errorCode().kind(),
                    "expected error kind " + code.kind() + " but was " + error.errorCode().kind());
            return error;
        } catch (RuntimeException error) {
            throw new AssertionError(
                    "expected a ConfigException with " + code.caseName() + " but got "
                            + error.getClass().getName(), Verify.valueFree(error));
        }
        throw new AssertionError("expected a ConfigException with " + code.caseName()
                + " but nothing was thrown");
    }

    /**
     * Fails the current check when an error repeats a text it must never carry.
     *
     * <p>The message and every context value are searched, so a configuration value cannot leak
     * through either.
     *
     * @param error the error to search
     * @param forbidden the text the error must not contain; not empty
     * @throws AssertionError if the message or a context value contains {@code forbidden}
     */
    static void neverContains(ConfigException error, String forbidden) {
        Objects.requireNonNull(error, "error");
        Objects.requireNonNull(forbidden, "forbidden");
        Verify.isTrue(!forbidden.isEmpty(), "the forbidden text of a check is never empty");
        Verify.isTrue(error.getMessage() == null || !error.getMessage().contains(forbidden),
                "the error message repeats a value");
        for (Map.Entry<String, Object> item : error.context().entrySet()) {
            Verify.isTrue(!String.valueOf(item.getValue()).contains(forbidden),
                    "the error context entry " + item.getKey() + " repeats a value");
        }
    }

    /**
     * Builds one fresh source from the factory of the implementation under test.
     *
     * @param factory the implementation's factory from flat dot keys to a source
     * @param entries the flat dot keys and their values; a value may be {@code null}
     * @return a new source; never null
     * @throws AssertionError if the factory returns {@code null}
     */
    static ConfigSource source(
            Function<Map<String, String>, ? extends ConfigSource> factory,
            Map<String, String> entries) {
        ConfigSource built = factory.apply(new LinkedHashMap<>(entries));
        if (built == null) {
            Verify.fail("the factory returned null instead of a source");
        }
        return built;
    }
}

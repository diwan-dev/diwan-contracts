// --- about start ---
// desc: Config-specific assertion helpers of the config kit: error code check, leak check, source
// build.
// outline: expectConfig, expectTooDeep, neverContains, source
// --- about end ---
package org.aristonis.diwan.contracts.testing.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.aristonis.diwan.contracts.config.ConfigSource;
import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.config.exception.DiwanContractsConfigKeyTooDeepException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;
import org.aristonis.diwan.contracts.error.ErrorCode;
import org.aristonis.diwan.contracts.testing.internal.Verify;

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
     * Runs an action that must throw the given config error with the given code.
     *
     * @param <E> the case class the action must throw
     * @param type the case class the exception must be an instance of
     * @param code the error code the exception must carry, with its kind
     * @param action the action expected to throw
     * @return the exception thrown, so the caller can check it further
     * @throws AssertionError if the action does not throw, throws another exception,
     *     or throws an exception of another class or with another code or kind
     */
    static <E extends DiwanContractsConfigException> E expectConfig(
            Class<E> type, ErrorCode code, Runnable action) {
        return Verify.expectCoded(type, code, action);
    }

    /**
     * Runs an action that must be refused as too deep, with the segment count and the limit in
     * the error context.
     *
     * @param action the action expected to throw
     * @param depth the segment count the context key {@code depth} must hold, as an {@code Integer}
     * @param limit the limit the context key {@code limit} must hold, as an {@code Integer}
     * @throws AssertionError if the action does not throw the too-deep error with code
     *     {@code CONFIG_KEY_TOO_DEEP}, or a context value is missing, is not an {@code Integer}
     *     or differs
     */
    static void expectTooDeep(Runnable action, int depth, int limit) {
        DiwanContractsConfigKeyTooDeepException error = expectConfig(
                DiwanContractsConfigKeyTooDeepException.class,
                DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP, action);
        Verify.isTrue(Integer.valueOf(depth).equals(error.context().get("depth")),
                "the error context depth is not the segment count of the refused key");
        Verify.isTrue(Integer.valueOf(limit).equals(error.context().get("limit")),
                "the error context limit is not maxKeyDepth()");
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
    static void neverContains(DiwanContractsConfigException error,
            String forbidden) {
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
        return Verify.built(() -> factory.apply(new LinkedHashMap<>(entries)), "source");
    }
}

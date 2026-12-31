// --- about start ---
// desc: The config error CONFIG_KEY_TOO_DEEP, built from its context values.
// outline: DiwanContractsConfigKeyTooDeepException(int, int)
// --- about end ---
package org.aristonis.diwan.contracts.config.exception;

import org.aristonis.diwan.contracts.config.DiwanContractsConfigException;
import org.aristonis.diwan.contracts.error.DiwanContractsErrorCode;

/**
 * The error raised for a config key or prefix with more segments than the limit allows.
 *
 * <p>It carries the code {@code CONFIG_KEY_TOO_DEEP}. The context holds the keys {@code depth},
 * the segment count of the refused key, and {@code limit}, the limit in force. The message and
 * the context never carry the key, because a refused key can be very long.
 *
 * <p>Thread safety: carries no mutable state of its own, safe to share across threads.
 */
public final class DiwanContractsConfigKeyTooDeepException
        extends DiwanContractsConfigException {

    private static final long serialVersionUID = 1L;

    private static final String DEPTH = "depth";
    private static final String LIMIT = "limit";

    /**
     * Creates the error for a key or prefix deeper than the limit.
     *
     * @param limit the limit in force, the {@code maxKeyDepth()} of the source or repository
     * @param depth the segment count of the refused key, or the level of the first refused level
     *     of a tree, at least {@code limit + 1}
     */
    public DiwanContractsConfigKeyTooDeepException(int limit, int depth) {
        super(
                DiwanContractsErrorCode.CONFIG_KEY_TOO_DEEP,
                "Config key is deeper than the limit of " + limit + " segments",
                context(DEPTH, depth, LIMIT, limit));
    }
}

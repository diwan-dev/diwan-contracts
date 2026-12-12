// --- about start ---
// desc: The six fixed kinds every failure falls into.
// outline: USAGE, CONFIG, DATA, TRANSIENT, ENVIRONMENT, INTERNAL
// --- about end ---
package org.aristonis.diwan.contracts.error;

/**
 * Groups every failure into one of six kinds, so a caller can decide what to do without knowing
 * the specific code.
 *
 * <p>The constants are declared in a fixed order, and the order is part of the contract.
 */
public enum ErrorKind {

    /**
     * The calling code is wrong, for example a missing or wrong parameter or a call made in the
     * wrong state; the caller fixes the code.
     */
    USAGE,

    /**
     * The setup is wrong, for example bad connection settings, a missing driver or an invalid
     * configuration value; the caller fixes the configuration.
     */
    CONFIG,

    /**
     * The data blocks the operation, for example a row that is not found, more than one row where
     * one was expected, or a unique or foreign-key violation; the caller handles it as a normal
     * case.
     */
    DATA,

    /**
     * An outside failure that may pass on its own, for example a lock or concurrency conflict or a
     * lost connection; the caller may retry.
     */
    TRANSIENT,

    /**
     * An outside failure that a retry will not fix, for example a full disk, missing permissions or
     * a driver crash; the caller reports it and stops.
     */
    ENVIRONMENT,

    /**
     * A case the library did not handle; the caller reports it so the library can add a code for
     * it.
     */
    INTERNAL
}

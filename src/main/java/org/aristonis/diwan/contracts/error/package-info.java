// --- about start ---
// desc: Package doc: what belongs in the error package.
// --- about end ---
/**
 * Error contracts: the error-code interface, the failure kinds, the shared base exception and the
 * shared codes.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.error.ErrorCode},
 * {@link org.aristonis.diwan.contracts.error.ErrorKind},
 * {@link org.aristonis.diwan.contracts.error.DiwanException} and
 * {@link org.aristonis.diwan.contracts.error.DiwanCoreErrorCode}. It does not hold the codes or the
 * exceptions of a single package: each package defines its own, and each package maps outside
 * errors, such as driver errors, to its own codes in its own code. It depends on the JDK only.
 */
package org.aristonis.diwan.contracts.error;

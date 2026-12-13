// --- about start ---
// desc: Package doc: what belongs in the error package.
// --- about end ---
/**
 * Error contracts: the error-code interface, the failure kinds, the shared base exception and the
 * shared codes.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.error.ErrorCode},
 * {@link org.aristonis.diwan.contracts.error.ErrorKind},
 * {@link org.aristonis.diwan.contracts.error.DiwanException},
 * {@link org.aristonis.diwan.contracts.error.DiwanCoreErrorCode} and the package-wide roots
 * {@link org.aristonis.diwan.contracts.error.DiwanContractsException} and
 * {@code DiwanContractsErrorCode}. Other packages define their own codes and exceptions, and each
 * maps outside errors, such as driver errors, to its own codes in its own code. It depends on the
 * JDK only.
 *
 * <p>Growth rule: a method added to {@code ErrorCode} or {@code DiwanException} later must be a
 * {@code default} method, so existing implementations keep compiling.
 */
package org.aristonis.diwan.contracts.error;

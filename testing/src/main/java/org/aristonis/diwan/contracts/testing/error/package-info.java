// --- about start ---
// desc: Package doc: the contract test kit of the error-code pin, which checks the error-code
// enums of one package against that package's pin file.
// --- about end ---
/**
 * The contract test kit for the error-code pin.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.testing.error.ErrorCodePin}, which
 * checks the error-code enums of one package against that package's pin file, rule by rule. Each
 * rule is one {@link org.aristonis.diwan.contracts.testing.ContractCheck}, a named rule that
 * throws a plain {@link java.lang.AssertionError} when it is broken. The other classes here are
 * the helpers of that kit and are not part of its API.
 */
package org.aristonis.diwan.contracts.testing.error;

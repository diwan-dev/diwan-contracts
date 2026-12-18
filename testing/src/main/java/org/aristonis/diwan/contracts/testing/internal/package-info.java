// --- about start ---
// desc: Package doc: the helpers the kit groups share, not part of the kit's public API.
// --- about end ---
/**
 * The helpers the check groups of the contract test kit share: the assertion helpers, the
 * concurrency scaffolding, the locale and trace helpers, the read-only probe and the nested-result
 * comparison.
 *
 * <p>This package is internal to the kit. The module descriptor does not export it, so a client
 * cannot read it, and it may change in any release without a note. The classes are public only so
 * that the group packages of the kit can call them.
 */
package org.aristonis.diwan.contracts.testing.internal;

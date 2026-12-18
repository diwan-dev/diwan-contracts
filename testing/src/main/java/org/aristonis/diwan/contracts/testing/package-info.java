// --- about start ---
// desc: Package doc: the root of the contract test kit, which holds the shared rule type and
// points to the group packages.
// --- about end ---
/**
 * The root of the contract test kit: the {@link
 * org.aristonis.diwan.contracts.testing.ContractCheck} rule type that every kit builds on.
 *
 * <p>Each rule of every kit is one {@link org.aristonis.diwan.contracts.testing.ContractCheck}, a
 * named rule that throws a plain {@link java.lang.AssertionError} when it is broken. The kit ships
 * in the separate testing artifact and is never part of the runtime jar. It does not hold a test
 * framework, a base class to extend or any dependency beyond the JDK and the contracts jar, so any
 * test framework can run the kit.
 *
 * <p>The kits themselves sit in five group packages that mirror the contracts: {@code config},
 * {@code console}, {@code error}, {@code support} and {@code validation}. The kit moves with the
 * contract version: when the forms a contract accepts grow, the matching checks change in the same
 * release, and the release notes name them.
 */
package org.aristonis.diwan.contracts.testing;

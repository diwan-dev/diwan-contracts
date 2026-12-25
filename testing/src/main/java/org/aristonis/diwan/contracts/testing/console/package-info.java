// --- about start ---
// desc: Package doc: the contract test kit of the console kernel contract, with its kit
// command and fixture types.
// --- about end ---
/**
 * The contract test kit for the console kernel contract.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.testing.console.KernelContract},
 * which runs every rule of the console kernel contract against an implementation, given a factory
 * that builds a kernel from a {@link org.aristonis.diwan.contracts.testing.console.KernelFixture}.
 * The fixture carries the commands, aliases and steps the kernel must register, each command a
 * {@link org.aristonis.diwan.contracts.testing.console.KitCommand}. Each rule is one {@link
 * org.aristonis.diwan.contracts.testing.ContractCheck}, a named rule that throws a plain {@link
 * java.lang.AssertionError} when it is broken. The kit ships in the separate testing artifact and
 * is never part of the runtime jar. It does not hold a test framework, a base class to extend or
 * any dependency beyond the JDK and the contracts jar, so any test framework can run the kit.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them. {@code KernelContract} has
 * 60 checks named {@code kernel.<group>.<rule>}; {@code verifyAll()} runs 59 of them, and {@code
 * kernel.locale.turkishLookup}, which sets the JVM default locale, runs on its own from {@code
 * checks()}.
 */
package org.aristonis.diwan.contracts.testing.console;

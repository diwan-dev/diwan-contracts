// --- about start ---
// desc: Package doc: the contract test kits of the message bag, the JSON encoder and the jsonable
// contracts, shipped in the testing artifact.
// --- about end ---
/**
 * The contract test kits for the message bag contract, the JSON encoder contract and the jsonable
 * contract.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.testing.support.MessageBagContract},
 * which runs every rule of the message bag contract against an implementation, {@link
 * org.aristonis.diwan.contracts.testing.support.JsonEncoderContract}, which does the same for the
 * JSON encoder, and {@link org.aristonis.diwan.contracts.testing.support.JsonableContract}, which
 * does the same for a Jsonable, given a factory for it and the expected value. Each rule of every
 * kit is one {@link org.aristonis.diwan.contracts.testing.ContractCheck}, a named rule that throws
 * a plain {@link java.lang.AssertionError} when it is broken. The kit ships in the separate
 * testing artifact and is never part of the runtime jar. It does not hold a test framework, a base
 * class to extend or any dependency beyond the JDK and the contracts jar, so any test framework
 * can run it.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them. The {@code bag.} checks of
 * {@code MessageBagContract} are all run by {@code verifyAll()}, and the message bag has no locale
 * check. {@code JsonEncoderContract} runs every check with {@code verifyAll()} except its locale
 * check, which is run on its own from {@code checks()}, and {@code JsonableContract} runs all its
 * checks with {@code verifyAll()}.
 */
package org.aristonis.diwan.contracts.testing.support;

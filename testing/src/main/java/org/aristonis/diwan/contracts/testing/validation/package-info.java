// --- about start ---
// desc: Package doc: the contract test kit of the validation contracts, the validator contract and
// the uncompromised verifier contract, shipped in the testing artifact.
// --- about end ---
/**
 * The contract test kit for the validation contracts: the validator contract and the
 * uncompromised verifier contract.
 *
 * <p>This package holds
 * {@link org.aristonis.diwan.contracts.testing.validation.ValidatorContract}, which runs every
 * rule of the validation factory and validator contract against an implementation, and
 * {@link org.aristonis.diwan.contracts.testing.validation.UncompromisedVerifierContract}, which
 * does the same for the verifier, handing the verifier under test a
 * {@link org.aristonis.diwan.contracts.testing.validation.VerifierSource} that the kit controls.
 * Each rule of either kit is one {@link org.aristonis.diwan.contracts.testing.ContractCheck}, a
 * named rule that throws a plain {@link java.lang.AssertionError} when it is broken. The kit ships
 * in the separate testing artifact and is never part of the runtime jar. It does not hold a test
 * framework, a base class to extend or any dependency beyond the JDK and the contracts jar, so any
 * test framework can run the kit.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them. The {@code validator.}
 * checks of {@code ValidatorContract} are all run by {@code verifyAll()}, and the validator kit
 * has no locale check. The {@code verifier.} checks of {@code UncompromisedVerifierContract} are
 * all run by {@code verifyAll()} too.
 */
package org.aristonis.diwan.contracts.testing.validation;

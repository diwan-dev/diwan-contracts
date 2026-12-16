// --- about start ---
// desc: Package doc: the contract test kit of the config contracts, the message bag contract, the
// uncompromised verifier contract, the validator contract, the JSON encoder and jsonable
// contracts, the console kernel contract and the error-code pin kit, shipped in the testing
// artifact.
// --- about end ---
/**
 * The contract test kit for the config contracts, the message bag contract, the uncompromised
 * verifier contract, the validator contract, the JSON encoder and jsonable contracts, the console
 * kernel contract and the error-code pin kit.
 *
 * <p>This package holds {@link org.aristonis.diwan.contracts.testing.ConfigSourceContract}, which
 * runs every rule of the source contract against an implementation, and {@link
 * org.aristonis.diwan.contracts.testing.ConfigRepositoryContract}, which does the same for the
 * repository contract. {@link org.aristonis.diwan.contracts.testing.ConfigFileContract} does the
 * same for the {@code ConfigFile} of a package. {@link
 * org.aristonis.diwan.contracts.testing.MessageBagContract} does the same for the message bag, and
 * {@link
 * org.aristonis.diwan.contracts.testing.UncompromisedVerifierContract} does the same for the
 * verifier, handing the verifier under test a {@link
 * org.aristonis.diwan.contracts.testing.VerifierSource} that the kit controls. {@link
 * org.aristonis.diwan.contracts.testing.ValidatorContract} does the same for the validation
 * factory and validator. {@link
 * org.aristonis.diwan.contracts.testing.JsonEncoderContract} does the same for the JSON encoder,
 * and {@link org.aristonis.diwan.contracts.testing.JsonableContract} does the same for a
 * Jsonable, given a factory for it and the expected value. {@link
 * org.aristonis.diwan.contracts.testing.KernelContract} does the same for the console kernel,
 * given a factory that builds a kernel from a {@link
 * org.aristonis.diwan.contracts.testing.KernelFixture}, which carries the commands, aliases and
 * steps the kernel must register, each command a {@link
 * org.aristonis.diwan.contracts.testing.KitCommand}. {@link
 * org.aristonis.diwan.contracts.testing.ErrorCodePin} checks the error-code enums of one package
 * against that package's pin file, rule by rule. Each rule of every kit is one {@link
 * org.aristonis.diwan.contracts.testing.ContractCheck}, a named rule that throws a plain {@link
 * java.lang.AssertionError} when it is broken. The kit ships in the separate testing artifact and
 * is never part of the runtime jar. It does not hold a test framework, a base class to extend or
 * any dependency beyond the JDK and the contracts jar, so any test framework can run the kit.
 *
 * <p>The kit moves with the contract version. When the forms a contract accepts grow, the matching
 * checks change in the same release, and the release notes name them. A kit class runs every check
 * with {@code verifyAll()} except its locale check, which is run on its own from {@code checks()}.
 * For {@code ConfigSourceContract} that check is {@code source.typed.enumTurkishLocale}, which
 * sets the JVM default locale. The {@code bag.} checks of {@code MessageBagContract} are all
 * run by {@code verifyAll()}, and the message bag has no locale check. The {@code verifier.}
 * checks of {@code UncompromisedVerifierContract} are all run by {@code verifyAll()} too. The
 * {@code validator.} checks of {@code ValidatorContract} are all run by {@code verifyAll()}, and
 * the validator kit has no locale check. {@code JsonEncoderContract} runs every check with {@code
 * verifyAll()} except its locale check, and {@code JsonableContract} runs all its checks with
 * {@code verifyAll()}. The {@code configFile.} checks of {@code ConfigFileContract} are all run by
 * {@code verifyAll()}, and the config file kit has no locale check. {@code KernelContract} has 56
 * checks named {@code kernel.<group>.<rule>};
 * {@code verifyAll()} runs 55 of them, and {@code kernel.locale.turkishLookup}, which sets the
 * JVM default locale, runs on its own from {@code checks()}.
 */
package org.aristonis.diwan.contracts.testing;

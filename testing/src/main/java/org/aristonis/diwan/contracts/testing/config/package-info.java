// --- about start ---
// desc: Package doc: the config group of the contract test kit, with the kits for ConfigSource,
// ConfigRepository and ConfigFile.
// --- about end ---
/**
 * The config group of the contract test kit: one kit per config contract, each a plain class that
 * runs every rule of its contract against an implementation.
 *
 * <p>{@link org.aristonis.diwan.contracts.testing.config.ConfigSourceContract} checks a {@code
 * ConfigSource},
 * {@link org.aristonis.diwan.contracts.testing.config.ConfigRepositoryContract} checks a {@code
 * ConfigRepository}, and {@link org.aristonis.diwan.contracts.testing.config.ConfigFileContract}
 * checks a {@code ConfigFile}. Each kit takes a factory that returns a fresh implementation, and
 * each rule is one {@link org.aristonis.diwan.contracts.testing.ContractCheck}.
 */
package org.aristonis.diwan.contracts.testing.config;
